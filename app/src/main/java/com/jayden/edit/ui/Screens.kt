@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
package com.jayden.edit.ui

import android.Manifest
import android.graphics.BitmapFactory
import java.net.URL
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.ExperimentalFoundationApi
import com.jayden.edit.data.*
import com.jayden.edit.engine.TimelineOps
import com.jayden.edit.media.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

// ---------------- Splash & Onboarding ----------------
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val s = remember { Animatable(.6f) }
    LaunchedEffect(Unit) { s.animateTo(1f, tween(900, easing = FastOutSlowInEasing)); delay(1100); onDone() }
    Column(Modifier.screenBg(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.scale(s.value).size(130.dp).clip(RoundedCornerShape(36.dp))
            .background(Brush.radialGradient(listOf(Color(0xFF6BB0FF), JColors.Blue, Color(0xFF0A2468))))
            .border(1.5.dp, Color.White.copy(alpha = .4f), RoundedCornerShape(36.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(84.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("Jayden Edit", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text("Edit • Create • Inspire", color = JColors.Muted)
        Spacer(Modifier.height(32.dp))
        LinearProgressIndicator(Modifier.width(160.dp).clip(CircleShape), color = JColors.Cyan, trackColor = JColors.Panel)
    }
}

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pages = listOf(
        Triple(Icons.Filled.Movie, tr("Editing Video Profesional", "Professional Video Editing"), tr("Timeline multi-layer, trim presisi, split, kecepatan.", "Multi-layer timeline, precise trim, split, speed.")),
        Triple(Icons.Filled.Timeline, tr("Motion Graphics & Keyframe", "Motion Graphics & Keyframes"), tr("Animasikan posisi, skala, rotasi, opacity, dan efek.", "Animate position, scale, rotation, opacity and effects.")),
        Triple(Icons.Filled.AutoAwesome, tr("Efek & Transisi", "Effects & Transitions"), tr("Efek GLSL real-time dan transisi sinematik.", "Real-time GLSL effects and cinematic transitions.")),
        Triple(Icons.Filled.Dashboard, tr("Template Editing", "Editing Templates"), tr("Pakai template, tetap bisa diedit penuh.", "Use a template, still fully editable.")),
        Triple(Icons.Filled.Download, tr("Export Kualitas Tinggi", "High Quality Export"), tr("Hingga 4K bila perangkat mendukung.", "Up to 4K when the device supports it."))
    )
    val st = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    Column(Modifier.screenBg().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(st, Modifier.weight(1f)) { i ->
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                GlowIcon(pages[i].first, "", {}, size = 110)
                Spacer(Modifier.height(24.dp))
                Text(pages[i].second, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(pages[i].third, color = JColors.Muted, textAlign = TextAlign.Center)
            }
        }
        Row { repeat(pages.size) { Box(Modifier.padding(3.dp).size(if (it == st.currentPage) 18.dp else 8.dp, 8.dp).clip(CircleShape).background(if (it == st.currentPage) JColors.Cyan else JColors.Panel)) } }
        Spacer(Modifier.height(16.dp))
        GradientButton(if (st.currentPage == pages.lastIndex) tr("Mulai Sekarang", "Get Started") else tr("Lanjut", "Next"), {
            if (st.currentPage == pages.lastIndex) onDone() else scope.launch(SafeHandler) { st.animateScrollToPage(st.currentPage + 1) }
        }, Modifier.fillMaxWidth())
    }
}

// ---------------- Main tabs ----------------
@Composable
fun MainTabs(vm: MainVM, openEditor: (String) -> Unit, go: (String) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var pendingTemplate by remember { mutableStateOf<Template?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val ctx = vm.getApplication<android.app.Application>()
        uris.forEach { runCatching { ctx.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        if (uris.isNotEmpty()) vm.create(uris, pendingTemplate) { openEditor(it) }
        pendingTemplate = null
    }
    fun createNew(t: Template? = null) {
        if (t != null && t.premium && !Prefs.premium) {
            vm.say(tr("Template Premium — aktifkan Premium (demo) dulu", "Premium template — enable Premium (demo) first")); go("premium"); return
        }
        pendingTemplate = t; picker.launch(arrayOf("video/*", "image/*", "audio/*"))
    }
    BackHandler(enabled = tab != 0) { tab = 0 }

    Scaffold(containerColor = JColors.bg, bottomBar = {
        NavigationBar(containerColor = JColors.Navy2) {
            listOf(Icons.Filled.Home to tr("Beranda", "Home"), Icons.Filled.Dashboard to "Template", null to "", Icons.Filled.Inbox to "Inbox", Icons.Filled.Person to tr("Profil", "Profile"))
                .forEachIndexed { i, (ic, label) ->
                    if (ic == null) NavigationBarItem(false, { createNew() }, icon = {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF6BB0FF), JColors.Blue))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(30.dp)) } })
                    else NavigationBarItem(tab == i, { tab = i }, icon = { Icon(ic, null) }, label = { Text(label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = JColors.Cyan, selectedTextColor = JColors.Cyan, indicatorColor = JColors.Panel))
                }
        }
    }) { pad ->
        Box(Modifier.screenBg().padding(pad)) {
            when (tab) {
                0 -> HomeTab(vm, ::createNew, openEditor, go) { tab = 1 }
                1 -> TemplatesTab(::createNew)
                3 -> InboxTab()
                4 -> ProfileTab(vm, go)
            }
        }
    }
}

@Composable
fun Thumb(uri: String?, isImage: Boolean, modifier: Modifier) {
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(null, uri) { value = uri?.let { ThumbCache.load(ctx, it, isImage) } }
    Box(modifier.background(JColors.Panel), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            ?: Icon(Icons.Filled.Movie, null, tint = JColors.Muted)
    }
}

@Composable
fun HomeTab(vm: MainVM, createNew: (Template?) -> Unit, openEditor: (String) -> Unit, go: (String) -> Unit, toTemplates: () -> Unit) {
    val projects by vm.projects.collectAsState()
    var q by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var renameFor by remember { mutableStateOf<ProjectEntity?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) scope.launch(SafeHandler) {
            val json = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(u)?.bufferedReader()?.readText() }.getOrNull() }
            val ok = json?.let { vm.repo.importJson(it) } ?: false
            vm.say(if (ok) tr("Project diimpor", "Project imported") else tr("File tidak valid", "Invalid file"))
        }
    }
    var backupFor by remember { mutableStateOf<ProjectEntity?>(null) }
    var deleteFor by remember { mutableStateOf<ProjectEntity?>(null) }
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { u ->
        val e = backupFor; backupFor = null
        if (u != null && e != null) scope.launch(Dispatchers.IO + SafeHandler) {
            val ok = runCatching { ctx.contentResolver.openOutputStream(u)?.use { it.write(e.json.toByteArray()) } != null }.getOrDefault(false)
            vm.say(if (ok) tr("Backup tersimpan", "Backup saved") else tr("Gagal menyimpan backup", "Backup failed"))
        }
    }
    val shown = projects.filter { it.name.contains(q, true) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.WorkspacePremium, null, tint = JColors.Gold); Spacer(Modifier.width(6.dp))
                Text("Jayden Edit", color = JColors.Electric, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton({ go("premium") }) { Icon(Icons.Filled.Diamond, null, tint = JColors.Gold) }
                IconButton({ go("settings") }) { Icon(Icons.Filled.Settings, null, tint = JColors.Text) }
            }
        }
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(24.dp),
                leadingIcon = { Icon(Icons.Filled.Search, null) }, placeholder = { Text(tr("Cari project", "Search projects")) })
        }
        item {
            Box(Modifier.fillMaxWidth().height(120.dp).glass(22)) {
                Column(Modifier.padding(18.dp)) {
                    Text(tr("Edit Video Tanpa Batas", "Limitless Video Editing"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(tr("Keyframe, efek GLSL, transisi & export HD", "Keyframes, GLSL effects, transitions & HD export"), color = JColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    GradientButton(tr("Buat Project Baru", "New Project"), { createNew(null) })
                }
            }
        }
        item {
            val quick: List<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>> = listOf(
                Triple(Icons.Filled.Add, tr("Proyek Baru", "New"), { createNew(null) }),
                Triple(Icons.Filled.Dashboard, "Template", toTemplates),
                Triple(Icons.Filled.AutoAwesome, tr("Efek", "Effects"), { go("effects") }),
                Triple(Icons.Filled.Folder, "Asset", { go("assets") }),
                Triple(Icons.Filled.FileOpen, tr("Impor Proyek", "Import"), { importPicker.launch(arrayOf("*/*")) }),
                Triple(Icons.Filled.Settings, tr("Pengaturan", "Settings"), { go("settings") })
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(quick) { (ic, l, f) -> GlowIcon(ic, l, f, size = 54) } }
        }
        item { Text(tr("Proyek Terbaru", "Recent Projects"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        if (shown.isEmpty()) item { Text(tr("Belum ada project. Tekan + untuk memulai.", "No projects yet. Tap + to start."), color = JColors.Muted) }
        items(shown, key = { it.id }) { p ->
            Row(Modifier.fillMaxWidth().glass(16).clickable { openEditor(p.id) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(p.thumbUri, p.thumbIsImage, Modifier.size(84.dp, 54.dp).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("%d:%02d • %s".format(p.durationMs / 60000, p.durationMs / 1000 % 60,
                        java.text.SimpleDateFormat("dd MMM HH:mm").format(p.updatedAt)), color = JColors.Muted, fontSize = 12.sp)
                }
                Box {
                    IconButton({ menuFor = p.id }) { Icon(Icons.Filled.MoreVert, null, tint = JColors.Text) }
                    DropdownMenu(menuFor == p.id, { menuFor = null }) {
                        DropdownMenuItem({ Text(tr("Ganti nama", "Rename")) }, { renameFor = p; menuFor = null })
                        DropdownMenuItem({ Text(tr("Duplikat", "Duplicate")) }, { scope.launch(SafeHandler) { vm.repo.duplicate(p.id) }; menuFor = null })
                        DropdownMenuItem({ Text(tr("Backup (.jedit)", "Backup (.jedit)")) }, {
                            backupFor = p; menuFor = null
                            backupPicker.launch(p.name.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".jedit") })
                        DropdownMenuItem({ Text(tr("Hapus", "Delete")) }, { deleteFor = p; menuFor = null })
                    }
                }
            }
        }
    }
    deleteFor?.let { p ->
        AlertDialog(onDismissRequest = { deleteFor = null }, title = { Text(tr("Hapus project?", "Delete project?")) },
            text = { Text(p.name) },
            confirmButton = { TextButton({ scope.launch(SafeHandler) { vm.repo.delete(p.id) }; deleteFor = null }) { Text(tr("Hapus", "Delete")) } },
            dismissButton = { TextButton({ deleteFor = null }) { Text(tr("Batal", "Cancel")) } })
    }
    renameFor?.let { p ->
        var n by remember { mutableStateOf(p.name) }
        AlertDialog(onDismissRequest = { renameFor = null }, title = { Text(tr("Ganti nama", "Rename")) },
            text = { OutlinedTextField(n, { n = it }, singleLine = true) },
            confirmButton = { TextButton({ scope.launch(SafeHandler) { vm.repo.rename(p.id, n) }; renameFor = null }) { Text("OK") } })
    }
}

@Composable
fun TemplatesTab(createNew: (Template?) -> Unit) {
    var cat by remember { mutableStateOf("Semua") }
    val list = Templates.all.filter { cat == "Semua" || it.category == cat }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Template", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        LazyRow(Modifier.padding(vertical = 8.dp)) { items(Templates.categories) { c -> JChip(c, c == cat) { cat = c } } }
        LazyVerticalGrid(GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list) { t ->
                Column(Modifier.glass(16).padding(8.dp)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(.8f).clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(t.color, JColors.Navy))), contentAlignment = Alignment.Center) {
                        Text(t.title.ifEmpty { tr(t.id, t.en) }, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        if (t.premium) Icon(Icons.Filled.WorkspacePremium, null, tint = JColors.Gold, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                    }
                    Text(tr(t.id, t.en), color = Color.White, modifier = Modifier.padding(top = 6.dp))
                    GradientButton(tr("Gunakan Template", "Use Template"), { createNew(t) }, Modifier.fillMaxWidth().padding(top = 6.dp))
                }
            }
        }
    }
}

@Composable
fun InboxTab() {
    val msgs = Prefs.inbox + listOf(
        tr("Selamat datang di Jayden Edit v3.0!", "Welcome to Jayden Edit v3.0!"),
        tr("Tips: tahan klip lalu geser untuk memindahkan.", "Tip: long-press a clip then drag to move it.")
    )
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Inbox", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (Prefs.inbox.isNotEmpty()) TextButton({ Prefs.inbox = emptyList(); Prefs.save() }) { Text(tr("Hapus semua", "Clear all"), color = JColors.Cyan) }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            items(msgs) { m -> Text(m, color = JColors.Text, modifier = Modifier.fillMaxWidth().glass(14).padding(14.dp)) }
        }
    }
}

