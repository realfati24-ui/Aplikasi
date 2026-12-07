package com.jayden.motionstudio.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.motionstudio.effects.EffectCatalog
import com.jayden.motionstudio.effects.MediaCatalog
import com.jayden.motionstudio.effects.MediaItem
import com.jayden.motionstudio.scene.LayerContent
import com.jayden.motionstudio.scene.LayerType
import com.jayden.motionstudio.scene.Project
import com.jayden.motionstudio.scene.ProjectStore
import com.jayden.motionstudio.scene.ShapeKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

const val APP_VERSION = "0.3.0"

private enum class Screen { SPLASH, HOME, NEW_PROJECT, EDITOR }

/** Akar navigasi: Splash -> Beranda (Beranda/Proyek/Efek/Pengaturan) -> Proyek Baru -> Editor. */
@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    var screen by remember { mutableStateOf(Screen.SPLASH) }
    var homeTab by remember { mutableIntStateOf(0) }
    var studio by remember { mutableStateOf<StudioState?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    androidx.activity.compose.BackHandler(enabled = screen == Screen.NEW_PROJECT) { screen = Screen.HOME }
    androidx.activity.compose.BackHandler(enabled = screen == Screen.HOME && homeTab != 0) { homeTab = 0 }

    when (screen) {
        Screen.SPLASH -> SplashScreen { screen = Screen.HOME }
        Screen.HOME -> HomeShell(refresh, homeTab, { homeTab = it },
            onNew = { screen = Screen.NEW_PROJECT },
            onOpen = { name ->
                val s = StudioState()
                val p = ProjectStore.load(ctx, name, { _, _ -> null }, s::nextUid)   // uid efek harus unik per StudioState
                if (p == null) android.widget.Toast.makeText(ctx, "Gagal membuka $name", android.widget.Toast.LENGTH_SHORT).show()
                else { s.setLoaded(p); studio = s; screen = Screen.EDITOR }
            })
        Screen.NEW_PROJECT -> NewProjectScreen(onBack = { screen = Screen.HOME }, onCreate = { p ->
            ProjectStore.save(ctx, p); studio = StudioState(p); screen = Screen.EDITOR
        })
        Screen.EDITOR -> studio?.let { s -> StudioScreen(s) { refresh++; screen = Screen.HOME } } ?: run { screen = Screen.HOME }
    }
}

// =================================================================== SPLASH
@Composable
fun SplashScreen(onDone: () -> Unit) {
    var progress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val steps = 30
        for (i in 1..steps) { progress = i / steps.toFloat(); delay(55) }
        onDone()
    }
    Box(Modifier.fillMaxSize().crimsonBackdrop(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            JaydenLogo(big = true)
            Text("Edit Faster, Create More", color = JColors.Silver, fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp))
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Jayden Motion Studio", color = JColors.White, fontSize = 14.sp)
            Text("Version $APP_VERSION", color = JColors.Silver, fontSize = 11.sp)
            Box(Modifier.padding(top = 12.dp).fillMaxWidth(0.7f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxWidth(progress).height(4.dp).background(Brush.horizontalGradient(listOf(JColors.Blue, JColors.Cyan))))
            }
        }
    }
}

// =================================================================== BERANDA SHELL
@Composable
fun HomeShell(refresh: Int, tab: Int, onTab: (Int) -> Unit, onNew: () -> Unit, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().crimsonBackdrop()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> HomeTab(refresh, onNew, onOpen, onTab)
                1 -> ProjectsTab(refresh, onNew, onOpen)
                2 -> EffectsBrowseTab()
                3 -> SettingsTab()
            }
        }
        BottomNav(listOf("Beranda" to JIcon.HOME, "Proyek" to JIcon.FOLDER, "Efek" to JIcon.SPARKLE, "Pengaturan" to JIcon.GEAR), tab, onTab)
    }
}

private data class ProjInfo(val name: String, val durationMs: Long, val layers: Int)

@Composable
private fun loadInfos(refresh: Int): List<ProjInfo> {
    val ctx = LocalContext.current
    val v by produceState(emptyList<ProjInfo>(), refresh) {
        value = withContext(Dispatchers.IO) {
            ProjectStore.list(ctx).map { n ->
                val p = ProjectStore.load(ctx, n, { _, _ -> null }, { 0L }); ProjInfo(n, p?.durationMs ?: 0, p?.layers?.size ?: 0)
            }
        }
    }
    return v
}

