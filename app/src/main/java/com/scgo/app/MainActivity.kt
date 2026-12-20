package com.scgo.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.scgo.app.ui.ScgoRoot
import com.scgo.app.ui.theme.ScgoTheme

/** Переход из виджета в нужный раздел (например, в чат AI с камерой). */
object DeepLink {
    var tab by mutableStateOf<String?>(null)
    var aiAction by mutableStateOf<String?>(null)
}

// FragmentActivity (наследник ComponentActivity) нужен для BiometricPrompt
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        com.scgo.app.ui.theme.ScgoFonts.init(applicationContext)
        if (savedInstanceState == null) handle(intent)
        addOnNewIntentListener { handle(it) }
        setContent { ScgoTheme { ScgoRoot() } }
    }

    private fun handle(i: Intent?) {
        val tab = i?.getStringExtra("tab") ?: return
        DeepLink.tab = tab
        DeepLink.aiAction = i.getStringExtra("ai_action")
    }
}