@Composable
fun Avatar(url: String, size: Int = 44) {
    val bmp by produceState<Bitmap?>(null, url) {
        value = if (url.isBlank()) null else withContext(Dispatchers.IO) { runCatching { URL(url).openStream().use { BitmapFactory.decodeStream(it) } }.getOrNull() }
    }
    Box(Modifier.size(size.dp).clip(CircleShape).background(JColors.Panel), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            ?: Icon(Icons.Filled.Person, null, tint = JColors.Cyan, modifier = Modifier.size((size * .6f).dp))
    }
}

@Composable
fun ProfileTab(vm: MainVM, go: (String) -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("Profil", "Profile"), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().glass(16).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(Prefs.accAvatar, 48); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                val loggedIn = Prefs.accProvider.isNotEmpty()
                Text(if (loggedIn) Prefs.accName else "Jayden Edit", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(if (loggedIn) (if (Prefs.accProvider == "google") "Google • " else "TikTok • ") + Prefs.accEmail else "v3.5.0", color = JColors.Muted, fontSize = 12.sp, maxLines = 1)
            }
            if (Prefs.premium) Icon(Icons.Filled.WorkspacePremium, null, tint = JColors.Gold)
        }
        if (Prefs.accProvider.isEmpty()) GradientButton(tr("Masuk / Daftar", "Sign in"), { go("login") }, Modifier.fillMaxWidth())
        else GradientButton(tr("Keluar", "Sign out"), { vm.logout(ctx) }, Modifier.fillMaxWidth())
        GradientButton("Premium", { go("premium") }, Modifier.fillMaxWidth())
        GradientButton(tr("Pengaturan", "Settings"), { go("settings") }, Modifier.fillMaxWidth())
    }
}