@Composable
private fun ProjectCard(info: ProjInfo, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.8f).neonCard(12.dp, Color(0xFF3A0B17)), contentAlignment = Alignment.Center) {
            Text(info.name.take(1).uppercase(), color = JColors.Cyan, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            JIconView(JIcon.CROWN, 16.dp, JColors.Cyan.copy(alpha = .7f))
        }
        Text(info.name, color = JColors.White, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
        Text(fmt(info.durationMs), color = JColors.Silver, fontSize = 10.sp)
    }
}

@Composable
fun HomeTab(refresh: Int, onNew: () -> Unit, onOpen: (String) -> Unit, onTab: (Int) -> Unit) {
    val infos = loadInfos(refresh)
    var soon by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { JaydenLogo() }
            JIconView(JIcon.CROWN, 24.dp, JColors.Cyan); Box(Modifier.size(14.dp))
            JIconView(JIcon.GEAR, 24.dp, JColors.White)
        }
        // banner (pengganti artwork)
        Box(Modifier.fillMaxWidth().height(150.dp).neonCard(16.dp, Color(0xFF4A0A1C)).background(Brush.horizontalGradient(listOf(Color(0xFF5A0B21), Color(0xFF1A060D)))), contentAlignment = Alignment.CenterStart) {
            Column(Modifier.padding(20.dp)) {
                Text("Edit Like", color = JColors.White, fontSize = 30.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Cursive, fontWeight = FontWeight.Bold)
                Text("a Pro!", color = JColors.Cyan, fontSize = 30.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Cursive, fontWeight = FontWeight.Bold)
                Text("Layer, keyframe, efek, dan kurva dalam satu editor.", color = JColors.Silver, fontSize = 11.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Proyek Saya", color = JColors.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("Lihat Semua", color = JColors.Silver, fontSize = 12.sp, modifier = Modifier.clickable { onTab(1) })
        }
        if (infos.isEmpty()) Text("Belum ada proyek. Buat yang pertama.", color = JColors.Silver, fontSize = 12.sp)
        else LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(infos.take(8), key = { it.name }) { i -> ProjectCard(i, Modifier.size(width = 104.dp, height = 170.dp)) { onOpen(i.name) } }
        }
        PrimaryButton("Proyek Baru", icon = JIcon.PLUS, onClick = onNew)
        Row(Modifier.fillMaxWidth().neonCard(14.dp).padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("Template" to JIcon.TEMPLATE, "Preset" to JIcon.PRESET, "Tutorial" to JIcon.TUTORIAL, "Ekspor" to JIcon.EXPORT).forEach { (l, ic) ->
                Column(Modifier.clickable { when (l) { "Preset" -> onTab(2); "Ekspor" -> soon = "Ekspor dilakukan dari dalam editor (ikon ekspor di bar atas)."; else -> soon = "$l belum tersedia di versi ini." } }, horizontalAlignment = Alignment.CenterHorizontally) {
                    JIconView(ic, 26.dp, JColors.White); Text(l, color = JColors.Silver, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        soon?.let { Text(it, color = JColors.Cyan, fontSize = 12.sp) }
    }
}

@Composable
fun ProjectsTab(refresh: Int, onNew: () -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var bump by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf<String?>(null) }
    val infos = loadInfos(refresh * 1000 + bump)
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Proyek", null) { SmallIconButton(JIcon.PLUS, JColors.Cyan, onClick = onNew) }
        if (infos.isEmpty()) Text("Belum ada proyek.", color = JColors.Silver, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
        LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(infos, key = { it.name }) { i ->
                Box { ProjectCard(i) { onOpen(i.name) }
                    Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xAA000000)).clickable { confirm = i.name }, contentAlignment = Alignment.Center) { JIconView(JIcon.TRASH, 16.dp, JColors.Danger) }
                }
            }
        }
    }
    confirm?.let { n ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text("Hapus proyek?") }, text = { Text("\"$n\" akan dihapus permanen.") },
            confirmButton = { TextButton(onClick = { ProjectStore.delete(ctx, n); confirm = null; bump++ }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Batal") } })
    }
}

