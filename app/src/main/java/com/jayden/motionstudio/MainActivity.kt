package com.jayden.motionstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jayden.motionstudio.ui.EditorScreen
import com.jayden.motionstudio.ui.HomeScreen
import com.jayden.motionstudio.ui.ImageSource
import com.jayden.motionstudio.ui.JaydenTheme

/** Satu-satunya Activity: Beranda -> Editor. Tidak ada login atau akun. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JaydenTheme { AppRoot() } }
    }
}

@Composable
private fun AppRoot() {
    var source by remember { mutableStateOf<ImageSource?>(null) }
    val s = source
    if (s == null) {
        HomeScreen(onPick = { source = it })
    } else {
        BackHandler { source = null }
        EditorScreen(initial = s, onBack = { source = null })
    }
}