@Composable
fun LoginScreen(vm: MainVM, onDone: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Prefs.accProvider) { if (Prefs.accProvider.isNotEmpty()) onDone() }
    Column(Modifier.screenBg().statusBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        GlowIcon(Icons.Filled.Person, "", {}, size = 96)
        Spacer(Modifier.height(20.dp))
        Text(tr("Masuk ke Jayden Edit", "Sign in to Jayden Edit"), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(tr("Simpan profil Anda dan sambungkan akun. Project tetap tersimpan lokal di perangkat.", "Save your profile and link an account. Projects stay stored locally on your device."),
            color = JColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
        GradientButton(tr("Lanjutkan dengan Google", "Continue with Google"), { (ctx as? Activity)?.let { vm.loginGoogle(it) } }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.Black)
            .border(1.dp, Color.White.copy(alpha = .5f), RoundedCornerShape(26.dp))
            .clickable { vm.loginTikTok(ctx) }.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
            Text(tr("Lanjutkan dengan TikTok", "Continue with TikTok"), color = Color.White, fontWeight = FontWeight.Bold)
        }
        TextButton({ Prefs.loginSkipped = true; Prefs.save(); onDone() }, Modifier.padding(top = 16.dp)) {
            Text(tr("Lewati untuk sekarang", "Skip for now"), color = JColors.Cyan)
        }
    }
}

