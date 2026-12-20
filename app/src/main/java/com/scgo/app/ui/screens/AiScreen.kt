package com.scgo.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.DeepLink
import com.scgo.app.ScgoApp
import com.scgo.app.ai.AiManager
import com.scgo.app.ai.AiModel
import com.scgo.app.ai.ChatMsg
import com.scgo.app.ai.EnginePhase
import com.scgo.app.ai.ModelSlot
import com.scgo.app.ai.SlotStatus
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.GradientButton
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ProgressBar
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoField
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.SectionTitle
import com.scgo.app.ui.theme.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun fmtSize(b: Long): String =
    if (b >= 1_000_000_000L) "%.1f ГБ".format(b / 1_000_000_000.0) else "%d МБ".format(b / 1_000_000L)

/** Раздел «AI»: выбор и установка локальной модели + чат (в том числе с фото заданий). */
@Composable
fun AiScreen() {
    val ctx = LocalContext.current
    val ai = (ctx.applicationContext as ScgoApp).container.ai
    val slots by ai.slots.collectAsStateWithLifecycle()
    val active by ai.active.collectAsStateWithLifecycle()
    val activeReady = slots[active]?.status == SlotStatus.READY
    var chatOpen by rememberSaveable { mutableStateOf(activeReady) }

    // из виджета: сразу в чат (если модель есть)
    val action = DeepLink.aiAction
    LaunchedEffect(action, activeReady) { if (action != null && activeReady) chatOpen = true }

    if (chatOpen && activeReady) {
        BackHandler { chatOpen = false }
        AiChat(ai) { chatOpen = false }
    } else {
        if (action != null) LaunchedEffect(action) { DeepLink.aiAction = null }
        AiHub(ai) { id -> ai.select(id); chatOpen = true }
    }
}

// ============================================================================ ХАБ: модели

@Composable
private fun AiHub(ai: AiManager, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val models by ai.models.collectAsStateWithLifecycle()
    val slots by ai.slots.collectAsStateWithLifecycle()
    var token by remember { mutableStateOf(ai.hfToken) }
    var gpu by remember { mutableStateOf(ai.useGpu) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = runCatching {
                ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
                }
            }.getOrNull() ?: "Своя модель"
            ai.import(uri, name) { err ->
                scope.launch(Dispatchers.Main) {
                    Toast.makeText(ctx, err ?: "Модель добавлена", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("AI", color = ScgoColors.TextPrimary, fontSize = 26.sp, fontFamily = ScgoFonts.pixel)

        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(Color.White),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.AutoAwesome, null, tint = Color.Black, modifier = Modifier.size(26.dp)) }
                Column(Modifier.padding(start = 14.dp)) {
                    Text("Свой ИИ в телефоне", color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("Скачайте один раз — дальше без интернета", color = ScgoColors.TextSecondary, fontSize = 13.sp)
                }
            }
            Gap(12.dp)
            Text(
                "Задавайте вопросы, просите объяснить тему или проверить решение. Если модель понимает фото, " +
                    "просто сфотографируйте задание — ИИ разберёт его по шагам. Ваши запросы и фото не уходят в сеть.",
                color = ScgoColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp,
            )
            Gap(12.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Офлайн", Color.White); Pill("Фото задач", Color.White); Pill("Приватно", Color.White)
            }
        }

        SectionTitle("Текст")
        models.filter { !it.vision }.forEach { m -> ModelCard(m, slots[m.id] ?: ModelSlot(), ai, onOpen) }
        SectionTitle("Картинки")
        models.filter { it.vision }.forEach { m -> ModelCard(m, slots[m.id] ?: ModelSlot(), ai, onOpen) }

        if (models.any { it.gated && slots[it.id]?.status != SlotStatus.READY }) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Доступ к Gemma", color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Gap(6.dp)
                Text(
                    "Gemma распространяется по лицензии Google. 1) Войдите на huggingface.co и нажмите «Agree» на странице модели. " +
                        "2) Создайте токен (Settings → Access Tokens, право Read) и вставьте сюда. Токен хранится только на телефоне.",
                    color = ScgoColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp,
                )
                Gap(10.dp)
                ScgoField(token, { token = it; ai.hfToken = it }, "Токен Hugging Face", password = true)
                Gap(10.dp)
                models.firstOrNull { it.gated }?.pageUrl?.let { url ->
                    GhostButton("Открыть страницу модели", Modifier.fillMaxWidth()) {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text("Своя модель", color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Gap(4.dp)
            Text(
                "Уже скачали файл .task (формат MediaPipe) на телефон? Выберите его — загрузка не понадобится.",
                color = ScgoColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp,
            )
            Gap(10.dp)
            GhostButton("Выбрать файл", Modifier.fillMaxWidth()) { picker.launch(arrayOf("*/*")) }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ускорение GPU", color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Быстрее на мощных телефонах, но не везде работает. Если модель не запускается — выключите.", color = ScgoColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Switch(
                    checked = gpu, onCheckedChange = { gpu = it; ai.useGpu = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color.White, checkedThumbColor = Color.Black, uncheckedTrackColor = ScgoColors.Surface2, uncheckedThumbColor = ScgoColors.TextDim, uncheckedBorderColor = ScgoColors.Surface2),
                )
            }
        }

        Text(
            "Совет: качайте по Wi-Fi — файлы большие. Первая загрузка модели в память занимает до минуты, ответы на слабых телефонах идут медленно. ИИ может ошибаться: важное перепроверяйте.",
            color = ScgoColors.TextDim, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 4.dp),
        )
        Gap(8.dp)
    }
}

