package com.jayden.edit.ui

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.edit.data.CrashLog
import com.jayden.edit.data.Prefs
import com.jayden.edit.data.tr

private fun afterOnboarding() = if (Prefs.accProvider.isEmpty() && !Prefs.loginSkipped) "login" else "main"

@Composable
fun AppNav(vm: MainVM) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { vm.toast.collect { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } }
    LaunchedEffect(Unit) { CrashLog.events.collect { Toast.makeText(ctx, "⚠ $it", Toast.LENGTH_SHORT).show() } }
    var report by remember { mutableStateOf(CrashLog.readFatal()) }
    report?.let { r ->
        AlertDialog(
            onDismissRequest = { CrashLog.clear(); report = null },
            title = { Text(tr("Aplikasi sempat berhenti", "The app stopped unexpectedly")) },
            text = {
                Column {
                    Text(tr("Laporan error tersimpan. Salin lalu kirim ke pengembang agar bisa diperbaiki.", "An error report was saved. Copy it and send it to the developer."), fontSize = 12.sp)
                    Text(r.take(1200), fontSize = 9.sp, modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()))
                }
            },
            confirmButton = { TextButton({
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("crash", r))
                Toast.makeText(ctx, tr("Disalin", "Copied"), Toast.LENGTH_SHORT).show()
            }) { Text(tr("Salin", "Copy")) } },
            dismissButton = { TextButton({ CrashLog.clear(); report = null }) { Text(tr("Tutup", "Close")) } }
        )
    }
    NavHost(nav, startDestination = "splash") {
        composable("splash") { SplashScreen { nav.navigate(if (Prefs.onboarded) afterOnboarding() else "onboarding") { popUpTo("splash") { inclusive = true } } } }
        composable("onboarding") { OnboardingScreen { Prefs.onboarded = true; Prefs.save(); nav.navigate(afterOnboarding()) { popUpTo("onboarding") { inclusive = true } } } }
        composable("login") {
            LoginScreen(vm) { if (!nav.popBackStack("main", false)) nav.navigate("main") { popUpTo("login") { inclusive = true } } }
        }
        composable("main") {
            MainTabs(vm,
                openEditor = { id -> vm.open(id) { nav.navigate("editor") } },
                go = { nav.navigate(it) })
        }
        composable("editor") { EditorScreen(vm, onBack = { nav.popBackStack() }, onExport = { nav.navigate("export") }) }
        composable("export") { ExportScreen(vm, { nav.popBackStack() }, { nav.navigate("premium") }) }
        composable("effects") { EffectsCatalogScreen { nav.popBackStack() } }
        composable("assets") { AssetScreen { nav.popBackStack() } }
        composable("settings") { SettingsScreen({ nav.popBackStack() }, { nav.navigate("premium") }) }
        composable("premium") { PremiumScreen { nav.popBackStack() } }
    }
}