// ---------------- Effects catalog ----------------
@Composable
fun EffectsCatalogScreen(onBack: () -> Unit) {
    var cat by remember { mutableStateOf("Semua") }
    val list = FxCatalog.all.filter { cat == "Semua" || (cat == "★" && it.type in Prefs.favFx) || it.category == cat }
    Column(Modifier.screenBg().statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text(tr("Efek", "Effects"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${FxCatalog.all.size} " + tr("efek", "effects") + " • ${FxCatalog.transitions.size} " + tr("transisi", "transitions"), color = JColors.Muted, fontSize = 12.sp)
        }
        Text(tr("Buka project, pilih klip video, lalu ke tab Efek untuk menerapkan & men-keyframe. Ketuk bintang untuk favorit.", "Open a project, select a video clip, then use the Effects tab to apply & keyframe. Tap the star to favorite."), color = JColors.Muted, fontSize = 12.sp)
        LazyRow(Modifier.padding(vertical = 8.dp)) { items(listOf("Semua", "★") + FxCatalog.categories) { c -> IconChip(catIcon(c), c, c == cat) { cat = c } } }
        LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list) { f ->
                val fav = f.type in Prefs.favFx
                FxCard("fx", f.type, tr(f.id, f.en), false, fav, { Prefs.favFx = if (fav) Prefs.favFx - f.type else Prefs.favFx + f.type; Prefs.save() }, size = 100) { }
            }
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                Text(tr("Transisi", "Transitions"), color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            }
            items(FxCatalog.transitions) { t -> FxCard("tr", t, t.replaceFirstChar { ch -> ch.uppercase() }, false, size = 100) { } }
        }
    }
}

