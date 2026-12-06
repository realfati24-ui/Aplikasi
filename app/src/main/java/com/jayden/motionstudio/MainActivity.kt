package com.jayden.motionstudio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.opengl.GLSurfaceView
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.jayden.motionstudio.auth.Auth
import com.jayden.motionstudio.auth.AuthBus
import com.jayden.motionstudio.auth.AuthConfig
import com.jayden.motionstudio.auth.LoginScreen
import com.jayden.motionstudio.auth.SessionStore
import com.jayden.motionstudio.effects.EffectCatalog
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.MediaCatalog
import com.jayden.motionstudio.effects.MediaItem
import com.jayden.motionstudio.effects.PresetCatalog
import com.jayden.motionstudio.engine.EffectRenderer
import com.jayden.motionstudio.engine.ImageLoader
import com.jayden.motionstudio.engine.StackItem
import com.jayden.motionstudio.engine.StackSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_STACK = 12
private val Bg = Color(0xFF080B12)
private val Surface1 = Color(0xFF101722)
private val Card = Color(0xFF151F2D)
private val Blue = Color(0xFF168CFF)
private val Cyan = Color(0xFF4DEBFF)
private val White = Color(0xFFF5F8FF)
private val Silver = Color(0xFFB8C7D9)

class MainActivity : ComponentActivity() {
    /** Callback login TikTok (App Link) -> AuthBus -> LoginScreen. */
    private fun deliverAuthIntent(i: Intent?) {
        val data = i?.data ?: return
        if (AuthConfig.tiktokReady && AuthConfig.isTikTokCallback(data)) AuthBus.callback.value = data
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deliverAuthIntent(intent)
        addOnNewIntentListener { deliverAuthIntent(it) }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Blue, secondary = Cyan, background = Bg, surface = Surface1,
                    onPrimary = White, onBackground = White, onSurface = White, onSurfaceVariant = Silver
                )
            ) { AppRoot() }
        }
    }
}

private data class Pick(val key: String, val kind: StackItem.Kind, val id: String, val name: String, val thumb: Int)

private val TABS = listOf(
    "Efek Dasar" to null, "Warna" to "WARNA", "Glitch" to "GLITCH", "Distorsi" to "DISTORSI",
    "Cahaya" to "CAHAYA", "Stilisasi" to "STILISASI", "Blur" to "BLUR", "Kombo" to "KOMBO",
    "LUT" to "LUT", "Overlay" to "OVERLAY"
)

@Composable
private fun AppRoot() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(SessionStore.load(ctx)) }
    val u = user
    if (u == null) {
        LoginScreen { s -> SessionStore.save(ctx, s); user = s }
    } else {
        EditorScreen(header = {
            Row(
                Modifier.fillMaxWidth().background(Surface1).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Masuk: ${u.label} (${u.provider})", color = Silver, fontSize = 11.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    scope.launch { Auth.signOut(ctx) }
                    SessionStore.clear(ctx); user = null
                }) { Text("Keluar", fontSize = 12.sp) }
            }
        })
    }
}

