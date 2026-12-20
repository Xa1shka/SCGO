package com.scgo.app.ui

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

    fun openUrl(ctx: Context, url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Toast.makeText(ctx, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show() }
    }
}
