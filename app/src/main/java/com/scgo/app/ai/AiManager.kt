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

    val model: AiModel = AiCatalog.model
    private val modelFile get() = File(dir, model.fileName)
    private val partFile get() = File(dir, model.fileName + ".part")

    private val _slot = MutableStateFlow(ModelSlot(total = model.sizeBytes))
    val slot: StateFlow<ModelSlot> = _slot.asStateFlow()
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

    private var llm: Engine? = null
    private var conversation: Conversation? = null
    private var loadedGpu = false
    @Volatile private var convStale = false
    @Volatile private var convFresh = true
    private var nextId = 1L
    private var dlJob: Job? = null
    private var genJob: Job? = null
    @Volatile private var gen = 0

    var useGpu: Boolean
        get() = prefs.getBoolean("gpu", false)
        set(v) { prefs.edit().putBoolean("gpu", v).apply() }

    val lastQuestion: String get() = prefs.getString("last_q", "") ?: ""
    val lastAnswer: String get() = prefs.getString("last_a", "") ?: ""

    init {
        cleanupLegacy()
        refreshSlot()
        loadIndex()
        val last = prefs.getString("chat", null)
        if (last != null && index.containsKey(last)) openChat(last) else openFresh()
    }

    // ------------------------------------------------------------------ состояние модели

    /** Старые модели (Gemma, Qwen, импортированные .task) больше не нужны — освобождаем место. */
    private fun cleanupLegacy() {
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.name != model.fileName && f.name != model.fileName + ".part" &&
                (f.name.endsWith(".task") || f.name.endsWith(".task.part") || f.name.endsWith(".litertlm"))
            ) f.delete()
        }
    }

    private fun refreshSlot() {
        val f = modelFile
        val part = partFile
        val prev = _slot.value
        _slot.value = when {
            f.exists() && f.length() > 0 -> ModelSlot(SlotStatus.READY, f.length(), f.length())
            prev.status == SlotStatus.DOWNLOADING -> prev
            else -> ModelSlot(SlotStatus.ABSENT, part.takeIf { it.exists() }?.length() ?: 0L, model.sizeBytes, prev.error)
        }
    }

    private fun setSlot(s: ModelSlot) { _slot.value = s }

    fun hasReadyModel(): Boolean = _slot.value.status == SlotStatus.READY

    // ------------------------------------------------------------------ скачивание

    fun download() {
        if (dlJob?.isActive == true) return
        val m = model
        val part = partFile
        val free = runCatching { StatFs(dir.path).availableBytes }.getOrDefault(Long.MAX_VALUE)
        if (free < m.sizeBytes - part.length() + 150_000_000L) {
            setSlot(ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes, "Не хватает места: освободите около ${(((m.sizeBytes - part.length()) / 1_000_000_000.0) + 0.2).let { "%.1f".format(it) }} ГБ и повторите"))
            return
        }
        setSlot(ModelSlot(SlotStatus.DOWNLOADING, part.length(), m.sizeBytes))
        dlJob = scope.launch(Dispatchers.IO) {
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
                                            setSlot(ModelSlot(SlotStatus.DOWNLOADING, done, total))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (part.length() < 20_000_000L) { part.delete(); error("Скачался не файл модели. Проверьте интернет и повторите") }
                val dst = modelFile
                dst.delete()
                if (!part.renameTo(dst)) error("Не удалось сохранить файл модели")
                refreshSlot()
                warmUp()
            } catch (e: CancellationException) {
                setSlot(ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes))
                throw e
            } catch (e: Exception) {
                setSlot(ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes, e.message ?: "Ошибка загрузки"))
            }
        }
    }

    fun pause() { dlJob?.cancel() }

    /** Полностью удаляет модель с телефона. Чаты остаются. */
    fun deleteModel() {
        stop()
        dlJob?.cancel()
        scope.launch {
            loadLock.withLock { withContext(llmDispatcher) { closeAll() } }
            _engine.value = EngineState()
            withContext(Dispatchers.IO) {
                modelFile.delete(); partFile.delete()
                engineCache.deleteRecursively(); engineCache.mkdirs()
            }
            _slot.value = ModelSlot(SlotStatus.ABSENT, 0L, model.sizeBytes)
        }
    }

    // ------------------------------------------------------------------ загрузка модели в память

    fun warmUp() {
        if (_slot.value.status != SlotStatus.READY) return
        scope.launch { ensureReady() }
    }

    fun retryLoad() { _engine.value = EngineState(); warmUp() }

    /** Переключение GPU: движок будет перезагружен при следующем запросе. */
    fun setGpu(v: Boolean) { useGpu = v; _engine.value = EngineState(); warmUp() }

    private suspend fun ensureReady(): Boolean = loadLock.withLock {
        val gpu = useGpu
        if (llm != null && loadedGpu == gpu) {
            if (conversation == null || convStale) withContext(llmDispatcher) { newConversation() }
            return@withLock true
        }
        _engine.value = EngineState(model.id, EnginePhase.LOADING)
        withContext(llmDispatcher) {
            try {
                closeAll()
                val e = Engine(
                    EngineConfig(
                        modelPath = modelFile.absolutePath,
                        backend = if (gpu) Backend.GPU() else Backend.CPU(),
                        visionBackend = if (!model.vision) null else if (gpu) Backend.GPU() else Backend.CPU(),
                        cacheDir = engineCache.path,
                    )
                )
                e.initialize() // тяжёлая операция: выполняется не в главном потоке
                llm = e; loadedGpu = gpu
                newConversation()
                _engine.value = EngineState(model.id, EnginePhase.READY)
                true
            } catch (t: Throwable) {
                closeAll()
                _engine.value = EngineState(
                    model.id, EnginePhase.ERROR,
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
                samplerConfig = SamplerConfig(topK = 40, topP = 0.9, temperature = 0.6),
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
        if (currentTitle == NEW_TITLE) {
            msgs.firstOrNull { it.fromUser }?.text?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { currentTitle = if (it.length > 40) it.take(40).substringBeforeLast(' ', it.take(40)).trimEnd() else it }
        }
        val now = System.currentTimeMillis()
        val arr = JSONArray()
        msgs.forEach { m ->
            arr.put(JSONObject().put("id", m.id).put("u", m.fromUser).put("t", m.text).put("e", m.error).apply { m.imagePath?.let { put("img", it) } })
        }
        val o = JSONObject().put("id", id).put("title", currentTitle).put("updated", now).put("msgs", arr)
        runCatching { chatFile(id).writeText(o.toString()) }
        index[id] = ChatInfo(id, currentTitle, now)
        publishChats()
    }

    private fun resetConversationSoon() { convStale = true; convFresh = true }

    private fun openFresh() {
        _currentId.value = UUID.randomUUID().toString()
        currentTitle = NEW_TITLE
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
        return t.trimStart()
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
        val sb = StringBuilder("Раньше мы говорили об этом (для контекста):\n")
        tail.forEach { sb.append(if (it.fromUser) "Ученик: " else "Ты: ").append(it.text.take(220).replace('\n', ' ')).append('\n') }
        sb.append("\nНовое сообщение ученика: ")
        return sb.toString().take(1100)
    }

    fun send(textRaw: String, image: Bitmap?) {
        if (_generating.value || _slot.value.status != SlotStatus.READY) return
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
                val full = if (model.vision) prompt else "$prompt /no_think"
                val contents = if (imgPath != null && model.vision) Contents.of(Content.ImageFile(imgPath), Content.Text(full)) else Contents.of(full)
                convFresh = false
                val raw = StringBuilder()
                withContext(llmDispatcher) {
                    newConversation()
                    conversation!!.sendMessageAsync(contents).collect { part ->
                        if (gen == myGen) { raw.append(part.toString()); setLastText(stripThink(raw.toString())) }
                    }
                }
                if (gen == myGen) { finishLast(null); persistCurrent(); saveLast(text) }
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
                "Если не уверен, так и скажи."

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
