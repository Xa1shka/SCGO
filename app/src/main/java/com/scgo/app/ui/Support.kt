package com.scgo.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object SupportLinks {
    /** Telegram-канал SCGO (новости). */
    const val CHANNEL = "https://t.me/scgo_channel"
    /** Telegram-чат SCGO (ошибки и предложения). */
    const val CHAT = "https://t.me/scgo_chat"

    fun open(ctx: Context) {
        openUrl(ctx, CHAT)
    }

    /** Кладёт тег («#баг» / «#правка») в буфер обмена, чтобы вставить его в начало сообщения. */
    fun copyTag(ctx: Context, tag: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("SCGO", "$tag "))
        Toast.makeText(ctx, "Скопировано: $tag", Toast.LENGTH_SHORT).show()
    }

    /** Открывает чат SCGO для сообщения с тегом: тег уже в буфере, остаётся вставить его и написать текст. */
    fun report(ctx: Context, tag: String = TAG_FIX) {
        copyTag(ctx, tag)
        open(ctx)
    }

    const val TAG_BUG = "#баг"
    const val TAG_FIX = "#правка"

    fun openUrl(ctx: Context, url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Toast.makeText(ctx, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show() }
    }
}