@Composable
private fun ModelCard(m: AiModel, slot: ModelSlot, ai: AiManager, onOpen: (String) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.title, color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(m.tagline, color = ScgoColors.TextSecondary, fontSize = 13.sp)
            }
            Pill(fmtSize(if (slot.status == SlotStatus.READY) slot.downloaded else m.sizeBytes), Color.White)
        }
        Gap(8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (m.vision) Pill("Фото", Color.White) else Pill("Текст", Color.White)
            if (slot.status == SlotStatus.READY) Pill("Установлена", Color.White)
        }
        Gap(8.dp)
        Text(m.about, color = ScgoColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        Gap(12.dp)
        when (slot.status) {
            SlotStatus.READY -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GradientButton("Открыть чат", Modifier.weight(1f)) { onOpen(m.id) }
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(ScgoColors.Surface2).clickable(shape = CircleShape) { ai.delete(m) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.DeleteOutline, "Удалить", tint = ScgoColors.TextSecondary) }
            }
            SlotStatus.DOWNLOADING -> {
                ProgressBar(slot.progress)
                Gap(8.dp)
                Text(
                    if (m.url.isEmpty()) "Копирую файл… ${fmtSize(slot.downloaded)}"
                    else "${(slot.progress * 100).toInt()}% · ${fmtSize(slot.downloaded)} из ${fmtSize(slot.total)}",
                    color = ScgoColors.TextSecondary, fontSize = 13.sp,
                )
                if (m.url.isNotEmpty()) {
                    Gap(10.dp)
                    GhostButton("Пауза", Modifier.fillMaxWidth()) { ai.pause(m) }
                }
            }
            SlotStatus.ABSENT -> {
                if (slot.error != null) {
                    Text(slot.error, color = ScgoColors.Danger, fontSize = 13.sp, lineHeight = 18.sp)
                    Gap(10.dp)
                }
                if (m.url.isNotEmpty()) {
                    GradientButton(
                        if (slot.downloaded > 0) "Продолжить · ${(slot.progress * 100).toInt()}%" else "Скачать · ${fmtSize(m.sizeBytes)}",
                        Modifier.fillMaxWidth(),
                    ) { ai.download(m) }
                }
            }
        }
    }
}

// ============================================================================ ЧАТ

