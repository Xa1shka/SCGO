package com.scgo.app.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface as AxExif
import android.net.Uri
import android.os.StatFs
import androidx.glance.appwidget.updateAll
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class SlotStatus { ABSENT, DOWNLOADING, READY }

data class ModelSlot(
    val status: SlotStatus = SlotStatus.ABSENT,
    val downloaded: Long = 0L,
    val total: Long = 0L,
    val error: String? = null,
) {
    val progress: Float get() = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f
}

enum class EnginePhase { IDLE, LOADING, READY, ERROR }

data class EngineState(val modelId: String? = null, val phase: EnginePhase = EnginePhase.IDLE, val error: String? = null)

data class ChatMsg(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    /** Путь к фото, которое приложено к сообщению. */
    val imagePath: String? = null,
    val streaming: Boolean = false,
    val error: Boolean = false,
)

data class ChatInfo(val id: String, val title: String, val updated: Long)

/**
 * Локальный ИИ: скачивание модели, загрузка в память, чаты (с фото). Рантайм — LiteRT-LM.
 * Всё работает на устройстве, интернет нужен только для скачивания модели.
 */
class AiManager(context: Context) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val prefs = app.getSharedPreferences("scgo_ai", Context.MODE_PRIVATE)
    private val dir = File(app.filesDir, "ai").apply { mkdirs() }
    private val chatsDir = File(dir, "chats").apply { mkdirs() }
    private val imgDir = File(dir, "img").apply { mkdirs() }
    private val engineCache = File(app.cacheDir, "litert").apply { mkdirs() }
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val loadLock = Mutex()

    /** Все операции с нативным движком идут в одном потоке: так безопаснее для LiteRT-LM. */
    private val llmDispatcher = Executors.newSingleThreadExecutor { r -> Thread(null, r, "scgo-llm", 8L * 1024 * 1024) }
        .asCoroutineDispatcher()

    val models: List<AiModel> = AiCatalog.models
    private val _activeId = MutableStateFlow(
        prefs.getString("model", null)?.takeIf { id -> models.any { it.id == id } } ?: AiCatalog.default.id
    )
    val activeId: StateFlow<String> = _activeId.asStateFlow()
    /** Выбранная сейчас модель. */
    val model: AiModel get() = models.first { it.id == _activeId.value }
    private fun fileOf(m: AiModel) = File(dir, m.fileName)
    private fun partOf(m: AiModel) = File(dir, m.fileName + ".part")

    private val _slots = MutableStateFlow(models.associate { it.id to ModelSlot(total = it.sizeBytes) })
    val slots: StateFlow<Map<String, ModelSlot>> = _slots.asStateFlow()
    fun slotOf(m: AiModel): ModelSlot = _slots.value[m.id] ?: ModelSlot(total = m.sizeBytes)
    private fun isReady(m: AiModel) = slotOf(m).status == SlotStatus.READY
    private val _engine = MutableStateFlow(EngineState())
    val engine: StateFlow<EngineState> = _engine.asStateFlow()
    private val _messages = MutableStateFlow<List<ChatMsg>>(emptyList())
    val messages: StateFlow<List<ChatMsg>> = _messages.asStateFlow()
    private val _generating = MutableStateFlow(false)
    val generating: StateFlow<Boolean> = _generating.asStateFlow()
    private val _chats = MutableStateFlow<List<ChatInfo>>(emptyList())
    val chats: StateFlow<List<ChatInfo>> = _chats.asStateFlow()
    private val _currentId = MutableStateFlow("")
    val currentId: StateFlow<String> = _currentId.asStateFlow()

    private val index = HashMap<String, ChatInfo>()
    private var currentTitle = NEW_TITLE
    /** Название уже придумано самим ИИ (а не взято из первого вопроса). */
    private var aiTitled = false

    private var llm: Engine? = null
    private var conversation: Conversation? = null
    private var loadedGpu = false
    @Volatile private var convStale = false
    @Volatile private var convFresh = true
    private var nextId = 1L
    private val dlJobs = HashMap<String, Job>()
    @Volatile private var loadedModelId = ""
    private var genJob: Job? = null
    @Volatile private var gen = 0

    var useGpu: Boolean
        get() = prefs.getBoolean("gpu", false)
        set(v) { prefs.edit().putBoolean("gpu", v).apply() }

    val lastQuestion: String get() = prefs.getString("last_q", "") ?: ""
    val lastAnswer: String get() = prefs.getString("last_a", "") ?: ""

    init {
        cleanupLegacy()
        refreshSlots()
        if (!isReady(model)) models.firstOrNull { isReady(it) }?.let { _activeId.value = it.id; prefs.edit().putString("model", it.id).apply() }
        loadIndex()
        val last = prefs.getString("chat", null)
        if (last != null && index.containsKey(last)) openChat(last) else openFresh()
    }

    // ------------------------------------------------------------------ состояние модели

    /** Файлы, которые не относятся ни к одной модели каталога (старые .task и т.п.), удаляем. */
    private fun cleanupLegacy() {
        val keep = models.flatMap { listOf(it.fileName, it.fileName + ".part") }.toSet()
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.name !in keep &&
                (f.name.endsWith(".task") || f.name.endsWith(".task.part") || f.name.endsWith(".litertlm") || f.name.endsWith(".litertlm.part"))
            ) f.delete()
        }
    }

    private fun refreshSlots() {
        val prev = _slots.value
        _slots.value = models.associate { m ->
            val f = fileOf(m)
            val part = partOf(m)
            val old = prev[m.id] ?: ModelSlot(total = m.sizeBytes)
            m.id to when {
                f.exists() && f.length() > 0 -> ModelSlot(SlotStatus.READY, f.length(), f.length())
                old.status == SlotStatus.DOWNLOADING -> old
                else -> ModelSlot(SlotStatus.ABSENT, part.takeIf { it.exists() }?.length() ?: 0L, m.sizeBytes, old.error)
            }
        }
    }

    private fun setSlot(m: AiModel, s: ModelSlot) { _slots.update { it + (m.id to s) } }

    fun hasReadyModel(): Boolean = isReady(model)

    /** Выбрать модель для чата (она должна быть скачана). */
    fun select(m: AiModel) {
        if (!isReady(m) || m.id == _activeId.value) return
        stop()
        _activeId.value = m.id
        prefs.edit().putString("model", m.id).apply()
        _engine.value = EngineState()
        resetConversationSoon()
        warmUp()
    }

    // ------------------------------------------------------------------ скачивание

    fun download(m: AiModel = model) {
        if (dlJobs[m.id]?.isActive == true) return
        val part = partOf(m)
        if (dlJobs.values.any { it.isActive }) {
            setSlot(m, ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes, "Сначала дождитесь окончания другой загрузки"))
            return
        }
        val free = runCatching { StatFs(dir.path).availableBytes }.getOrDefault(Long.MAX_VALUE)
        if (free < m.sizeBytes - part.length() + 150_000_000L) {
            val need = (m.sizeBytes - part.length()) / 1_000_000_000.0 + 0.2
            setSlot(m, ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes, "Не хватает места: освободите около ${"%.1f".format(need)} ГБ и повторите"))
            return
        }
        setSlot(m, ModelSlot(SlotStatus.DOWNLOADING, part.length(), m.sizeBytes))
        dlJobs[m.id] = scope.launch(Dispatchers.IO) {
            try {
                var have = part.length()
                val req = Request.Builder().url(m.url).apply { if (have > 0) header("Range", "bytes=$have-") }.build()
                http.newCall(req).execute().use { r ->
                    when {
                        r.code == 416 -> { /* файл уже докачан */ }
                        !r.isSuccessful -> error("Сервер ответил ${r.code}. Попробуйте позже")
                        else -> {
                            val append = r.code == 206
                            if (!append) have = 0
                            val body = r.body ?: error("Пустой ответ сервера")
                            val len = body.contentLength()
                            val total = if (len > 0) have + len else m.sizeBytes
                            var done = have
                            var lastTick = 0L
                            FileOutputStream(part, append).use { out ->
                                body.byteStream().use { inp ->
                                    val buf = ByteArray(256 * 1024)
                                    while (true) {
                                        ensureActive()
                                        val n = inp.read(buf)
                                        if (n < 0) break
                                        out.write(buf, 0, n)
                                        done += n
                                        val now = System.currentTimeMillis()
                                        if (now - lastTick > 300) {
                                            lastTick = now
                                            setSlot(m, ModelSlot(SlotStatus.DOWNLOADING, done, total))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (part.length() < 20_000_000L) { part.delete(); error("Скачался не файл модели. Проверьте интернет и повторите") }
                val dst = fileOf(m)
                dst.delete()
                if (!part.renameTo(dst)) error("Не удалось сохранить файл модели")
                refreshSlots()
                // первая скачанная модель сразу становится рабочей
                if (!isReady(model)) select(m) else if (m.id == _activeId.value) warmUp()
            } catch (e: CancellationException) {
                setSlot(m, ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes))
                throw e
            } catch (e: Exception) {
                setSlot(m, ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes, e.message ?: "Ошибка загрузки"))
            }
        }
    }

    fun pause(m: AiModel = model) { dlJobs[m.id]?.cancel() }

    /** Полностью удаляет файл модели с телефона. Чаты остаются. */
    fun deleteModel(m: AiModel = model) {
        if (m.id == _activeId.value) stop()
        dlJobs[m.id]?.cancel()
        scope.launch {
            if (loadedModelId == m.id) {
                loadLock.withLock { withContext(llmDispatcher) { closeAll() }; loadedModelId = "" }
                _engine.value = EngineState()
            }
            withContext(Dispatchers.IO) {
                fileOf(m).delete(); partOf(m).delete()
                engineCache.deleteRecursively(); engineCache.mkdirs()
            }
            setSlot(m, ModelSlot(SlotStatus.ABSENT, 0L, m.sizeBytes))
            // если убрали рабочую модель, а другая уже скачана — переключаемся на неё
            if (m.id == _activeId.value) {
                models.firstOrNull { it.id != m.id && isReady(it) }?.let { select(it) }
            }
        }
    }

    // ------------------------------------------------------------------ загрузка модели в память

    fun warmUp() {
        if (!isReady(model)) return
        scope.launch { ensureReady() }
    }

    fun retryLoad() { _engine.value = EngineState(); warmUp() }

    /** Переключение GPU: движок будет перезагружен при следующем запросе. */
    fun setGpu(v: Boolean) { useGpu = v; _engine.value = EngineState(); warmUp() }

    private suspend fun ensureReady(): Boolean = loadLock.withLock {
        val gpu = useGpu
        val m = model
        if (llm != null && loadedGpu == gpu && loadedModelId == m.id) {
            if (conversation == null || convStale) withContext(llmDispatcher) { newConversation() }
            return@withLock true
        }
        _engine.value = EngineState(m.id, EnginePhase.LOADING)
        withContext(llmDispatcher) {
            try {
                closeAll()
                loadedModelId = ""
                val e = Engine(
                    EngineConfig(
                        modelPath = fileOf(m).absolutePath,
                        backend = if (gpu) Backend.GPU() else Backend.CPU(),
                        visionBackend = if (!m.vision) null else if (gpu) Backend.GPU() else Backend.CPU(),
                        cacheDir = engineCache.path,
                    )
                )
                e.initialize() // тяжёлая операция: выполняется не в главном потоке
                llm = e; loadedGpu = gpu; loadedModelId = m.id
                newConversation()
                _engine.value = EngineState(m.id, EnginePhase.READY)
                true
            } catch (t: Throwable) {
                closeAll()
                _engine.value = EngineState(
                    m.id, EnginePhase.ERROR,
                    "Не удалось запустить модель: ${t.message ?: t.javaClass.simpleName}. " +
                        if (gpu) "Выключите ускорение GPU в меню и повторите." else "Закройте другие приложения и повторите.",
                )
                false
            }
        }
    }

    /** Вызывать только из [llmDispatcher]. */
    private fun newConversation() {
        runCatching { conversation?.close() }
        conversation = llm!!.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(SYSTEM),
                samplerConfig = SamplerConfig(topK = model.topK, topP = model.topP, temperature = model.temperature),
            )
        )
        convStale = false
        convFresh = true
    }

    /** Вызывать только из [llmDispatcher]. */
    private fun closeAll() {
        runCatching { conversation?.close() }
        runCatching { llm?.close() }
        conversation = null; llm = null
    }

    // ------------------------------------------------------------------ чаты

    private fun chatFile(id: String) = File(chatsDir, "$id.json")

    private fun loadIndex() {
        index.clear()
        chatsDir.listFiles { f -> f.name.endsWith(".json") }?.forEach { f ->
            runCatching {
                val o = JSONObject(f.readText())
                val id = o.getString("id")
                index[id] = ChatInfo(id, o.optString("title", NEW_TITLE), o.optLong("updated", f.lastModified()))
            }
        }
    }

    private fun publishChats() {
        val list = index.values.toMutableList()
        val cur = _currentId.value
        if (cur.isNotEmpty() && !index.containsKey(cur)) list += ChatInfo(cur, NEW_TITLE, Long.MAX_VALUE)
        _chats.value = list.sortedByDescending { it.updated }
    }

    private fun persistCurrent() {
        val id = _currentId.value
        val msgs = _messages.value.filter { !it.streaming }
        if (id.isEmpty() || msgs.isEmpty()) return
        if (currentTitle == NEW_TITLE && !aiTitled) {
            msgs.firstOrNull { it.fromUser }?.text?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { currentTitle = if (it.length > 40) it.take(40).substringBeforeLast(' ', it.take(40)).trimEnd() else it }
        }
        val now = System.currentTimeMillis()
        val arr = JSONArray()
        msgs.forEach { m ->
            arr.put(JSONObject().put("id", m.id).put("u", m.fromUser).put("t", m.text).put("e", m.error).apply { m.imagePath?.let { put("img", it) } })
        }
        val o = JSONObject().put("id", id).put("title", currentTitle).put("ai", aiTitled).put("updated", now).put("msgs", arr)
        runCatching { chatFile(id).writeText(o.toString()) }
        index[id] = ChatInfo(id, currentTitle, now)
        publishChats()
    }

    private fun resetConversationSoon() { convStale = true; convFresh = true }

    private fun openFresh() {
        _currentId.value = UUID.randomUUID().toString()
        currentTitle = NEW_TITLE
        aiTitled = false
        _messages.value = emptyList()
        nextId = 1L
        prefs.edit().putString("chat", _currentId.value).apply()
        resetConversationSoon()
        publishChats()
    }

    fun newChat() {
        stop()
        if (_messages.value.isEmpty()) return
        openFresh()
    }

    fun openChat(id: String) {
        if (id == _currentId.value) return
        stop()
        val f = chatFile(id)
        val loaded = runCatching {
            val o = JSONObject(f.readText())
            val arr = o.getJSONArray("msgs")
            currentTitle = o.optString("title", NEW_TITLE)
            aiTitled = o.optBoolean("ai", false)
            (0 until arr.length()).map { i ->
                val m = arr.getJSONObject(i)
                ChatMsg(m.getLong("id"), m.getBoolean("u"), m.getString("t"), m.optString("img").takeIf { it.isNotEmpty() && File(it).exists() }, error = m.optBoolean("e"))
            }
        }.getOrNull()
        if (loaded == null) { openFresh(); return }
        _currentId.value = id
        _messages.value = loaded
        nextId = (loaded.maxOfOrNull { it.id } ?: 0L) + 1
        prefs.edit().putString("chat", id).apply()
        resetConversationSoon()
        publishChats()
    }

    fun deleteChat(id: String) {
        val wasCurrent = id == _currentId.value
        if (wasCurrent) stop()
        chatFile(id).delete()
        imgDir.listFiles { f -> f.name.startsWith("${id}_") }?.forEach { it.delete() }
        index.remove(id)
        if (wasCurrent) {
            val next = index.values.maxByOrNull { it.updated }
            if (next != null) { _currentId.value = ""; openChat(next.id) } else openFresh()
        }
        publishChats()
    }

    fun deleteCurrentChat() = deleteChat(_currentId.value)

    // ------------------------------------------------------------------ сообщения

    fun stop() {
        if (!_generating.value) return
        gen++ // запоздавшие куски старого ответа больше не попадут в чат
        scope.launch(llmDispatcher) { runCatching { conversation?.cancelProcess() } }
        genJob?.cancel()
        finishLast(null)
        persistCurrent()
    }

    private fun finishLast(error: String?) {
        _messages.update { list ->
            if (list.isEmpty() || !list.last().streaming) list
            else {
                val l = list.last()
                list.dropLast(1) + l.copy(
                    streaming = false,
                    error = error != null,
                    text = if (error != null) (l.text + (if (l.text.isBlank()) "" else "\n\n") + error) else l.text.ifBlank { "(пустой ответ)" },
                )
            }
        }
        _generating.value = false
    }

    private fun setLastText(text: String) {
        _messages.update { list ->
            if (list.isEmpty() || !list.last().streaming) list
            else list.dropLast(1) + list.last().copy(text = text)
        }
    }

    /** Убирает блок <think>…</think>, если модель всё же начала «размышлять». */
    private fun stripThink(src: String): String {
        var t = src.replace(Regex("<think>.*?</think>", RegexOption.DOT_MATCHES_ALL), "")
        val open = t.indexOf("<think>")
        if (open >= 0) t = t.substring(0, open)
        return stripRole(t.trimStart())
    }

    /** Модель иногда начинает ответ с «Ты:», «AI:», «Ответ:» — убираем такие приставки. */
    private fun stripRole(t: String): String =
        t.replace(Regex("^\\s*(?:\\*\\*)?(?:Ты|Ассистент|Помощник|AI|ИИ|Ответ|Assistant)(?:\\*\\*)?\\s*[:：]\\s*", RegexOption.IGNORE_CASE), "")

    /**
     * Название чата придумывает сам ИИ по первому вопросу и ответу (как в ChatGPT и Claude):
     * 2–5 слов, без кавычек. Пока оно не готово, показывается начало вопроса.
     */
    private fun maybeTitle(chatId: String) {
        if (aiTitled || _currentId.value != chatId) return
        val msgs = _messages.value
        val q = msgs.firstOrNull { it.fromUser }?.text?.takeIf { it.isNotBlank() } ?: return
        val a = msgs.firstOrNull { !it.fromUser && !it.error && it.text.isNotBlank() }?.text ?: return
        scope.launch {
            val title = runCatching { makeTitle(q, a) }.getOrNull()?.takeIf { it.length >= 3 } ?: return@launch
            applyTitle(chatId, title)
        }
    }

    private suspend fun makeTitle(q: String, a: String): String? {
        if (!ensureReady()) return null
        val prompt = "Придумай очень короткое название для этого чата: 2–5 слов, на русском, по теме разговора. " +
            "Без кавычек, без точки в конце, без слова «Чат». Выведи только название.\n\n" +
            "Вопрос: ${q.take(300).replace('\n', ' ')}\nОтвет: ${a.take(300).replace('\n', ' ')}" +
            if (model.noThink) " /no_think" else ""
        val raw = StringBuilder()
        var conv: Conversation? = null
        withTimeoutOrNull(60_000) {
            withContext(llmDispatcher) {
                conv = llm?.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of("Ты придумываешь короткие названия для чатов. Отвечай только названием."),
                        samplerConfig = SamplerConfig(topK = 20, topP = 0.8, temperature = 0.3),
                    )
                )
                conv?.sendMessageAsync(Contents.of(prompt))?.collect { part ->
                    raw.append(part.toString())
                    if (raw.length > 120) runCatching { conv?.cancelProcess() }
                }
            }
        } ?: runCatching { conv?.cancelProcess() }
        withContext(llmDispatcher) { runCatching { conv?.close() } }
        val t = stripThink(raw.toString()).lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
            .trim().trim('"', '«', '»', '“', '”', '\'', '*', '#', ' ').trimEnd('.', '!', ':')
            .let { stripRole(it) }.replace(Regex("^(?:Название|Тема)\\s*[:：]\\s*", RegexOption.IGNORE_CASE), "")
        if (t.isBlank()) return null
        val cut = if (t.length > 40) t.take(40).substringBeforeLast(' ', t.take(40)).trimEnd() else t
        return cut.replaceFirstChar { it.uppercase() }
    }

    private fun applyTitle(chatId: String, title: String) {
        if (_currentId.value == chatId) {
            currentTitle = title; aiTitled = true
            persistCurrent()
        } else {
            val f = chatFile(chatId)
            runCatching {
                val o = JSONObject(f.readText()).put("title", title).put("ai", true)
                f.writeText(o.toString())
                index[chatId] = ChatInfo(chatId, title, index[chatId]?.updated ?: f.lastModified())
                publishChats()
            }
        }
    }

    private fun appendToLast(part: String) {
        if (part.isEmpty()) return
        _messages.update { list ->
            if (list.isEmpty() || !list.last().streaming) list
            else list.dropLast(1) + list.last().let { it.copy(text = it.text + part) }
        }
    }

    private fun saveImage(chatId: String, msgId: Long, bmp: Bitmap): String? = runCatching {
        val f = File(imgDir, "${chatId}_$msgId.jpg")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        f.absolutePath
    }.getOrNull()

    /** Короткая сводка прошлого разговора: нужна, когда открыт старый чат, а у модели «чистая» память. */
    private fun recapOf(history: List<ChatMsg>): String {
        val tail = history.filter { !it.error && it.text.isNotBlank() }.takeLast(6)
        if (tail.isEmpty()) return ""
        val sb = StringBuilder("[Предыдущая переписка — только для контекста, не повторяй её и не пиши «Ты:» или «Ученик:»]\n")
        tail.forEach { sb.append(if (it.fromUser) "Вопрос: " else "Ответ: ").append(it.text.take(220).replace('\n', ' ')).append('\n') }
        sb.append("[Конец переписки]\n\nНовый вопрос: ")
        return sb.toString().take(1200)
    }

    fun send(textRaw: String, image: Bitmap?) {
        if (_generating.value || !isReady(model)) return
        val typed = textRaw.trim()
        if (typed.isEmpty() && image == null) return
        val text = typed.ifEmpty { "Реши задание на фото. Сначала кратко перепиши условие, затем объясни решение по шагам и дай ответ." }
        val history = _messages.value
        val chatId = _currentId.value
        val userId = nextId++
        val imgPath = image?.let { saveImage(chatId, userId, it) }
        val myGen = ++gen
        _generating.value = true
        _messages.update {
            it + ChatMsg(userId, true, typed.ifEmpty { "Реши задание по фото" }, imgPath) + ChatMsg(nextId++, false, "", streaming = true)
        }
        persistCurrent()
        genJob = scope.launch {
            if (!ensureReady()) {
                if (myGen == gen) { finishLast(_engine.value.error ?: "Модель не запущена"); persistCurrent() }
                return@launch
            }
            try {
                // Каждое сообщение идёт в новом диалоге, а прошлую переписку передаём текстом:
                // у моделей с фото рантайм LiteRT-LM на втором ходу диалога портит ответы (пустое эмбеддинг-значение стоп-токена).
                val prompt = (if (history.isNotEmpty()) recapOf(history) else "") + text
                val full = if (model.noThink) "$prompt /no_think" else prompt
                val contents = if (imgPath != null && model.vision) Contents.of(Content.ImageFile(imgPath), Content.Text(full)) else Contents.of(full)
                convFresh = false
                val raw = StringBuilder()
                withContext(llmDispatcher) {
                    newConversation()
                    conversation!!.sendMessageAsync(contents).collect { part ->
                        if (gen == myGen) { raw.append(part.toString()); setLastText(stripThink(raw.toString())) }
                    }
                }
                if (gen == myGen) { finishLast(null); persistCurrent(); saveLast(text); maybeTitle(chatId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Скорее всего переполнился контекст (у модели он небольшой): начинаем диалог заново.
                convStale = true
                if (gen == myGen) {
                    finishLast("Диалог стал слишком длинным или произошла ошибка (${e.message ?: e.javaClass.simpleName}). Память модели сброшена — задайте вопрос ещё раз.")
                    persistCurrent()
                }
            }
        }
    }

    private fun saveLast(q: String) {
        val a = _messages.value.lastOrNull { !it.fromUser }?.text.orEmpty()
        prefs.edit().putString("last_q", q.take(120)).putString("last_a", a.take(400)).apply()
        scope.launch { runCatching { com.scgo.app.widgets.AiWidget().updateAll(app) } }
    }

    companion object {
        private const val NEW_TITLE = "Новый чат"
        private const val SYSTEM =
            "Ты — школьный AI-помощник приложения SCGO. Всегда отвечай на русском языке (если ученик не просит другой), правильно, дружелюбно, коротко и по делу. Не смешивай языки. " +
                "Решая задачи, показывай шаги и в конце давай чёткий ответ. Если на фото задание — сначала кратко перепиши условие. " +
                "Если на фото предметы, еда или продукты — внимательно рассмотри и назови их по-русски (например: бананы, молоко, коробка с кашей), " +
                "кратко опиши, что где лежит; не пиши «мне неизвестно», а называй наиболее вероятный вариант. " +
                "Никогда не начинай ответ со слов «Ты:», «AI:» или «Ответ:». Не повторяй вопрос. Если не уверен, так и скажи."

        /** Читает картинку с уменьшением (до [maxSide] px) и поворотом по EXIF. */
        fun decodeScaled(ctx: Context, uri: Uri, maxSide: Int = 1024): Bitmap? = runCatching {
            val cr = ctx.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > maxSide * 2 || bounds.outHeight / sample > maxSide * 2) sample *= 2
            val raw = cr.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
            } ?: return@runCatching null
            val rot = cr.openInputStream(uri)?.use {
                when (AxExif(it).getAttributeInt(AxExif.TAG_ORIENTATION, AxExif.ORIENTATION_NORMAL)) {
                    AxExif.ORIENTATION_ROTATE_90 -> 90f
                    AxExif.ORIENTATION_ROTATE_180 -> 180f
                    AxExif.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
            val k = maxSide.toFloat() / maxOf(raw.width, raw.height)
            val m = Matrix().apply { if (k < 1f) postScale(k, k); if (rot != 0f) postRotate(rot) }
            val out = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            if (out.config != Bitmap.Config.ARGB_8888) out.copy(Bitmap.Config.ARGB_8888, false) else out
        }.getOrNull()
    }
}