// ---------------- Assets ----------------
@Composable
fun AssetScreen(onBack: () -> Unit) {
    val tabs = listOf("audio" to "Audio", "sticker" to tr("Stiker", "Stickers"), "image" to tr("Gambar", "Images"))
    var tab by remember { mutableStateOf("audio") }
    var q by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { u ->
            runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val type = if (ctx.contentResolver.getType(u)?.startsWith("audio") == true) "audio" else "image"
            Prefs.assets = Prefs.assets + "$type|$u|${u.lastPathSegment?.substringAfterLast('/')}"
        }; Prefs.save()
    }
    Column(Modifier.screenBg().statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text("Asset", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton({ picker.launch(arrayOf("audio/*", "image/*")) }) { Icon(Icons.Filled.Add, null, tint = JColors.Cyan) }
        }
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(tr("Cari asset", "Search assets")) }, leadingIcon = { Icon(Icons.Filled.Search, null) })
        Row(Modifier.padding(vertical = 8.dp)) { tabs.forEach { (k, l) -> JChip(l, tab == k) { tab = k } } }
        if (tab == "sticker") {
            Text(tr("Ketuk untuk favorit (★ tampil di awal tab Stiker)", "Tap to favorite (★ shown first in Sticker tab)"), color = JColors.Muted, fontSize = 11.sp)
            LazyVerticalGrid(GridCells.Fixed(6)) { items(EMOJIS) { e ->
                val k = "emoji|$e"; val fav = k in Prefs.favAssets
                Text((if (fav) "★" else "") + e, fontSize = 28.sp, modifier = Modifier.padding(8.dp).clickable { Prefs.favAssets = if (fav) Prefs.favAssets - k else Prefs.favAssets + k; Prefs.save() })
            } }
        } else {
            val list = Prefs.assets.filter { it.startsWith("$tab|") && it.contains(q, true) }.sortedByDescending { it in Prefs.favAssets }
            if (list.isEmpty()) Text(tr("Belum ada asset. Impor lewat tombol +.", "No assets yet. Import with +."), color = JColors.Muted)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list) { a ->
                    val name = a.split("|").getOrElse(2) { "?" }
                    val fav = a in Prefs.favAssets
                    Row(Modifier.fillMaxWidth().glass(14).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (tab == "audio") Icons.Filled.MusicNote else Icons.Filled.Image, null, tint = JColors.Cyan)
                        Text(name, color = Color.White, modifier = Modifier.weight(1f).padding(horizontal = 10.dp), maxLines = 1)
                        IconButton({ Prefs.favAssets = if (fav) Prefs.favAssets - a else Prefs.favAssets + a; Prefs.save() }) {
                            Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null, tint = JColors.Cyan) }
                        IconButton({ Prefs.assets = Prefs.assets - a; Prefs.save() }) { Icon(Icons.Filled.Delete, null, tint = JColors.Muted) }
                    }
                }
            }
        }
    }
}

