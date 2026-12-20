package com.scgo.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.scgo.app.ui.ScgoRoot
import com.scgo.app.ui.theme.ScgoTheme

// FragmentActivity (наследник ComponentActivity) нужен для BiometricPrompt
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        com.scgo.app.ui.theme.ScgoFonts.init(applicationContext)
        setContent { ScgoTheme { ScgoRoot() } }
    }
}
