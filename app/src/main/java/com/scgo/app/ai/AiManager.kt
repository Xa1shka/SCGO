package com.scgo.app.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.StatFs
import android.media.ExifInterface as AxExif
import androidx.glance.appwidget.updateAll
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.genai.llminference.GraphOptions
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
import java.io.File
import java.io.FileOutputStream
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
    val image: Bitmap? = null,
    val streaming: Boolean = false,
    val error: Boolean = false,
)

/**
 * Локальный ИИ: скачивание/импорт модели, загрузка в память и чат (в т.ч. с фото).
 * Всё работает на устройстве, интернет нужен только для скачивания модели.
 */
class AiManager(context: Context) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val prefs = app.getSharedPreferences("scgo_ai", Context.MODE_PRIVATE)
    private val dir = File(app.filesDir, "ai").apply { mkdirs() }
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val jobs = HashMap<String, Job>()
    private val loadLock = Mutex()

    private val _slots = MutableStateFlow<Map<String, ModelSlot>>(emptyMap())
    val slots: StateFlow<Map<String, ModelSlot>> = _slots.asStateFlow()
    private val _models = MutableStateFlow<List<AiModel>>(emptyList())
    val models: StateFlow<List<AiModel>> = _models.asStateFlow()
    private val _engine = MutableStateFlow(EngineState())
    val engine: StateFlow<EngineState> = _engine.asStateFlow()
    private val _messages = MutableStateFlow<List<ChatMsg>>(emptyList())
    val messages: StateFlow<List<ChatMsg>> = _messages.asStateFlow()
    private val _generating = MutableStateFlow(false)
    val generating: StateFlow<Boolean> = _generating.asStateFlow()
    private val _active = MutableStateFlow(prefs.getString("active", null))
    val active: StateFlow<String?> = _active.asStateFlow()

    private var llm: LlmInference? = null
    private var session: LlmInferenceSession? = null
    private var loadedId: String? = null
    private var loadedGpu = false
    private var freshSession = true
    private var nextId = 1L

    var hfToken: String
        get() = prefs.getString("hf_token", "") ?: ""
        set(v) { prefs.edit().putString("hf_token", v.trim()).apply() }
    var useGpu: Boolean
        get() = prefs.getBoolean("gpu", false)
        set(v) { prefs.edit().putBoolean("gpu", v).apply() }

    val lastQuestion: String get() = prefs.getString("last_q", "") ?: ""
    val lastAnswer: String get() = prefs.getString("last_a", "") ?: ""

    init { refresh() }

    // ------------------------------------------------------------------ каталог и состояние файлов

    private fun customModel(): AiModel? {
        val f = File(dir, "custom.task")
        if (!f.exists()) return null
        val name = prefs.getString("custom_name", "Своя модель") ?: "Своя модель"
        val vision = prefs.getBoolean("custom_vision", false)
        return AiModel(
            id = AiCatalog.CUSTOM_ID, title = name, tagline = if (vision) "Импортирована · фото" else "Импортирована",
            about = "Файл, который вы загрузили сами.", sizeBytes = f.length(), url = "", fileName = "custom.task",
            vision = vision, gated = false, maxTokens = if (vision) 4096 else 1280,
        )
    }

    fun model(id: String?): AiModel? = _models.value.firstOrNull { it.id == id }

    private fun refresh() {
        val all = AiCatalog.builtin + listOfNotNull(customModel())
        _models.value = all
        val old = _slots.value
        _slots.value = all.associate { m ->
            val f = File(dir, m.fileName)
            val part = File(dir, m.fileName + ".part")
            val prev = old[m.id]
            m.id to when {
                f.exists() && f.length() > 0 -> ModelSlot(SlotStatus.READY, f.length(), f.length())
                prev != null && prev.status == SlotStatus.DOWNLOADING -> prev
                else -> ModelSlot(SlotStatus.ABSENT, part.takeIf { it.exists() }?.length() ?: 0L, m.sizeBytes, prev?.error)
            }
        }
    }

    private fun setSlot(id: String, s: ModelSlot) { _slots.update { it + (id to s) } }

    fun hasReadyModel(): Boolean = _slots.value.any { it.value.status == SlotStatus.READY }

    fun select(id: String) {
        if (_active.value != id) { stop(); _messages.value = emptyList(); session?.let { runCatching { it.close() }; session = null } }
        _active.value = id
        prefs.edit().putString("active", id).apply()
    }

    // ------------------------------------------------------------------ скачивание

    fun download(m: AiModel) {
        if (jobs[m.id]?.isActive == true) return
        val free = runCatching { StatFs(dir.path).availableBytes }.getOrDefault(Long.MAX_VALUE)
        val part = File(dir, m.fileName + ".part")
        if (free < m.sizeBytes - part.length() + 200_000_000L) {
            setSlot(m.id, ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes, "Не хватает места: нужно около ${(m.sizeBytes - part.length()) / 1_000_000_000L + 1} ГБ свободно"))
            return
        }
        setSlot(m.id, ModelSlot(SlotStatus.DOWNLOADING, part.length(), m.sizeBytes))
        jobs[m.id] = scope.launch(Dispatchers.IO) {
            try {
                var have = part.length()
                val req = Request.Builder().url(m.url).apply {
                    if (have > 0) header("Range", "bytes=$have-")
                    if (m.gated && hfToken.isNotBlank()) header("Authorization", "Bearer $hfToken")
                }.build()
                http.newCall(req).execute().use { r ->
                    when {
                        r.code == 401 || r.code == 403 -> error(
                            if (hfToken.isBlank()) "Нужен токен Hugging Face: войдите на сайте, примите лицензию модели и вставьте токен ниже"
                            else "Нет доступа: примите лицензию модели на странице Hugging Face и проверьте токен"
                        )
                        r.code == 416 -> { /* файл уже докачан */ }
                        !r.isSuccessful -> error("Сервер ответил ${r.code}")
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
                                            setSlot(m.id, ModelSlot(SlotStatus.DOWNLOADING, done, total))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val dst = File(dir, m.fileName)
                if (part.length() < 20_000_000L) { part.delete(); error("Скачался не файл модели. Проверьте токен и лицензию.") }
                dst.delete()
                if (!part.renameTo(dst)) error("Не удалось сохранить файл модели")
                refresh()
                select(m.id)
            } catch (e: CancellationException) {
                setSlot(m.id, ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes))
                throw e
            } catch (e: Exception) {
                setSlot(m.id, ModelSlot(SlotStatus.ABSENT, part.length(), m.sizeBytes, e.message ?: "Ошибка загрузки"))
            }
        }
    }

    fun pause(m: AiModel) { jobs[m.id]?.cancel() }

    fun delete(m: AiModel) {
        jobs[m.id]?.cancel()
        scope.launch {
            if (loadedId == m.id) unload()
            withContext(Dispatchers.IO) {
                File(dir, m.fileName).delete(); File(dir, m.fileName + ".part").delete()
            }
            if (_active.value == m.id) { _active.value = null; prefs.edit().remove("active").apply() }
            refresh()
        }
    }

    /** Импорт файла модели (.task), выбранного на телефоне. */
    fun import(uri: Uri, displayName: String, onDone: (String?) -> Unit) {
        val id = AiCatalog.CUSTOM_ID
        setSlot(id, ModelSlot(SlotStatus.DOWNLOADING, 0, 1))
        scope.launch(Dispatchers.IO) {
            val tmp = File(dir, "custom.task.part")
            try {
                val total = app.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                app.contentResolver.openInputStream(uri)!!.use { inp ->
                    FileOutputStream(tmp).use { out ->
                        val buf = ByteArray(256 * 1024); var done = 0L; var tick = 0L
                        while (true) {
                            val n = inp.read(buf); if (n < 0) break
                            out.write(buf, 0, n); done += n
                            val now = System.currentTimeMillis()
                            if (now - tick > 300) { tick = now; setSlot(id, ModelSlot(SlotStatus.DOWNLOADING, done, if (total > 0) total else done + 1)) }
                        }
                    }
                }
                if (loadedId == id) unload()
                val dst = File(dir, "custom.task"); dst.delete(); tmp.renameTo(dst)
                val n = displayName.removeSuffix(".task").ifBlank { "Своя модель" }
                prefs.edit().putString("custom_name", n).putBoolean("custom_vision", n.contains("3n", true) || n.contains("vision", true)).apply()
                refresh(); select(id)
                onDone(null)
            } catch (e: Exception) {
                tmp.delete(); refresh()
                onDone(e.message ?: "Не удалось прочитать файл")
            }
        }
    }

    // ------------------------------------------------------------------ загрузка модели в память

    fun warmUp() {
        val m = model(_active.value) ?: return
        if (_slots.value[m.id]?.status != SlotStatus.READY) return
        scope.launch { ensureLoaded(m) }
    }

    private suspend fun ensureLoaded(m: AiModel): Boolean = loadLock.withLock {
        if (loadedId == m.id && loadedGpu == useGpu && llm != null && session != null) return true
        _engine.value = EngineState(m.id, EnginePhase.LOADING)
        withContext(Dispatchers.Default) {
            try {
                unloadNow()
                val opts = LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(File(dir, m.fileName).absolutePath)
                    .setMaxTokens(m.maxTokens)
                    .setPreferredBackend(if (useGpu) LlmInference.Backend.GPU else LlmInference.Backend.CPU)
                    .setMaxNumImages(if (m.vision) 1 else 0)
                    .build()
                llm = LlmInference.createFromOptions(app, opts)
                loadedId = m.id; loadedGpu = useGpu
                newSession(m)
                _engine.value = EngineState(m.id, EnginePhase.READY)
                true
            } catch (e: Throwable) {
                unloadNow()
                _engine.value = EngineState(m.id, EnginePhase.ERROR,
                    "Не удалось запустить модель: ${e.message ?: e.javaClass.simpleName}. Попробуйте другую модель или выключите GPU.")
                false
            }
        }
    }

    private fun newSession(m: AiModel) {
        runCatching { session?.close() }
        val so = LlmInferenceSession.LlmInferenceSessionOptions.builder()
            .setTopK(40).setTopP(0.95f).setTemperature(0.7f)
            .apply { if (m.vision) setGraphOptions(GraphOptions.builder().setEnableVisionModality(true).build()) }
            .build()
        session = LlmInferenceSession.createFromOptions(llm!!, so)
        freshSession = true
    }

    private fun unloadNow() {
        runCatching { session?.close() }; runCatching { llm?.close() }
        session = null; llm = null; loadedId = null
    }

    suspend fun unload() = loadLock.withLock {
        withContext(Dispatchers.Default) { unloadNow() }
        _engine.value = EngineState()
    }

    fun retryLoad() { _engine.value = EngineState(); warmUp() }

    // ------------------------------------------------------------------ чат

    fun clearChat() {
        stop()
        _messages.value = emptyList()
        val m = model(loadedId) ?: return
        scope.launch { loadLock.withLock { withContext(Dispatchers.Default) { runCatching { newSession(m) } } } }
    }

    fun stop() {
        runCatching { session?.cancelGenerateResponseAsync() }
        finishLast(null)
    }

    private fun finishLast(error: String?) {
        _messages.update { list ->
            if (list.isEmpty() || !list.last().streaming) list
            else {
                val l = list.last()
                list.dropLast(1) + l.copy(
                    streaming = false,
                    error = error != null,
                    text = if (error != null) (l.text.ifBlank { "" } + (if (l.text.isBlank()) "" else "\n\n") + error) else l.text.ifBlank { "(пустой ответ)" },
                )
            }
        }
        _generating.value = false
    }

    private fun appendToLast(part: String) {
        _messages.update { list ->
            if (list.isEmpty() || !list.last().streaming) list
            else list.dropLast(1) + list.last().let { it.copy(text = it.text + part) }
        }
    }

    fun send(textRaw: String, image: Bitmap?) {
        if (_generating.value) return
        val m = model(_active.value) ?: return
        val text = textRaw.trim().ifBlank { if (image != null) "Реши задание на фото. Объясни решение по шагам и дай ответ." else return }
        val img = if (m.vision) image else null
        _generating.value = true
        _messages.update { it + ChatMsg(nextId++, true, textRaw.trim().ifBlank { "Реши задание на фото" }, img) + ChatMsg(nextId++, false, "", streaming = true) }
        scope.launch {
            if (!ensureLoaded(m)) { finishLast(_engine.value.error ?: "Модель не запущена"); return@launch }
            try {
                val s = session ?: error("Сессия не создана")
                val prompt = if (freshSession) SYSTEM + "\n\n" + text else text
                s.addQueryChunk(prompt)
                freshSession = false
                if (img != null) s.addImage(BitmapImageBuilder(img).build())
                s.generateResponseAsync { partial, done ->
                    if (partial.isNotEmpty()) appendToLast(partial)
                    if (done) {
                        finishLast(null)
                        saveLast(text)
                    }
                }
            } catch (e: Throwable) {
                // Скорее всего переполнился контекст: начинаем диалог заново, чтобы модель не «застряла».
                loadLock.withLock { runCatching { newSession(m) } }
                finishLast("Контекст диалога заполнен или произошла ошибка (${e.message ?: e.javaClass.simpleName}). Диалог для модели сброшен — задайте вопрос ещё раз.")
            }
        }
    }

    private fun saveLast(q: String) {
        val a = _messages.value.lastOrNull { !it.fromUser }?.text.orEmpty()
        prefs.edit().putString("last_q", q.take(120)).putString("last_a", a.take(400)).apply()
        scope.launch { runCatching { com.scgo.app.widgets.AiWidget().updateAll(app) } }
    }

    companion object {
        private const val SYSTEM =
            "Ты — школьный AI-помощник приложения SCGO. Отвечай по-русски, дружелюбно и по делу. " +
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