private data class QuickAsk(val title: String, val sub: String, val action: String, val needsVision: Boolean = false)

private val quick = listOf(
    QuickAsk("Реши по фото", "Сфотографируйте задание", "camera", true),
    QuickAsk("Объясни тему", "Простыми словами, с примером", "explain"),
    QuickAsk("Проверь решение", "Найдём ошибку вместе", "check"),
    QuickAsk("План подготовки", "К контрольной или экзамену", "plan"),
)

@Composable
private fun AiChat(ai: AiManager, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val active by ai.active.collectAsStateWithLifecycle()
    val models by ai.models.collectAsStateWithLifecycle()
    val model = models.firstOrNull { it.id == active }
    val msgs by ai.messages.collectAsStateWithLifecycle()
    val generating by ai.generating.collectAsStateWithLifecycle()
    val engine by ai.engine.collectAsStateWithLifecycle()
    val slots by ai.slots.collectAsStateWithLifecycle()
    val vision = model?.vision == true

    var input by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<Bitmap?>(null) }
    var menu by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()

    fun setImage(uri: Uri) {
        scope.launch {
            val bmp = withContext(Dispatchers.IO) { AiManager.decodeScaled(ctx, uri) }
            if (bmp != null) pending = bmp else Toast.makeText(ctx, "Не удалось открыть фото", Toast.LENGTH_SHORT).show()
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) setImage(uri) }
    val shot = remember { File(ctx.cacheDir, "ai/shot.jpg").apply { parentFile?.mkdirs() } }
    val shotUri = remember { FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", shot) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) setImage(shotUri) }

    fun openCamera() { runCatching { camera.launch(shotUri) }.onFailure { Toast.makeText(ctx, "Камера недоступна", Toast.LENGTH_SHORT).show() } }
    fun openGallery() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    fun runAction(a: String) {
        when (a) {
            "camera" -> if (vision) openCamera() else { input = "Реши задачу: "; focus.requestFocus() }
            "gallery" -> if (vision) openGallery()
            "explain" -> { input = "Объясни простыми словами тему: "; focus.requestFocus() }
            "check" -> { input = "Проверь моё решение и найди ошибку:\n"; focus.requestFocus() }
            "plan" -> { input = "Составь план подготовки к контрольной по теме: "; focus.requestFocus() }
            "ask" -> focus.requestFocus()
        }
    }

    LaunchedEffect(Unit) { ai.warmUp() }
    val da = DeepLink.aiAction
    LaunchedEffect(da) { if (da != null) { DeepLink.aiAction = null; runAction(da) } }
    LaunchedEffect(msgs.size, msgs.lastOrNull()?.text?.length) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1) }

    fun send() {
        if (generating) return
        if (input.isBlank() && pending == null) return
        ai.send(input, pending)
        input = ""; pending = null
    }

    Column(Modifier.fillMaxSize()) {
        // шапка
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).clickable(shape = CircleShape) { onBack() }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", tint = ScgoColors.TextPrimary)
            }
            Text("AI", color = ScgoColors.TextPrimary, fontSize = 22.sp, fontFamily = ScgoFonts.pixel, modifier = Modifier.weight(1f).padding(start = 4.dp))
            if (msgs.isNotEmpty()) {
                Box(Modifier.size(42.dp).clip(CircleShape).clickable(shape = CircleShape) { ai.clearChat() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.DeleteOutline, "Очистить чат", tint = ScgoColors.TextSecondary)
                }
            }
        }

        // выбор ИИ: «Текст» / «Картинки», под ним — название модели
        KindSwitch(
            vision = vision, model = model, models = models, slots = slots,
            onPick = { id -> ai.select(id) }, onManage = onBack,
        )

        // состояние движка
        when (engine.phase) {
            EnginePhase.LOADING -> Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Загружаю модель в память… это занимает до минуты", color = ScgoColors.TextSecondary, fontSize = 12.sp)
                Gap(6.dp)
                LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)), color = Color.White, trackColor = ScgoColors.Surface2)
            }
            EnginePhase.ERROR -> Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text(engine.error ?: "Ошибка", color = ScgoColors.Danger, fontSize = 12.sp, lineHeight = 17.sp)
                Gap(8.dp)
                GhostButton("Повторить", Modifier.fillMaxWidth()) { ai.retryLoad() }
            }
            else -> {}
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (msgs.isEmpty()) {
                EmptyChat(vision) { a -> runAction(a) }
            } else {
                LazyColumn(
                    state = list, modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(msgs, key = { _, m -> m.id }) { _, m -> Bubble(m) }
                }
            }
        }

        // превью фото
        pending?.let { bmp ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Image(bmp.asImageBitmap(), null, Modifier.size(74.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.7f))
                            .clickable(shape = CircleShape) { pending = null },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, "Убрать", tint = Color.White, modifier = Modifier.size(14.dp)) }
                }
                Text("Фото прикреплено. Напишите вопрос или просто отправьте.", color = ScgoColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp))
            }
        }

        // поле ввода
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (vision) {
                Box {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(ScgoColors.Surface2).clickable(shape = CircleShape) { menu = true },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.PhotoCamera, "Фото", tint = Color.White) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = ScgoColors.Surface2) {
                        DropdownMenuItem(
                            text = { Text("Снять задание", color = Color.White) },
                            leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null, tint = Color.White) },
                            onClick = { menu = false; openCamera() },
                        )
                        DropdownMenuItem(
                            text = { Text("Выбрать из галереи", color = Color.White) },
                            leadingIcon = { Icon(Icons.Rounded.Image, null, tint = Color.White) },
                            onClick = { menu = false; openGallery() },
                        )
                    }
                }
                Box(Modifier.size(8.dp))
            }
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(26.dp)).background(ScgoColors.Surface)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = input, onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = TextStyle(color = ScgoColors.TextPrimary, fontSize = 15.sp, lineHeight = 21.sp),
                    cursorBrush = SolidColor(Color.White),
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    decorationBox = { inner ->
                        if (input.isEmpty()) Text(if (vision && pending != null) "Что сделать с заданием?" else "Спросите что угодно…", color = ScgoColors.TextDim, fontSize = 15.sp)
                        inner()
                    },
                )
            }
            Box(Modifier.size(8.dp))
            val canSend = generating || input.isNotBlank() || pending != null
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(if (canSend) Color.White else ScgoColors.Surface2)
                    .clickable(enabled = canSend, shape = CircleShape) { if (generating) ai.stop() else send() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (generating) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward, if (generating) "Стоп" else "Отправить",
                    tint = if (canSend) Color.Black else ScgoColors.TextDim,
                )
            }
        }
    }
}

