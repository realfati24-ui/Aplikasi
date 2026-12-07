package com.jayden.motionstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.jayden.motionstudio.ui.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFD3163F), onPrimary = Color.White, background = Color(0xFF080306), surface = Color(0xFF12070C), onSurface = Color(0xFFFFF4F6))) {
                AppRoot()
            }
        }
    }
}