val EMOJIS: List<String> = "🔥 ✨ ⭐ 💥 🎵 🎬 ❤️ 😍 😂 😎 🤩 👍 💯 ⚡ 🌟 🎉 🚀 💫 👑 💎 🌈 ☁️ 🌙 ☀️ 🎮 ⚔️ 🛡️ 🏆 📍 ➡️ ⬆️ ❗ ❓ 💬".split(" ")

// ---------------- Settings ----------------
@Composable
fun SettingsScreen(onBack: () -> Unit, openPremium: () -> Unit) {
    val ctx = LocalContext.current
    var cacheMb by remember { mutableStateOf(dirSize(ctx.cacheDir) / 1_000_000) }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (!ok) { Prefs.notifications = false; Prefs.save() } }
    @Composable fun <T> Opt(title: String, cur: T, opts: List<T>, label: (T) -> String, set: (T) -> Unit) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, modifier = Modifier.weight(1f))
            opts.forEach { o -> JChip(label(o), o == cur) { set(o); Prefs.save() } }
        }
    }
    Column(Modifier.screenBg().statusBarsPadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text(tr("Pengaturan", "Settings"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.fillMaxWidth().glass(16).padding(14.dp)) {
            Opt(tr("Bahasa", "Language"), Prefs.lang, listOf("id", "en"), { if (it == "id") "Indonesia" else "English" }) { Prefs.lang = it }
            Opt("Theme", Prefs.amoled, listOf(false, true), { if (it) "AMOLED" else "Navy" }) { Prefs.amoled = it }
            Opt(tr("Kualitas Preview", "Preview Quality"), Prefs.previewQuality, listOf(480, 720, 1080), { "${it}p" }) { Prefs.previewQuality = it }
            Opt(tr("Resolusi Export", "Export Resolution"), Prefs.exportHeight, listOf(720, 1080, 1440, 2160), { "${it}p" }) { Prefs.exportHeight = it }
            Opt("FPS", Prefs.exportFps, listOf(24, 30, 60), { "$it" }) { Prefs.exportFps = it }
            Opt("Autosave", Prefs.autosaveSec, listOf(15, 30, 60, 120), { "${it}s" }) { Prefs.autosaveSec = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Notifikasi", "Notifications"), color = Color.White, modifier = Modifier.weight(1f))
                Switch(Prefs.notifications, { on ->
                    Prefs.notifications = on; Prefs.save()
                    if (on && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                        notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth().glass(16).padding(14.dp)) {
            Text(tr("Penyimpanan", "Storage"), color = Color.White, fontWeight = FontWeight.Bold)
            Text("Cache: $cacheMb MB • " + tr("Media project: ", "Project media: ") + dirSize(ctx.filesDir) / 1_000_000 + " MB", color = JColors.Muted)
            GradientButton(tr("Bersihkan Cache", "Clear Cache"), { ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() }; cacheMb = 0 }, Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth().glass(16).padding(14.dp)) {
            Text("Privacy", color = Color.White, fontWeight = FontWeight.Bold)
            Text(tr("Semua media & project diproses dan disimpan lokal di perangkat Anda. Tidak ada data diunggah.", "All media and projects are processed and stored locally on your device. Nothing is uploaded."), color = JColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Text(tr("Tentang Jayden Edit", "About Jayden Edit") + " • v3.0.0", color = JColors.Text)
        }
        Spacer(Modifier.height(10.dp))
        GradientButton("Premium", openPremium, Modifier.fillMaxWidth())
    }
}
private fun dirSize(f: File): Long = if (f.isFile) f.length() else f.listFiles()?.sumOf { dirSize(it) } ?: 0L

// ---------------- Premium ----------------
@Composable
fun PremiumScreen(onBack: () -> Unit) {
    val perks = listOf("Premium effects", "Premium transitions", "Premium templates", "Advanced keyframes", "4K export", "Advanced motion graphics", "Exclusive assets")
    Column(Modifier.screenBg().statusBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth()) { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) } }
        Box(Modifier.size(110.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFFFE08A), JColors.Gold, Color(0xFF1D4ED8)))), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.WorkspacePremium, null, tint = Color.White, modifier = Modifier.size(70.dp)) }
        Text("Jayden Edit Premium", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp).glass(18).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            perks.forEach { Row { Icon(Icons.Filled.Check, null, tint = JColors.Cyan); Spacer(Modifier.width(8.dp)); Text(it, color = Color.White) } }
        }
        GradientButton(if (Prefs.premium) tr("Premium Aktif (demo)", "Premium active (demo)") else tr("Aktifkan Premium (demo)", "Enable Premium (demo)"), { Prefs.premium = !Prefs.premium; Prefs.save() }, Modifier.fillMaxWidth())
        Text(tr("Catatan: Google Play Billing belum dihubungkan; tombol ini hanya flag lokal.", "Note: Google Play Billing is not wired yet; this is a local flag only."), color = JColors.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp), textAlign = TextAlign.Center)
    }
}