@Composable
private fun KindSwitch(
    vision: Boolean, model: AiModel?, models: List<AiModel>, slots: Map<String, ModelSlot>,
    onPick: (String) -> Unit, onManage: () -> Unit,
) {
    val ctx = LocalContext.current
    fun installed(v: Boolean) = models.filter { it.vision == v && slots[it.id]?.status == SlotStatus.READY }
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(ScgoColors.Surface).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(false to "Текст", true to "Картинки").forEach { (v, label) ->
                val sel = vision == v
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(if (sel) Color.White else Color.Transparent)
                        .clickable(shape = RoundedCornerShape(50)) {
                            if (!sel) {
                                val first = installed(v).firstOrNull()
                                if (first != null) onPick(first.id)
                                else {
                                    Toast.makeText(ctx, if (v) "Нет модели с фото — скачайте её в разделе моделей" else "Нет текстовой модели — скачайте её", Toast.LENGTH_SHORT).show()
                                    onManage()
                                }
                            }
                        }
                        .padding(horizontal = 26.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = if (sel) Color.Black else ScgoColors.TextSecondary, fontSize = 14.sp, fontFamily = ScgoFonts.pixel) }
            }
        }
        Gap(6.dp)
        Box {
            Text(
                (model?.title ?: "Модель не выбрана") + "  ▾",
                color = ScgoColors.TextSecondary, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(shape = RoundedCornerShape(50)) { menu = true }.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = ScgoColors.Surface2) {
                installed(vision).forEach { m ->
                    DropdownMenuItem(
                        text = { Column { Text(m.title, color = Color.White); Text(m.tagline, color = ScgoColors.TextDim, fontSize = 12.sp) } },
                        onClick = { menu = false; onPick(m.id) },
                    )
                }
                DropdownMenuItem(text = { Text("Все модели…", color = Color.White) }, onClick = { menu = false; onManage() })
            }
        }
    }
}

