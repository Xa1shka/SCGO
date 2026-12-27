package com.scgo.app.ui.screens

import android.app.Activity
import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import java.io.FileOutputStream
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.scgo.app.ui.theme.FitText
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.GradientButton
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ProgressBar
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Red = Color(0xFFD0D0D5)

private fun fmtSize(b: Long): String =
    if (b >= 1_000_000_000L) "%.1f ГБ".format(b / 1_000_000_000.0) else "%d МБ".format(b / 1_000_000L)

/**
 * Раздел «AI»: сразу открывается чат. Если модели ещё нет, при первом вопросе появляется окно со списком моделей.
 * Выбрать, скачать, сменить или удалить модель можно в любой момент, не выходя из чата (нажмите на название модели вверху).
 */
@Composable
fun AiScreen() {
    val ctx = LocalContext.current
    val ai = (ctx.applicationContext as ScgoApp).container.ai
    AiChat(ai)
}

// ============================================================================ ВЫБОР И СКАЧИВАНИЕ МОДЕЛЕЙ

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelPickerDialog(ai: AiManager, slots: Map<String, ModelSlot>, activeId: String, forced: Boolean, onDismiss: () -> Unit) {
    var askDelete by remember { mutableStateOf<AiModel?>(null) }

    askDelete?.let { m ->
        ConfirmDialog(
            "Удалить модель?",
            "Файл «${m.title}» (около ${fmtSize(m.sizeBytes)}) будет удалён с телефона. " +
                "Чаты сохранятся, а модель можно скачать снова в любой момент.",
            "Удалить",
            onConfirm = { askDelete = null; ai.deleteModel(m) }, onDismiss = { askDelete = null },
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 680.dp)
                .clip(RoundedCornerShape(32.dp)).background(ScgoColors.Bg0)
                .verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (forced) "Скачайте модель" else "Модели ИИ", color = ScgoColors.TextPrimary, fontSize = 22.sp,
                    fontFamily = ScgoFonts.pixel, modifier = Modifier.weight(1f),
                )
                RoundIcon(Icons.Rounded.Close, "Закрыть") { onDismiss() }
            }
            Text(
                if (forced) "Чтобы ИИ ответил, выберите и скачайте одну модель. Ваш вопрос сохранится: когда загрузка закончится, вы вернётесь в чат."
                else "Скачивайте и меняйте модели прямо в чате. Качать можно в фоне: загрузка идёт, пока вы пользуетесь приложением.",
                color = ScgoColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Офлайн", Color.White); Pill("Приватно", Color.White); Pill("Без регистрации", Color.White)
            }

            ai.models.forEach { m ->
                ModelCard(
                    ai = ai, m = m, slot = slots[m.id] ?: ModelSlot(total = m.sizeBytes),
                    active = m.id == activeId, onDelete = { askDelete = m }, onPicked = onDismiss,
                )
            }

            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Скоро: другие модели", color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text("Ещё мощнее и ещё быстрее", color = ScgoColors.TextSecondary, fontSize = 13.sp)
                    }
                    Box(Modifier.width(10.dp))
                    Pill("Скоро", Color.White)
                }
                Gap(8.dp)
                Text(
                    "Мы готовим новые модели: умнее и мощнее для современных телефонов и быстрее для слабых. " +
                        "Появятся в обновлениях — следите за версиями.",
                    color = ScgoColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp,
                )
            }
            Text(
                "Совет: качайте по Wi-Fi, по одной модели за раз. ИИ может ошибаться: важное перепроверяйте.",
                color = ScgoColors.TextDim, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelCard(ai: AiManager, m: AiModel, slot: ModelSlot, active: Boolean, onDelete: () -> Unit, onPicked: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.title, color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(m.tagline, color = ScgoColors.TextSecondary, fontSize = 13.sp)
            }
            Box(Modifier.width(10.dp))
            Pill(fmtSize(m.sizeBytes), Color.White)
        }
        Gap(8.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(if (m.vision) "Фото + текст" else "Только текст", Color.White)
            if (active && slot.status == SlotStatus.READY) Pill("Выбрана", Color.White)
        }
        Gap(8.dp)
        Text(m.about, color = ScgoColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        Gap(14.dp)
        when (slot.status) {
            SlotStatus.DOWNLOADING -> {
                ProgressBar(slot.progress)
                Gap(8.dp)
                Text(
                    "${(slot.progress * 100).toInt()}% · ${fmtSize(slot.downloaded)} из ${fmtSize(slot.total)}",
                    color = ScgoColors.TextSecondary, fontSize = 13.sp,
                )
                Gap(10.dp)
                GhostButton("Пауза", Modifier.fillMaxWidth()) { ai.pause(m) }
            }
            SlotStatus.READY -> {
                if (active) GhostButton("Используется сейчас", Modifier.fillMaxWidth()) { }
                else GradientButton("Использовать", Modifier.fillMaxWidth()) { ai.select(m); onPicked() }
                Gap(8.dp)
                GhostButton("Удалить с телефона", Modifier.fillMaxWidth(), color = Red) { onDelete() }
            }
            SlotStatus.ABSENT -> {
                if (slot.error != null) {
                    Text(slot.error, color = ScgoColors.Danger, fontSize = 13.sp, lineHeight = 18.sp)
                    Gap(10.dp)
                }
                GradientButton(
                    if (slot.downloaded > 0) "Продолжить · ${(slot.progress * 100).toInt()}%" else "Скачать · ${fmtSize(m.sizeBytes)}",
                    Modifier.fillMaxWidth(),
                ) { ai.download(m) }
            }
        }
    }
}

