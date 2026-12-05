package com.jayden.edit

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.jayden.edit.data.CrashLog
import com.jayden.edit.data.Prefs
import com.jayden.edit.ui.AppNav
import com.jayden.edit.ui.JaydenTheme
import com.jayden.edit.ui.MainVM

class MainActivity : ComponentActivity() {
    private val vm: MainVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        Prefs.init(this)
        enableEdgeToEdge()
        setContent { JaydenTheme { AppNav(vm) } }
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        val d = i?.data ?: return
        if (d.scheme == "jaydenedit" && d.host == "auth") vm.onTikTokCallback(d)
    }
}
