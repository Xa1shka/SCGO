package com.scgo.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Режим правки: кнопки не срабатывают, нажатие открывает выбор цвета. */
object UiEdit {
    var on by mutableStateOf(false)
    /** Ключ цвета и подпись для диалога. */
    var pick by mutableStateOf<Pair<String, String>?>(null)

    fun color(key: String): Color? = SubjectColors.overrides[key.trim().lowercase()]?.let { Color(it) }
}

/** Вкладка, внутри которой рисуется элемент. null — нижняя панель и диалоги: там всё работает как обычно. */
val LocalUiTab = compositionLocalOf<String?> { null }

/** Для переключателей: в режиме правки значение не меняется. */
@Composable
fun <T> editGuard(action: (T) -> Unit): (T) -> Unit {
    val editing = LocalUiTab.current != null && UiEdit.on
    return { v -> if (!editing) action(v) }
}