// ============================================================================ ЧАТ

private data class QuickAsk(val title: String, val sub: String, val action: String)

private val quick = listOf(
    QuickAsk("Реши по фото", "Сфотографируйте задание", "camera"),
    QuickAsk("Объясни тему", "Простыми словами, с примером", "explain"),
    QuickAsk("Проверь решение", "Найдём ошибку вместе", "check"),
    QuickAsk("План подготовки", "К контрольной или экзамену", "plan"),
)

@Composable
private fun RoundIcon(icon: ImageVector, desc: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(ScgoColors.Surface2).alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled, shape = CircleShape, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = Color.White, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ScgoColors.Surface2,
        titleContentColor = ScgoColors.TextPrimary,
        textContentColor = ScgoColors.TextSecondary,
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = { Text(text, fontSize = 14.sp, lineHeight = 20.sp) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = Red) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = Color.White) } },
    )
}

@Composable
private fun AiChat(ai: AiManager) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val msgs by ai.messages.collectAsStateWithLifecycle()
    val generating by ai.generating.collectAsStateWithLifecycle()
    val engine by ai.engine.collectAsStateWithLifecycle()
    val chats by ai.chats.collectAsStateWithLifecycle()
    val currentId by ai.currentId.collectAsStateWithLifecycle()
    val slots by ai.slots.collectAsStateWithLifecycle()
    val activeId by ai.activeId.collectAsStateWithLifecycle()
    val activeReady = slots[activeId]?.status == SlotStatus.READY
    val downloading = ai.models.firstOrNull { slots[it.id]?.status == SlotStatus.DOWNLOADING }
    var picker by rememberSaveable { mutableStateOf(false) }
    var pickerForced by rememberSaveable { mutableStateOf(false) }

    var input by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<Bitmap?>(null) }
    var viewPending by remember { mutableStateOf(false) }
    var photoMenu by remember { mutableStateOf(false) }
    var chatsMenu by remember { mutableStateOf(false) }
    var gpu by remember { mutableStateOf(ai.useGpu) }
    var askDeleteChat by remember { mutableStateOf(false) }
    var askDeleteModel by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    val title = chats.firstOrNull { it.id == currentId }?.title ?: "Новый чат"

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
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (r.resultCode == Activity.RESULT_OK && !said.isNullOrBlank()) input = (input.trimEnd() + " " + said).trim()
    }

    fun openCamera() { runCatching { camera.launch(shotUri) }.onFailure { Toast.makeText(ctx, "Камера недоступна", Toast.LENGTH_SHORT).show() } }
    fun openGallery() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun startVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Говорите…")
        runCatching { speech.launch(i) }.onFailure {
            Toast.makeText(ctx, "На этом телефоне нет службы голосового ввода", Toast.LENGTH_LONG).show()
        }
    }

    fun runAction(a: String) {
        when (a) {
            "camera" -> if (ai.model.vision) openCamera()
            "gallery" -> if (ai.model.vision) openGallery()
            "voice" -> startVoice()
            "explain" -> { input = "Объясни простыми словами тему: "; focus.requestFocus() }
            "check" -> { input = "Проверь моё решение и найди ошибку:\n"; focus.requestFocus() }
            "plan" -> { input = "Составь план подготовки к контрольной по теме: "; focus.requestFocus() }
            "ask" -> focus.requestFocus()
        }
    }

    LaunchedEffect(Unit) { ai.warmUp() }
    // первая модель скачалась: возвращаемся в чат, текст вопроса остаётся в поле ввода
    LaunchedEffect(activeReady) { if (activeReady && pickerForced) { picker = false; pickerForced = false } }
    val da = DeepLink.aiAction
    LaunchedEffect(da) { if (da != null) { DeepLink.aiAction = null; runAction(da) } }
    LaunchedEffect(msgs.size, msgs.lastOrNull()?.text?.length) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1) }

    fun send() {
        if (generating) return
        if (input.isBlank() && pending == null) return
        if (!activeReady) { pickerForced = true; picker = true; return }
        ai.send(input, pending)
        input = ""; pending = null
    }

    if (picker) ModelPickerDialog(ai, slots, activeId, pickerForced) { picker = false; pickerForced = false }
    if (askDeleteChat) ConfirmDialog(
        "Удалить чат?", "Переписка «$title» будет удалена без возможности восстановления.", "Удалить",
        onConfirm = { askDeleteChat = false; ai.deleteCurrentChat() }, onDismiss = { askDeleteChat = false },
    )
    if (askDeleteModel) ConfirmDialog(
        "Удалить модель?",
        "Файл ИИ (около ${fmtSize(ai.model.sizeBytes)}) будет удалён с телефона, и ИИ перестанет отвечать. " +
            "Чаты сохранятся, а модель можно скачать снова в любой момент.",
        "Удалить",
        onConfirm = { askDeleteModel = false; ai.deleteModel() }, onDismiss = { askDeleteModel = false },
    )

    Column(Modifier.fillMaxSize()) {
        // шапка: слева — чаты, по центру — название, справа — удалить чат
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                RoundIcon(Icons.Rounded.Menu, "Чаты") { chatsMenu = true }
                DropdownMenu(
                    expanded = chatsMenu, onDismissRequest = { chatsMenu = false },
                    containerColor = ScgoColors.Surface2, modifier = Modifier.widthIn(min = 240.dp, max = 300.dp),
                ) {
                    DropdownMenuItem(
                        text = { Text("Новый чат", color = Color.White, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Rounded.Add, null, tint = Color.White) },
                        onClick = { chatsMenu = false; ai.newChat() },
                    )
                    HorizontalDivider(color = ScgoColors.Divider)
                    chats.forEach { c ->
                        val sel = c.id == currentId
                        DropdownMenuItem(
                            text = {
                                Text(
                                    c.title, color = if (sel) Color.White else ScgoColors.TextSecondary,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                            },
                            onClick = { chatsMenu = false; ai.openChat(c.id) },
                        )
                    }
                    HorizontalDivider(color = ScgoColors.Divider)
                    DropdownMenuItem(
                        text = { Text(if (gpu) "Ускорение GPU: вкл" else "Ускорение GPU: выкл", color = Color.White) },
                        leadingIcon = { Icon(Icons.Rounded.Speed, null, tint = Color.White) },
                        onClick = { gpu = !gpu; ai.setGpu(gpu) },
                    )
                    DropdownMenuItem(
                        text = { Text("Модели ИИ", color = Color.White) },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White) },
                        onClick = { chatsMenu = false; pickerForced = false; picker = true },
                    )
                    if (activeReady) DropdownMenuItem(
                        text = { Text("Удалить модель", color = Red) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = Red) },
                        onClick = { chatsMenu = false; askDeleteModel = true },
                    )
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                FitText(title, color = ScgoColors.TextPrimary, fontSize = 17.sp, minSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, wrap = true, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Box(
                    Modifier.padding(top = 2.dp).clip(RoundedCornerShape(50)).background(ScgoColors.Surface)
                        .clickable(shape = RoundedCornerShape(50)) { pickerForced = false; picker = true }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FitText(
                        if (activeReady) ai.model.title + "  ▾" else "Выбрать модель  ▾",
                        color = ScgoColors.TextSecondary, fontSize = 12.sp, minSize = 9.sp, textAlign = TextAlign.Center,
                        wrap = true, maxLines = 2,
                    )
                }
            }
            RoundIcon(Icons.Rounded.DeleteOutline, "Удалить чат", enabled = msgs.isNotEmpty()) { askDeleteChat = true }
        }

        // идущая загрузка модели: видна прямо в чате, по нажатию открывает список
        downloading?.let { m ->
            val sl = slots[m.id] ?: ModelSlot(total = m.sizeBytes)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).clip(RoundedCornerShape(18.dp))
                    .background(ScgoColors.Surface).clickable(shape = RoundedCornerShape(18.dp)) { pickerForced = false; picker = true }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("Скачиваю «${m.title}» · ${(sl.progress * 100).toInt()}%", color = ScgoColors.TextPrimary, fontSize = 13.sp)
                Gap(6.dp)
                ProgressBar(sl.progress)
            }
        }

        // состояние движка
        if (activeReady) when (engine.phase) {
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
                EmptyChat(ai.model.vision) { a -> runAction(a) }
            } else {
                LazyColumn(
                    state = list, modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(msgs, key = { it.id }) { m -> Bubble(m) }
                }
            }
        }

        if (viewPending) pending?.let { PhotoViewer(path = null, bitmap = it) { viewPending = false } }
        // превью фото
        pending?.let { bmp ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Image(
                        bmp.asImageBitmap(), "Фото", contentScale = ContentScale.Crop,
                        modifier = Modifier.size(74.dp).clip(RoundedCornerShape(16.dp)).clickable(shape = RoundedCornerShape(16.dp)) { viewPending = true },
                    )
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.7f))
                            .clickable(shape = CircleShape) { pending = null },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, "Убрать", tint = Color.White, modifier = Modifier.size(14.dp)) }
                }
                Text("Фото прикреплено. Напишите вопрос или просто отправьте.", color = ScgoColors.TextDim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(start = 10.dp))
            }
        }

        // нижняя панель: фото · поле ввода · голос · отправить
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
            if (ai.model.vision) Box {
                RoundIcon(Icons.Rounded.PhotoCamera, "Добавить фото") { photoMenu = true }
                DropdownMenu(expanded = photoMenu, onDismissRequest = { photoMenu = false }, containerColor = ScgoColors.Surface2) {
                    DropdownMenuItem(
                        text = { Text("Снять задание", color = Color.White, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null, tint = Color.White) },
                        onClick = { photoMenu = false; openCamera() },
                    )
                    DropdownMenuItem(
                        text = { Text("Выбрать из галереи", color = Color.White, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Rounded.Image, null, tint = Color.White) },
                        onClick = { photoMenu = false; openGallery() },
                    )
                }
            }
            if (ai.model.vision) Spacer(Modifier.width(8.dp))
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(24.dp)).background(ScgoColors.Surface)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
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
                        if (input.isEmpty()) Text(if (pending != null) "Что сделать с заданием?" else "Спросите что угодно…", color = ScgoColors.TextDim, fontSize = 15.sp, maxLines = 1)
                        inner()
                    },
                )
            }
            Spacer(Modifier.width(8.dp))
            RoundIcon(Icons.Rounded.Mic, "Записать голосом", enabled = !generating) { startVoice() }
            Spacer(Modifier.width(8.dp))
            val canSend = generating || input.isNotBlank() || pending != null
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(if (canSend) Color(0xFFD6D6DC) else ScgoColors.Surface2)
                    .clickable(enabled = canSend, shape = CircleShape) { if (generating) ai.stop() else send() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (generating) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward, if (generating) "Стоп" else "Отправить",
                    tint = if (canSend) Color.Black else ScgoColors.TextDim, modifier = Modifier.size(22.dp),
                )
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
        Gap(8.dp)
        Box(Modifier.size(72.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = Color.Black, modifier = Modifier.size(38.dp))
        }
        Gap(16.dp)
        Text("Чем помочь?", color = ScgoColors.TextPrimary, fontSize = 22.sp, fontFamily = ScgoFonts.pixel)
        Gap(6.dp)
        Text(if (vision) "Задайте вопрос или пришлите фото задания" else "Задайте вопрос — отвечу на русском", color = ScgoColors.TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
        Gap(22.dp)
        quick.filter { vision || it.action != "camera" }.forEach { q ->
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
    var viewer by remember { mutableStateOf(false) }
    val photo by produceState<Bitmap?>(null, m.imagePath) {
        val p = m.imagePath
        value = if (p == null) null else withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(p, BitmapFactory.Options().apply { inSampleSize = 2 }) }.getOrNull()
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 320.dp)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = if (mine) 22.dp else 6.dp, bottomEnd = if (mine) 6.dp else 22.dp))
                .background(if (mine) ScgoColors.Surface2 else ScgoColors.Surface)
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            if (!mine) Text("AI", color = ScgoColors.TextDim, fontSize = 11.sp, fontFamily = ScgoFonts.text)
            photo?.let {
                Image(
                    it.asImageBitmap(), "Фото", contentScale = ContentScale.Fit,
                    modifier = Modifier.widthIn(max = 220.dp).heightIn(max = 220.dp).clip(RoundedCornerShape(14.dp))
                        .clickable(shape = RoundedCornerShape(14.dp)) { viewer = true },
                )
                Gap(8.dp)
            }
            if (m.streaming && m.text.isEmpty()) Typing()
            else Text(
                if (mine || m.error) AnnotatedString(m.text) else mdText(m.text + if (m.streaming) " ▍" else ""),
                color = if (m.error) ScgoColors.Danger else ScgoColors.TextPrimary, fontSize = 15.sp, lineHeight = 22.sp,
            )
        }
    }
    if (viewer && m.imagePath != null) PhotoViewer(path = m.imagePath, bitmap = null) { viewer = false }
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