@Composable
private fun EditorScreen(header: @Composable () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var hasImage by remember { mutableStateOf(false) }
    var showOriginal by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Long?>(null) }
    var glView by remember { mutableStateOf<GLSurfaceView?>(null) }
    val stack = remember { mutableStateListOf<StackItem>() }
    var failedItem by remember { mutableStateOf<Triple<Long, String, String>?>(null) }
    var crashLog by remember { mutableStateOf(CrashLogger.read(ctx)) }
    val renderer = remember {
        EffectRenderer(
            ctx.applicationContext,
            onError = { error = it },
            onItemFailed = { uid, name, msg -> failedItem = Triple(uid, name, msg) }
        )
    }

    // Katalog preset dibaca di background thread.
    val presets by produceState<List<FxPreset>>(emptyList()) {
        val r = withContext(Dispatchers.Default) { runCatching { PresetCatalog.all(ctx.applicationContext) } }
        r.onFailure { error = "Gagal memuat preset: ${it.message}" }
        value = r.getOrDefault(emptyList())
    }
    val luts by produceState<List<MediaItem>>(emptyList()) {
        val r = withContext(Dispatchers.Default) { runCatching { MediaCatalog.luts(ctx.applicationContext) } }
        r.onFailure { error = "Gagal memuat LUT: ${it.message}" }
        value = r.getOrDefault(emptyList())
    }
    val overlays by produceState<List<MediaItem>>(emptyList()) {
        val r = withContext(Dispatchers.Default) { runCatching { MediaCatalog.overlays(ctx.applicationContext) } }
        r.onFailure { error = "Gagal memuat overlay: ${it.message}" }
        value = r.getOrDefault(emptyList())
    }
    LaunchedEffect(presets) { renderer.setPresets(presets) }
    LaunchedEffect(Unit) { snapshotFlow { stack.toList() }.collect { renderer.setStack(it) } }
    LaunchedEffect(showOriginal) { renderer.showOriginal = showOriginal }

    // Pause/resume GL view mengikuti lifecycle.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, glView) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> glView?.onPause()
                Lifecycle.Event.ON_RESUME -> glView?.onResume()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val bmp = ImageLoader.load(ctx, uri)
            if (bmp == null) error = "Gagal membuka gambar."
            else { renderer.setBitmap(bmp); hasImage = true }
        }
    }

    fun update(uid: Long, f: (StackItem) -> StackItem) {
        val i = stack.indexOfFirst { it.uid == uid }
        if (i >= 0) stack[i] = f(stack[i])
    }
    LaunchedEffect(failedItem) {
        failedItem?.let { (uid, name, msg) ->
            update(uid) { it.copy(enabled = false) }
            error = "Efek \"$name\" dimatikan otomatis karena error: $msg"
            failedItem = null
        }
    }
    fun move(uid: Long, delta: Int) {
        val i = stack.indexOfFirst { it.uid == uid }
        val j = i + delta
        if (i >= 0 && j in stack.indices) { val t = stack.removeAt(i); stack.add(j, t) }
    }
    fun resolveName(kind: StackItem.Kind, id: String): String? = when (kind) {
        StackItem.Kind.EFFECT -> EffectCatalog.effects.firstOrNull { it.id == id }?.name
        StackItem.Kind.PRESET -> presets.firstOrNull { it.id == id }?.name
        StackItem.Kind.LUT -> luts.firstOrNull { it.id == id }?.name
        StackItem.Kind.OVERLAY -> overlays.firstOrNull { it.id == id }?.name
    }

    val picks = remember(tab, query, presets, luts, overlays) {
        val q = query.trim()
        when (val cat = TABS[tab].second) {
            null -> EffectCatalog.effects.filter { it.name.contains(q, true) }.map {
                Pick("e_${it.id}", StackItem.Kind.EFFECT, it.id, it.name, EffectCatalog.drawableRes(ctx, "fx", it.id))
            }
            "LUT" -> luts.filter { it.name.contains(q, true) }.map {
                Pick("l_${it.id}", StackItem.Kind.LUT, it.id, it.name, EffectCatalog.drawableRes(ctx, "lutp", it.id))
            }
            "OVERLAY" -> overlays.filter { it.name.contains(q, true) }.map {
                Pick("o_${it.id}", StackItem.Kind.OVERLAY, it.id, it.name, MediaCatalog.overlayRes(ctx, it.id))
            }
            else -> presets.filter { it.category == cat && it.name.contains(q, true) }.map {
                Pick("p_${it.id}", StackItem.Kind.PRESET, it.id, it.name, PresetCatalog.thumbRes(ctx, it))
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        header()
        // ---------------- preview (GLSurfaceView sungguhan)
        Box(Modifier.fillMaxWidth().height(260.dp).background(Color.Black)) {
            AndroidView(
                factory = { c ->
                    GLSurfaceView(c).apply {
                        setEGLContextClientVersion(2)
                        preserveEGLContextOnPause = true
                        renderer.attach(this)
                        setRenderer(renderer)
                        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                        glView = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (!hasImage) Text("Pilih gambar untuk mulai", color = Silver, modifier = Modifier.align(Alignment.Center))
        }
        crashLog?.let { log ->
            Row(Modifier.fillMaxWidth().background(Color(0xFF3A2A10)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("App berhenti tiba-tiba pada sesi sebelumnya.", color = White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("crash log", log))
                    Toast.makeText(ctx, "Log disalin. Kirim ke pengembang.", Toast.LENGTH_SHORT).show()
                }) { Text("Salin log") }
                TextButton(onClick = { CrashLogger.clear(ctx); crashLog = null }) { Text("Hapus") }
            }
        }
        error?.let {
            Row(Modifier.fillMaxWidth().background(Color(0xFF3A1620)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, color = White, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 4)
                TextButton(onClick = { error = null }) { Text("Tutup") }
            }
        }

        // ---------------- aksi
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { picker.launch("image/*") }) { Text("Pilih Gambar", fontSize = 12.sp) }
            OutlinedButton(onClick = {
                ctx.getSharedPreferences("jayden_motion", Context.MODE_PRIVATE).edit().putString("stack", StackSerializer.encode(stack)).apply()
                Toast.makeText(ctx, "Stack disimpan (${stack.size} efek)", Toast.LENGTH_SHORT).show()
            }) { Text("Simpan", fontSize = 12.sp) }
            OutlinedButton(onClick = {
                val json = ctx.getSharedPreferences("jayden_motion", Context.MODE_PRIVATE).getString("stack", null)
                if (json == null) Toast.makeText(ctx, "Belum ada stack tersimpan", Toast.LENGTH_SHORT).show()
                else runCatching { StackSerializer.decode(json, ::resolveName) }
                    .onSuccess { stack.clear(); stack.addAll(it); selected = it.firstOrNull()?.uid }
                    .onFailure { error = "Gagal memuat stack: ${it.message}" }
            }) { Text("Muat", fontSize = 12.sp) }
            OutlinedButton(onClick = { stack.clear(); selected = null }) { Text("Reset", fontSize = 12.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Tampilkan asli", color = Silver, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Switch(checked = showOriginal, onCheckedChange = { showOriginal = it })
        }

        // ---------------- effect stack
        Text("Effect stack (${stack.size})", color = Cyan, fontSize = 12.sp, modifier = Modifier.padding(start = 12.dp, top = 4.dp))
        if (stack.isEmpty()) {
            Text("Kosong. Ketuk efek di bawah untuk menambahkan.", color = Silver, fontSize = 11.sp, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
        } else {
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(stack, key = { it.uid }) { it0 ->
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(if (it0.uid == selected) Blue else Card)
                            .clickable { selected = it0.uid }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) { Text(it0.name, color = if (it0.enabled) White else Silver, fontSize = 12.sp) }
                }
            }
            stack.firstOrNull { it.uid == selected }?.let { sel ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Intensitas ${(sel.intensity * 100).toInt()}%", color = Silver, fontSize = 11.sp)
                    Slider(value = sel.intensity, onValueChange = { v -> update(sel.uid) { it.copy(intensity = v) } },
                        valueRange = 0f..1f, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { move(sel.uid, -1) }) { Text("Naik", fontSize = 12.sp) }
                    TextButton(onClick = { move(sel.uid, +1) }) { Text("Turun", fontSize = 12.sp) }
                    TextButton(onClick = { update(sel.uid) { it.copy(enabled = !it.enabled) } }) { Text(if (sel.enabled) "Matikan" else "Aktifkan", fontSize = 12.sp) }
                    TextButton(onClick = { stack.removeAll { it.uid == sel.uid }; selected = stack.lastOrNull()?.uid }) { Text("Hapus", fontSize = 12.sp) }
                }
            }
        }

        // ---------------- katalog
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            label = { Text("Cari efek / preset") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        )
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp, containerColor = Bg) {
            TABS.forEachIndexed { i, t ->
                val n = when (t.second) {
                    null -> EffectCatalog.effects.size
                    "LUT" -> luts.size
                    "OVERLAY" -> overlays.size
                    else -> presets.count { it.category == t.second }
                }
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text("${t.first} ($n)", fontSize = 12.sp) })
            }
        }
        if (tab != 0 && presets.isEmpty() && TABS[tab].second !in listOf("LUT", "OVERLAY")) {
            Text("Memuat preset...", color = Silver, modifier = Modifier.padding(12.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(92.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(picks, key = { it.key }) { p ->
                Column(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Card).clickable {
                        if (stack.size >= MAX_STACK) {
                            error = "Maksimal $MAX_STACK efek dalam satu stack untuk menjaga performa."
                        } else {
                            val item = StackItem(StackSerializer.nextUid(), p.kind, p.id, p.name)
                            stack.add(item); selected = item.uid
                        }
                    }.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (p.thumb != 0) Image(painterResource(p.thumb), p.name, Modifier.size(84.dp).clip(RoundedCornerShape(8.dp)))
                    else Box(Modifier.size(84.dp).background(Surface1))
                    Text(p.name, color = White, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}
