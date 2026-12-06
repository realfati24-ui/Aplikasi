package com.jayden.motionstudio.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

@Composable
fun LoginScreen(onLoggedIn: (UserSession) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun handle(r: AuthResult) {
        busy = false
        when (r) {
            is AuthResult.Success -> onLoggedIn(UserSession(r.provider, r.id, r.name, r.email))
            is AuthResult.Failure -> message = r.message
            AuthResult.Cancelled -> message = "Login dibatalkan."
        }
    }

    // Callback TikTok (App Link) masuk lewat MainActivity -> AuthBus.
    val cb by AuthBus.callback.collectAsState()
    LaunchedEffect(cb) {
        val uri = cb
        if (uri != null) {
            AuthBus.callback.value = null
            busy = true
            handle(Auth.finishTikTok(ctx, uri))
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF080B12)).padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Jayden Motion Studio", color = Color(0xFFF5F8FF), fontSize = 24.sp)
        Text("Masuk untuk mulai mengedit", color = Color(0xFFB8C7D9), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))

        Button(
            enabled = !busy, modifier = Modifier.fillMaxWidth(),
            onClick = {
                val act = ctx.findActivity()
                if (act == null) message = "Activity tidak ditemukan."
                else scope.launch { busy = true; handle(Auth.google(act)) }
            }
        ) { Text("Masuk dengan Google") }

        Spacer(Modifier.height(10.dp))
        Button(
            enabled = !busy, modifier = Modifier.fillMaxWidth(),
            onClick = {
                val act = ctx.findActivity()
                if (act == null) message = "Activity tidak ditemukan."
                else {
                    val r = Auth.startTikTok(act)
                    if (r != null) handle(r) else message = "Menunggu login TikTok di browser..."
                }
            }
        ) { Text("Masuk dengan TikTok") }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { handle(Auth.guest()) }) {
            Text("Lanjut sebagai Tamu")
        }

        if (busy) CircularProgressIndicator(Modifier.padding(top = 20.dp))
        message?.let {
            Text(it, color = Color(0xFFFFB4B4), fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp))
            TextButton(onClick = { message = null }) { Text("Tutup") }
        }
    }
}