@Composable
private fun EmptyChat(vision: Boolean, onAction: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Gap(12.dp)
        Box(Modifier.size(72.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = Color.Black, modifier = Modifier.size(38.dp))
        }
        Gap(16.dp)
        Text("Чем помочь?", color = ScgoColors.TextPrimary, fontSize = 22.sp, fontFamily = ScgoFonts.pixel)
        Gap(6.dp)
        Text(
            if (vision) "Задайте вопрос или пришлите фото задания" else "Задайте вопрос — эта модель отвечает текстом",
            color = ScgoColors.TextSecondary, fontSize = 14.sp,
        )
        Gap(22.dp)
        quick.filter { vision || !it.needsVision }.forEach { q ->
            GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), corner = 22.dp, onClick = { onAction(q.action) }) {
                Text(q.title, color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(q.sub, color = ScgoColors.TextSecondary, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMsg) {
    val mine = m.fromUser
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 320.dp)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = if (mine) 22.dp else 6.dp, bottomEnd = if (mine) 6.dp else 22.dp))
                .background(if (mine) ScgoColors.Surface2 else ScgoColors.Surface)
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            if (!mine) Text("AI", color = ScgoColors.TextDim, fontSize = 11.sp, fontFamily = ScgoFonts.pixel)
            m.image?.let {
                Image(it.asImageBitmap(), null, Modifier.widthIn(max = 220.dp).heightIn(max = 220.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Fit)
                Gap(8.dp)
            }
            if (m.streaming && m.text.isEmpty()) Typing()
            else Text(
                if (mine || m.error) AnnotatedString(m.text) else mdText(m.text + if (m.streaming) " ▍" else ""),
                color = if (m.error) ScgoColors.Danger else ScgoColors.TextPrimary, fontSize = 15.sp, lineHeight = 22.sp,
            )
        }
    }
}

@Composable
private fun Typing() {
    val t = rememberInfiniteTransition(label = "typing")
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { i ->
            val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(520, delayMillis = i * 140), RepeatMode.Reverse), label = "dot$i")
            Box(Modifier.size(8.dp).alpha(a).clip(CircleShape).background(Color.White))
        }
    }
}

/** Лёгкий markdown: **жирный**, `код`, заголовки # и маркеры списка. */
private fun mdText(src: String): AnnotatedString = buildAnnotatedString {
    val bold = SpanStyle(fontWeight = FontWeight.Bold)
    val code = SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0xFF34343A))
    val inline = Regex("\\*\\*(.+?)\\*\\*|`(.+?)`")
    fun inl(s: String) {
        var i = 0
        for (m in inline.findAll(s)) {
            append(s.substring(i, m.range.first))
            if (m.groupValues[1].isNotEmpty()) withStyle(bold) { append(m.groupValues[1]) }
            else withStyle(code) { append(m.groupValues[2]) }
            i = m.range.last + 1
        }
        append(s.substring(i))
    }
    src.lines().forEachIndexed { n, raw ->
        if (n > 0) append("\n")
        val h = Regex("^#{1,6}\\s+").find(raw)
        if (h != null) withStyle(bold) { inl(raw.substring(h.range.last + 1)) }
        else inl(raw.replace(Regex("^(\\s*)[*-]\\s+"), "$1• "))
    }
}