@Composable
fun EffectsBrowseTab() {
    val ctx = LocalContext.current
    var cat by remember { mutableIntStateOf(0) }
    var q by remember { mutableStateOf("") }
    val cats = listOf("Efek Dasar", "Preset", "LUT", "Overlay")
    val entries by produceState(emptyList<Triple<String, String, Int>>(), cat, q) {
        value = withContext(Dispatchers.Default) {
            val s = q.trim()
            when (cat) {
                0 -> EffectCatalog.effects.filter { it.name.contains(s, true) }.map { Triple("e${it.id}", it.name, EffectCatalog.drawableRes(ctx, "fx", it.id)) }
                1 -> com.jayden.motionstudio.effects.PresetCatalog.all(ctx).filter { it.name.contains(s, true) }.take(300).map { Triple("p${it.id}", it.name, com.jayden.motionstudio.effects.PresetCatalog.thumbRes(ctx, it)) }
                2 -> MediaCatalog.luts(ctx).filter { it.name.contains(s, true) }.map { Triple("l${it.id}", it.name, EffectCatalog.drawableRes(ctx, "lutp", it.id)) }
                else -> MediaCatalog.overlays(ctx).filter { it.name.contains(s, true) }.map { Triple("o${it.id}", it.name, MediaCatalog.overlayRes(ctx, it.id)) }
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Efek", null)
        OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Cari efek...") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp))
        LazyRow(Modifier.padding(vertical = 8.dp), contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cats.size) { i -> Text(cats[i], color = if (cat == i) JColors.White else JColors.Silver, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (cat == i) JColors.Blue else JColors.Card).clickable { cat = i }.padding(horizontal = 14.dp, vertical = 7.dp)) }
        }
        LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(entries, key = { it.first }) { (_, name, res) ->
                Column(Modifier.neonCard(12.dp).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (res != 0) Image(painterResource(res), name, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp))) else Box(Modifier.fillMaxWidth().aspectRatio(1f))
                    Text(name, color = JColors.White, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
        Text("Buka proyek lalu pilih Efek untuk memasang pada layer.", color = JColors.Silver, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
    }
}

// =================================================================== PENGATURAN
private fun prefs(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

@Composable
fun SettingsTab() {
    val ctx = LocalContext.current
    var notif by remember { mutableStateOf(prefs(ctx).getBoolean("notif", true)) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var bump by remember { mutableIntStateOf(0) }
    val dir = File(ctx.filesDir, "projects")
    val files = remember(bump) { dir.listFiles()?.toList() ?: emptyList() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTopBar("Pengaturan", null)
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(26.dp)).background(JColors.Card), contentAlignment = Alignment.Center) { JIconView(JIcon.CROWN, 26.dp, JColors.Cyan) }
            Column(Modifier.padding(start = 12.dp)) { Text("Jayden Studio", color = JColors.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold); Text("Versi $APP_VERSION", color = JColors.Silver, fontSize = 12.sp) }
        }
        Column(Modifier.padding(horizontal = 14.dp).fillMaxWidth().neonCard(14.dp)) {
            SettingRow("Tema", "Merah Gelap") { dialog = "Hanya tema Merah Gelap yang tersedia saat ini." }
            SettingRow("Bahasa", "Indonesia") { dialog = "Hanya bahasa Indonesia yang tersedia saat ini." }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Notifikasi", color = JColors.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(notif, { notif = it; prefs(ctx).edit().putBoolean("notif", it).apply() })
            }
            SettingRow("Data & Penyimpanan", "${files.size} proyek, ${files.sumOf { it.length() } / 1024} KB") { dialog = "clear" }
            SettingRow("Tentang Aplikasi", "") { dialog = "Jayden Motion Studio $APP_VERSION\\nEditor motion Android: layer, keyframe, efek GLSL, kurva easing." }
        }
    }
    dialog?.let { d ->
        if (d == "clear") AlertDialog(onDismissRequest = { dialog = null }, title = { Text("Hapus semua proyek?") }, text = { Text("Semua proyek tersimpan akan dihapus permanen.") },
            confirmButton = { TextButton(onClick = { files.forEach { it.delete() }; dialog = null; bump++ }) { Text("Hapus semua") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Batal") } })
        else AlertDialog(onDismissRequest = { dialog = null }, confirmButton = { TextButton(onClick = { dialog = null }) { Text("OK") } }, text = { Text(d.replace("\\n", "\n")) })
    }
}

@Composable
private fun SettingRow(label: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = JColors.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = JColors.Silver, fontSize = 12.sp); JIconView(JIcon.CHEVRON, 18.dp, JColors.Silver)
    }
}

// =================================================================== PROYEK BARU
private data class Preset(val label: String, val sub: String, val w: Int, val h: Int)
private val PRESETS = listOf(Preset("9:16", "(Vertikal)", 1080, 1920), Preset("16:9", "(Horizontal)", 1920, 1080), Preset("1:1", "Persegi", 1080, 1080),
    Preset("4:5", "Instagram", 1080, 1350), Preset("3:4", "Portrait", 1080, 1440), Preset("21:9", "Cinematic", 2520, 1080))

@Composable
fun NewProjectScreen(onBack: () -> Unit, onCreate: (Project) -> Unit) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var w by remember { mutableIntStateOf(1080) }; var h by remember { mutableIntStateOf(1920) }
    var fps by remember { mutableIntStateOf(30) }; var durSec by remember { mutableFloatStateOf(10f) }
    var bg by remember { mutableIntStateOf(0xFF080B12.toInt()) }
    var adv by remember { mutableStateOf(false) }
    var wText by remember { mutableStateOf("1080") }; var hText by remember { mutableStateOf("1920") }
    Column(Modifier.fillMaxSize().crimsonBackdrop()) {
        ScreenTopBar("Proyek Baru", onBack) { JIconView(JIcon.CROWN, 26.dp, JColors.Cyan); Box(Modifier.size(12.dp)) }
        Row(Modifier.fillMaxWidth()) {
            listOf("Preset", "Rasio", "Pengaturan").forEachIndexed { i, t ->
                Column(Modifier.weight(1f).clickable { tab = i }.padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t, color = if (tab == i) JColors.White else JColors.Silver, fontSize = 14.sp, fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal)
                    Box(Modifier.padding(top = 8.dp).fillMaxWidth(0.6f).height(2.dp).background(if (tab == i) JColors.Cyan else Color.Transparent))
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                0 -> {
                    LazyVerticalGrid(GridCells.Fixed(3), Modifier.height(260.dp), userScrollEnabled = false, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(PRESETS, key = { it.label }) { p ->
                            val on = p.w == w && p.h == h
                            Column(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Color(0x33D3163F) else Color(0x14FFFFFF)).border(1.dp, if (on) JColors.Cyan else Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                                .clickable { w = p.w; h = p.h; wText = "$w"; hText = "$h" }.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                val ar = p.w.toFloat() / p.h
                                Box(Modifier.height(44.dp).aspectRatio(ar.coerceIn(0.5f, 2.3f)).border(2.dp, if (on) JColors.Cyan else JColors.Silver, RoundedCornerShape(6.dp)))
                                Text(p.label, color = JColors.White, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)); Text(p.sub, color = JColors.Silver, fontSize = 11.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().clickable { adv = !adv }.padding(8.dp), horizontalArrangement = Arrangement.Center) { Text("Pengaturan Lanjutan", color = JColors.White, fontSize = 13.sp) }
                    if (adv) SettingsBlock(fps, { fps = it }, durSec, { durSec = it }, bg, { bg = it })
                }
                1 -> {
                    Text("Ukuran kanvas kustom (piksel, 64 sampai 4096)", color = JColors.Silver, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(wText, { wText = it.filter(Char::isDigit).take(4); wText.toIntOrNull()?.let { v -> if (v in 64..4096) w = v } }, label = { Text("Lebar") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(hText, { hText = it.filter(Char::isDigit).take(4); hText.toIntOrNull()?.let { v -> if (v in 64..4096) h = v } }, label = { Text("Tinggi") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Text("Kanvas: $w x $h", color = JColors.Cyan, fontSize = 12.sp)
                }
                else -> SettingsBlock(fps, { fps = it }, durSec, { durSec = it }, bg, { bg = it })
            }
        }
        Box(Modifier.padding(14.dp)) {
            PrimaryButton("Buat Proyek") {
                val n = ProjectStore.list(ctx).size + 1
                var name = "Project $n"; val existing = ProjectStore.list(ctx).toSet(); var k = n
                while (name in existing) { k++; name = "Project $k" }
                onCreate(Project(name, w, h, fps, (durSec * 1000).toLong(), bg))
            }
        }
    }
}

@Composable
private fun SettingsBlock(fps: Int, onFps: (Int) -> Unit, dur: Float, onDur: (Float) -> Unit, bg: Int, onBg: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Frame rate", color = JColors.Silver, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(24, 25, 30, 50, 60).forEach { f ->
            Text("$f", color = JColors.White, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (fps == f) JColors.Blue else JColors.Card).clickable { onFps(f) }.padding(horizontal = 14.dp, vertical = 7.dp)) } }
        Text("Durasi ${dur.toInt()} detik", color = JColors.Silver, fontSize = 12.sp)
        Slider(dur, onDur, valueRange = 1f..120f)
        Text("Warna latar", color = JColors.Silver, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(0xFF080B12, 0xFF000000, 0xFFFFFFFF, 0xFF7A0A22, 0xFF168CFF, 0xFF22C7A9).map { it.toInt() }.forEach { c ->
                Box(Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).background(Color(c)).border(if (c == bg) 2.dp else 1.dp, if (c == bg) JColors.Cyan else Color(0x44FFFFFF), RoundedCornerShape(16.dp)).clickable { onBg(c) })
            }
        }
    }
}

// =================================================================== PANEL DI EDITOR
@Composable
fun InfoPanel(title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = JColors.Cyan, fontSize = 14.sp, fontWeight = FontWeight.SemiBold); Text(body, color = JColors.Silver, fontSize = 12.sp)
    }
}

