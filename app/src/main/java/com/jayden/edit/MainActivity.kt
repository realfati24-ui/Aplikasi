package com.jayden.edit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jayden.edit.data.Prefs
import com.jayden.edit.ui.AppNav
import com.jayden.edit.ui.JaydenTheme
import com.jayden.edit.ui.MainVM

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        enableEdgeToEdge()
        setContent { JaydenTheme { val vm: MainVM = viewModel(); AppNav(vm) } }
    }
}
