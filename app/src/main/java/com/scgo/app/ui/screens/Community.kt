package com.scgo.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.scgo.app.ui.SupportLinks
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.GradientButton
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.SectionTitle
import com.scgo.app.ui.theme.clickable

/** Иконка Telegram: бумажный самолётик в круге, нарисована кодом (без внешних ресурсов). */
@Composable
fun TelegramIcon(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        drawCircle(Color(0xFF29A9EB), w / 2f)
        fun p(x: Float, y: Float) = Offset(x * w, y * w)
        val plane = Path().apply {
            moveTo(p(.78f, .27f).x, p(.78f, .27f).y)
            listOf(.22f to .49f, .38f to .57f, .45f to .74f, .53f to .63f, .68f to .74f).forEach { (x, y) -> lineTo(x * w, y * w) }
            close()
        }
        drawPath(plane, Color.White)
        drawLine(Color(0xFF29A9EB), p(.38f, .57f), p(.66f, .37f), strokeWidth = w * 0.025f)
    }
}

/** Предложение вступить в канал при первом входе. Один раз; решение запоминается. */
@Composable
fun TelegramDialog(onJoin: () -> Unit, onLater: () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "tg").animateFloat(
        1f, 1.08f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "tg-pulse",
    )
    Dialog(onDismissRequest = onLater) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(ScgoColors.Surface).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TelegramIcon(72.dp, Modifier.scale(pulse))
            Gap(14.dp)
            Text("Наш Telegram-канал", color = ScgoColors.TextPrimary, fontSize = 20.sp, fontFamily = ScgoFonts.pixel, textAlign = TextAlign.Center)
            Gap(8.dp)
            Text(
                "Новости SCGO, обновления и общение с командой. В чате можно сообщать об ошибках и предлагать улучшения — " +
                    "начните сообщение с «#баг» или «#правка».",
                color = ScgoColors.TextDim, fontSize = 13.sp, textAlign = TextAlign.Center,
            )
            Gap(18.dp)
            GradientButton("Вступить", Modifier.fillMaxWidth(), onClick = onJoin)
            Gap(8.dp)
            GhostButton("Не сейчас", Modifier.fillMaxWidth(), onClick = onLater)
        }
    }
}

private fun copyTag(ctx: Context, tag: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("SCGO", "$tag "))
    Toast.makeText(ctx, "Скопировано: $tag", Toast.LENGTH_SHORT).show()
}

/** Раздел настроек: Telegram-канал и обратная связь. */
@Composable
fun CommunitySection() {
    val ctx = LocalContext.current
    SectionTitle("Сообщество")
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TelegramIcon(44.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Telegram-канал SCGO", color = ScgoColors.TextPrimary, fontSize = 16.sp)
                Text("t.me/scgo_official", color = ScgoColors.TextDim, fontSize = 12.sp)
            }
        }
        Gap(12.dp)
        GradientButton("Вступить в канал", Modifier.fillMaxWidth()) { SupportLinks.openUrl(ctx, SupportLinks.TELEGRAM) }
    }
    SectionTitle("Обратная связь")
    GlassCard(Modifier.fillMaxWidth()) {
        Text(
            "В чате можно сообщать об ошибках и предлагать улучшения. Начните сообщение с «#баг» (ошибка) или «#правка» (идея, улучшение) — так мы быстрее его заметим.",
            color = ScgoColors.TextSecondary, fontSize = 13.sp,
        )
        Gap(12.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("#баг", "#правка").forEach { tag ->
                Text(
                    "$tag  ⧉", color = ScgoColors.TextPrimary, fontSize = 13.sp, fontFamily = ScgoFonts.pixel,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(ScgoColors.Surface2)
                        .clickable(shape = RoundedCornerShape(50)) { copyTag(ctx, tag) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        Gap(10.dp)
        GhostButton("Написать в чат", Modifier.fillMaxWidth()) { SupportLinks.openUrl(ctx, SupportLinks.TELEGRAM) }
    }
}
