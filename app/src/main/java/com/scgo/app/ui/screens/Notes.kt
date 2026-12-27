package com.scgo.app.ui.screens

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.GradientButton
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoField
import com.scgo.app.ui.theme.clickable
import org.json.JSONArray

/** Заметки: хранятся на телефоне и переживают перезапуск приложения. */
@Composable
fun NotesCard() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("scgo_notes", Context.MODE_PRIVATE) }
    var notes by remember {
        mutableStateOf(runCatching {
            val a = JSONArray(prefs.getString("list", "[]"))
            List(a.length()) { a.getString(it) }
        }.getOrDefault(emptyList()))
    }
    var draft by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    fun save(next: List<String>) {
        notes = next
        prefs.edit().putString("list", JSONArray(next).toString()).apply()
    }
    GlassCard(Modifier.fillMaxWidth().animateContentSize()) {
        Text("Заметки", color = ScgoColors.TextPrimary, fontSize = 18.sp)
        Gap(10.dp)
        ScgoField(draft, { draft = it }, "Новая заметка", singleLine = false)
        if (draft.isNotBlank()) {
            Gap(8.dp)
            GradientButton("Сохранить", Modifier.fillMaxWidth()) { save(listOf(draft.trim()) + notes); draft = "" }
        }
        notes.forEachIndexed { i, note ->
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(note, color = ScgoColors.TextSecondary, fontSize = 14.sp) }
                Text(
                    "x", color = ScgoColors.TextDim, fontSize = 18.sp,
                    modifier = Modifier.clickable { save(notes.filterIndexed { j, _ -> j != i }) }.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
