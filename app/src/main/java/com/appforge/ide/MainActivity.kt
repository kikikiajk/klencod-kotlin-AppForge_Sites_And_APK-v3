package com.appforge.ide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val classicDark = darkColorScheme(
            primary = Color(0xFF7C4DFF),
            secondary = Color(0xFF00BFA5),
            background = Color(0xFF121212),
            surface = Color(0xFF1E1E1E)
        )
        setContent {
            val state = remember { AppState(applicationContext) }
            MaterialTheme(colorScheme = classicDark) {
                AppForgeMainScreen(state = state)
            }
        }
    }
}