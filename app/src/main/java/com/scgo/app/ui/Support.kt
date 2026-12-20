package com.scgo.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object SupportLinks {
    /** Ссылка на Telegram-поддержку. Пока пусто — впишите, например, "https://t.me/ваш_ник". */
    const val TELEGRAM = ""

    fun open(ctx: Context) {
        if (TELEGRAM.isBlank()) {
            Toast.makeText(ctx, "Ссылка на поддержку скоро появится", Toast.LENGTH_SHORT).show()
        } else openUrl(ctx, TELEGRAM)
    }

    fun openUrl(ctx: Context, url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Toast.makeText(ctx, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show() }
    }
}