/**
 * Полноэкранный просмотр фото: щипок и перетаскивание, двойное нажатие — приблизить/вернуть,
 * кнопка «Приблизить» и кнопка «Скачать» (сохраняет в галерею, папка Pictures/SCGO).
 */
@Composable
private fun PhotoViewer(path: String?, bitmap: Bitmap?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val photo by produceState<Bitmap?>(bitmap, path) {
        if (bitmap == null && path != null) value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 1 }) }.getOrNull()
        }
    }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    fun zoomTo(v: Float) { scale = v.coerceIn(1f, 6f); if (scale <= 1f) offset = Offset.Zero }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            photo?.let { bmp ->
                Image(
                    bmp.asImageBitmap(), "Фото", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = { if (scale > 1.2f) zoomTo(1f) else zoomTo(2.5f) })
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                zoomTo(scale * zoom)
                                offset = if (scale > 1f) offset + pan else Offset.Zero
                            }
                        }
                        .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
                )
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(16.dp).size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
                    .clickable(shape = CircleShape, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Закрыть", tint = Color.White) }
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ViewerButton(Icons.Rounded.ZoomIn, "Приблизить") { if (scale >= 5.5f) zoomTo(1f) else zoomTo(scale * 1.8f) }
                ViewerButton(Icons.Rounded.Download, "Скачать") {
                    val b = photo ?: return@ViewerButton
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { savePhoto(ctx, b, path) }
                        Toast.makeText(ctx, if (ok) "Фото сохранено в галерею" else "Не удалось сохранить фото", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f))
            .clickable(shape = RoundedCornerShape(50), onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Сохраняет фото в галерею (Pictures/SCGO). На Android 9 и старше — в папку приложения. */
private fun savePhoto(ctx: android.content.Context, bmp: Bitmap, srcPath: String?): Boolean = runCatching {
    val name = "SCGO_${System.currentTimeMillis()}.jpg"
    if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SCGO")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
        ctx.contentResolver.openOutputStream(uri)?.use { out ->
            if (srcPath != null && File(srcPath).exists()) File(srcPath).inputStream().use { it.copyTo(out) }
            else bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
        } ?: return@runCatching false
        true
    } else {
        val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "SCGO").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        true
    }
}.getOrDefault(false)