/** Overlay: Gambar / Video / Stiker / Bentuk (sesuai mockup). */
@Composable
fun OverlayPanel(state: StudioState, onPickImage: () -> Unit, stickers: List<MediaItem>) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Gambar", "Video", "Stiker", "Bentuk").forEachIndexed { i, t ->
                Text(t, color = JColors.White, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (tab == i) JColors.Blue else JColors.Card).clickable { tab = i }.padding(horizontal = 14.dp, vertical = 7.dp))
            }
        }
        when (tab) {
            0 -> Row(Modifier.padding(top = 12.dp)) {
                Column(Modifier.size(84.dp).neonCard(12.dp).clickable(onClick = onPickImage), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    JIconView(JIcon.OVERLAY, 30.dp, JColors.Cyan); Text("Galeri", color = JColors.White, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            1 -> InfoPanel("Video belum tersedia", "Impor klip video belum ada di versi ini. Ini prioritas berikutnya.")
            2 -> LazyVerticalGrid(GridCells.Adaptive(60.dp), contentPadding = PaddingValues(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stickers, key = { it.id }) { s ->
                    val res = MediaCatalog.stickerRes(ctx, s.id)
                    if (res != 0) Image(painterResource(res), s.name, Modifier.size(60.dp).neonCard(10.dp).clickable { state.addLayer(s.name, LayerType.STICKER, LayerContent(stickerRes = "st_${s.id}")) }.padding(4.dp))
                }
            }
            else -> LazyRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ShapeKind.values().toList()) { k ->
                    Column(Modifier.size(84.dp).neonCard(12.dp).clickable { state.addLayer("Bentuk", LayerType.SHAPE, LayerContent(color = 0xFFD3163F.toInt(), shape = k, shapeW = 500f, shapeH = 500f)) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(k.name.lowercase().replace('_', ' '), color = JColors.White, fontSize = 11.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Layar Ekspor. Hanya Ekspor Frame (PNG) yang benar-benar bekerja; MP4 ditandai belum tersedia, bukan tombol palsu. */
@Composable
fun ExportOverlay(state: StudioState, onClose: () -> Unit, onExportFrame: () -> Unit) {
    val p = state.project
    Column(Modifier.fillMaxSize().crimsonBackdrop().pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent().changes.forEach { it.consume() } } } }) {
        ScreenTopBar("Ekspor", onClose)
        Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxWidth().neonCard(14.dp)) {
                listOf("Proyek" to p.name, "Resolusi" to "${p.width} x ${p.height}", "FPS" to "${p.fps}", "Durasi" to fmt(p.durationMs), "Layer" to "${p.layers.size}", "Posisi playhead" to fmt(state.timeMs)).forEach { (a, b) ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) { Text(a, color = JColors.White, fontSize = 14.sp, modifier = Modifier.weight(1f)); Text(b, color = JColors.Silver, fontSize = 13.sp) }
                }
            }
            Text("Ekspor Frame menyimpan gambar PNG dari posisi playhead dengan resolusi kanvas penuh ke Pictures/JaydenMotionStudio.", color = JColors.Silver, fontSize = 12.sp)
            Text("Ekspor Video (MP4) belum tersedia di versi ini.", color = JColors.Cyan, fontSize = 12.sp)
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Ekspor Frame (PNG)", icon = JIcon.EXPORT) { onExportFrame() }
            PrimaryButton("Ekspor Video (MP4), segera", enabled = false) {}
        }
    }
}