// ---------------- Export ----------------
@OptIn(UnstableApi::class)
@Composable
fun ExportScreen(vm: MainVM, onBack: () -> Unit, openPremium: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.project
    if (p == null) { LaunchedEffect(Unit) { onBack() }; return }
    var height by remember { mutableIntStateOf(Prefs.exportHeight) }
    var fps by remember { mutableIntStateOf(Prefs.exportFps) }
    var mbps by remember { mutableFloatStateOf(if (Prefs.exportHeight >= 2160) 30f else if (Prefs.exportHeight >= 1080) 12f else 6f) }
    var wm by remember { mutableStateOf(!Prefs.premium) }
    var progress by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Uri?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val engine = remember { ExportEngine(ctx) }
    val s = ExportEngine.Settings(height, fps, (mbps * 1_000_000).toInt(), wm || !Prefs.premium)
    val total = TimelineOps.totalMs(p)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = busy) { }
    DisposableEffect(Unit) {
        val w = (ctx as? Activity)?.window
        w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); engine.cancel() }
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Prefs.notifications && !Notifier.hasPermission(ctx)) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun doExport() {
        scope.launch(SafeHandler) { vm.save() }
        busy = true; err = null; result = null; progress = 0
        engine.start(p, s, { progress = it }) { file, e ->
            if (file == null) { busy = false; err = e ?: "Export error"; return@start }
            scope.launch(SafeHandler) {
                val name = p.name.replace(" ", "_") + "_" + System.currentTimeMillis() / 1000
                val uri = withContext(Dispatchers.IO) { runCatching { MediaUtil.saveToGallery(ctx, file, name) }.getOrNull().also { file.delete() } }
                busy = false
                if (uri != null) {
                    result = uri
                    val msg = tr("Ekspor selesai: ", "Export finished: ") + p.name
                    Prefs.addInbox(msg); Notifier.notify(ctx, "Jayden Edit", msg)
                } else err = tr("Gagal menyimpan ke Galeri", "Failed to save to Gallery")
            }
        }
    }
    val storagePerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) doExport() else err = tr("Izin penyimpanan diperlukan", "Storage permission is required")
    }

    Column(Modifier.screenBg().statusBarsPadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack, enabled = !busy) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text(tr("Ekspor Video", "Export Video"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.fillMaxWidth().glass(16).padding(14.dp)) {
            Text(tr("Resolusi", "Resolution"), color = JColors.Muted)
            LazyRow { items(listOf(480, 720, 1080, 1440, 2160)) { h -> JChip(when (h) { 720 -> "720p HD"; 1080 -> "1080p FHD"; 1440 -> "2K"; 2160 -> "4K ★"; else -> "${h}p" }, h == height) { height = h } } }
            Text("FPS", color = JColors.Muted, modifier = Modifier.padding(top = 8.dp))
            Row { listOf(24, 30, 60).forEach { JChip("$it", it == fps) { fps = it } } }
            Text(tr("FPS berlaku penuh untuk klip gambar; video mengikuti frame rate sumber.", "FPS fully applies to image clips; video follows the source frame rate."), color = JColors.Muted, fontSize = 11.sp)
            LabeledSlider("Bitrate", mbps, 1f..60f, { mbps = it }) { "%.0f Mbps".format(it) }
            Text(tr("Format: MP4 (H.264; H.265 untuk 4K)", "Format: MP4 (H.264; H.265 for 4K)"), color = JColors.Muted, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Ekspor dengan Watermark", "Export with Watermark"), color = Color.White, modifier = Modifier.weight(1f))
                Switch(wm || !Prefs.premium, { wm = it }, enabled = Prefs.premium && !busy)
            }
            if (!Prefs.premium) Text(tr("Hilangkan watermark & 4K dengan Premium.", "Remove watermark & unlock 4K with Premium."), color = JColors.Gold, fontSize = 11.sp)
        }
        val mb = ExportEngine.estimateBytes(total, s) / 1_000_000.0
        Text(tr("Estimasi ukuran: ", "Estimated size: ") + "%.1f MB • ".format(mb) + "%d:%02d".format(total / 60000, total / 1000 % 60), color = JColors.Cyan, modifier = Modifier.padding(vertical = 10.dp))
        if (busy) {
            LinearProgressIndicator({ progress / 100f }, Modifier.fillMaxWidth().clip(CircleShape), color = JColors.Cyan)
            Text("$progress%", color = Color.White, modifier = Modifier.padding(vertical = 6.dp))
            Text(tr("Jangan tutup aplikasi selama ekspor berjalan.", "Keep the app open while exporting."), color = JColors.Muted, fontSize = 11.sp)
            GradientButton(tr("Batalkan", "Cancel"), { engine.cancel(); busy = false }, Modifier.fillMaxWidth())
        } else {
            GradientButton(tr("Ekspor Sekarang", "Export Now"), {
                if (height >= 2160 && !Prefs.premium) { vm.say(tr("Ekspor 4K khusus Premium", "4K export is Premium only")); openPremium() }
                else if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
                    storagePerm.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                else doExport()
            }, Modifier.fillMaxWidth())
        }
        err?.let { Text(it, color = Color(0xFFFF6B6B), modifier = Modifier.padding(top = 8.dp)) }
        result?.let { u ->
            Text(tr("Tersimpan di Galeri ✓", "Saved to Gallery ✓"), color = JColors.Cyan, modifier = Modifier.padding(top = 10.dp))
            GradientButton(tr("Putar", "Play"), {
                ctx.startActivity(Intent(Intent.ACTION_VIEW).apply { setDataAndType(u, "video/mp4"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) })
            }, Modifier.fillMaxWidth().padding(top = 6.dp))
            GradientButton(tr("Bagikan", "Share"), {
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "video/mp4"; putExtra(Intent.EXTRA_STREAM, u); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Share"))
            }, Modifier.fillMaxWidth().padding(top = 6.dp))
        }
    }
}
