package com.jayden.edit.ui

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jayden.edit.data.Prefs

private fun afterOnboarding() = if (Prefs.accProvider.isEmpty() && !Prefs.loginSkipped) "login" else "main"

@Composable
fun AppNav(vm: MainVM) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { vm.toast.collect { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } }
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
