package com.jayden.motionstudio.ui

import android.content.ContentValues
import android.content.Intent
import android.opengl.GLSurfaceView
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import com.jayden.motionstudio.scene.ProjectStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.MediaCatalog
import com.jayden.motionstudio.effects.MediaItem
import com.jayden.motionstudio.effects.PresetCatalog
import com.jayden.motionstudio.render.LayerBitmapCache
import com.jayden.motionstudio.render.SceneRenderer
import com.jayden.motionstudio.render.snapshot
import com.jayden.motionstudio.scene.LayerContent
import com.jayden.motionstudio.scene.LayerType
import com.jayden.motionstudio.scene.Transform
import com.jayden.motionstudio.scene.stateAt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.max

private enum class Tool(val label: String, val icon: JIcon) {
    EDIT("Edit", JIcon.EDIT), PROP("Keyframe", JIcon.DIAMOND), CURVE("Kurva", JIcon.CURVE), AUDIO("Audio", JIcon.AUDIO), TEXT("Teks", JIcon.TEXT),
    OVERLAY("Overlay", JIcon.OVERLAY), FX("Efek", JIcon.SPARKLE), PRESET("Preset", JIcon.PRESET), PROJECT("Proyek", JIcon.GEAR)
}

@Composable
fun StudioScreen(state: StudioState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var glView by remember { mutableStateOf<GLSurfaceView?>(null) }
    var tool by remember { mutableStateOf<Tool?>(Tool.EDIT) }
    var pxPerMs by remember { mutableFloatStateOf(0.06f) }
    var scrollMs by remember { mutableLongStateOf(0L) }
    var showOriginal by remember { mutableStateOf(false) }
    var immersive by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }

    val bitmaps = remember { LayerBitmapCache(ctx.applicationContext, scope, onReady = { glView?.requestRender() }, onError = { error = it }) }
    val renderer = remember { SceneRenderer(ctx.applicationContext, bitmaps) { error = it } }

    val presets by produceState<List<FxPreset>>(emptyList()) { value = withContext(Dispatchers.Default) { PresetCatalog.all(ctx.applicationContext) } }
    val luts by produceState<List<MediaItem>>(emptyList()) { value = withContext(Dispatchers.Default) { MediaCatalog.luts(ctx.applicationContext) } }
    val overlays by produceState<List<MediaItem>>(emptyList()) { value = withContext(Dispatchers.Default) { MediaCatalog.overlays(ctx.applicationContext) } }
    val stickers by produceState<List<MediaItem>>(emptyList()) { value = withContext(Dispatchers.Default) { MediaCatalog.stickers(ctx.applicationContext) } }
    LaunchedEffect(presets) { renderer.setPresets(presets) }

    LaunchedEffect(state, glView) {
        snapshotFlow { Triple(state.project, state.version, state.timeMs) }.collect { (p, _, t) ->
            renderer.project = p; renderer.timeMs = t; glView?.requestRender()
        }
    }
    LaunchedEffect(showOriginal) { renderer.showOriginal = showOriginal; glView?.requestRender() }

    LaunchedEffect(state.playing) {
        if (!state.playing) return@LaunchedEffect
        var last = 0L
        if (state.timeMs >= state.project.durationMs) state.seek(0)
        while (state.playing) {
            androidx.compose.runtime.withFrameNanos { n ->
                if (last != 0L) {
                    val next = state.timeMs + (n - last) / 1_000_000L
                    if (next >= state.project.durationMs) {
                        if (state.loop) { state.seek(0); scrollMs = 0 } else { state.seek(state.project.durationMs); state.playing = false }
                    } else state.seek(next)
                }
                last = n
            }
        }
    }

    // simpan otomatis saat app dijeda
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, glView) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> { state.playing = false; glView?.onPause(); ProjectStore.save(ctx, state.project) }
                Lifecycle.Event.ON_RESUME -> glView?.onResume()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
    }

    fun leave() { state.playing = false; ProjectStore.save(ctx, state.project); onBack() }
    BackHandler { if (showExport) showExport = false else if (immersive) immersive = false else leave() }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val l = state.addLayer("Gambar", LayerType.IMAGE, LayerContent(imageUri = uri.toString()))
        scope.launch {
            val b = com.jayden.motionstudio.engine.ImageLoader.load(ctx, uri, 2048)
            if (b != null) {
                val s = minOf(state.project.width.toFloat() / b.width, state.project.height.toFloat() / b.height)
                l.scaleX.base = s; l.scaleY.base = s; b.recycle(); state.touch()
            }
        }
    }

    fun exportFrame() {
        state.playing = false
        val gl = glView ?: return
        renderer.snapshot(gl, state.timeMs) { bmp ->
            if (bmp == null) { error = "Gagal mengambil frame."; return@snapshot }
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    val cv = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "JaydenMotion_${System.currentTimeMillis()}.png")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/JaydenMotionStudio")
                    }
                    val u = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)!!
                    ctx.contentResolver.openOutputStream(u)!!.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }.isSuccess
                withContext(Dispatchers.Main) { Toast.makeText(ctx, if (ok) "Frame disimpan ke Pictures/JaydenMotionStudio" else "Gagal menyimpan frame", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    fun resolveName(kind: com.jayden.motionstudio.engine.StackItem.Kind, id: String): String? = when (kind) {
        com.jayden.motionstudio.engine.StackItem.Kind.EFFECT -> com.jayden.motionstudio.effects.EffectCatalog.effects.firstOrNull { it.id == id }?.name
        com.jayden.motionstudio.engine.StackItem.Kind.PRESET -> presets.firstOrNull { it.id == id }?.name
        com.jayden.motionstudio.engine.StackItem.Kind.LUT -> luts.firstOrNull { it.id == id }?.name
        com.jayden.motionstudio.engine.StackItem.Kind.OVERLAY -> overlays.firstOrNull { it.id == id }?.name
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().crimsonBackdrop()) {
        // ---------------- bar atas
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallIconButton(JIcon.BACK) { leave() }
            Text(state.project.name, color = JColors.White, fontSize = 17.sp, maxLines = 1, modifier = Modifier.weight(1f))
            SmallIconButton(JIcon.EXPORT, JColors.Cyan) { state.playing = false; showExport = true }
            SmallIconButton(JIcon.GEAR) { tool = Tool.PROJECT; immersive = false }
            SmallIconButton(JIcon.FULLSCREEN) { immersive = !immersive }
        }
        error?.let {
            Row(Modifier.fillMaxWidth().background(Color(0xFF3A1620)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, color = JColors.White, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 3)
                TextButton(onClick = { error = null }) { Text("Tutup", fontSize = 11.sp) }
            }
        }

        // ---------------- preview + gesture
        Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            val ratio = state.project.width.toFloat() / state.project.height
            Box(Modifier.fillMaxHeight().aspectRatio(ratio, matchHeightConstraintsFirst = true).neonCard(10.dp, Color.Black, JColors.Line)) {
                AndroidView(factory = { c ->
                    GLSurfaceView(c).apply {
                        setEGLContextClientVersion(2); setRenderer(renderer)
                        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY; glView = this
                    }
                }, modifier = Modifier.fillMaxSize())
                PreviewOverlay(state, bitmaps)
            }
            if (state.project.layers.isEmpty()) Text("Tambah layer lewat Overlay atau Teks", color = JColors.Silver, fontSize = 12.sp)
        }

        // ---------------- transport (undo, redo, |<, play, >|, loop, banding asli)
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            SmallIconButton(JIcon.UNDO, if (state.canUndo) JColors.White else JColors.Silver.copy(alpha = .35f)) { state.undo() }
            SmallIconButton(JIcon.REDO, if (state.canRedo) JColors.White else JColors.Silver.copy(alpha = .35f)) { state.redo() }
            SmallIconButton(JIcon.SKIP_PREV) { state.seek(0); scrollMs = 0 }
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(26.dp)).background(Brush.radialGradient(listOf(Color(0xFFFF3B5C), Color(0xFFB80F36)))).clickable { state.playing = !state.playing }, contentAlignment = Alignment.Center) {
                JIconView(if (state.playing) JIcon.PAUSE else JIcon.PLAY, 26.dp)
            }
            SmallIconButton(JIcon.SKIP_NEXT) { state.seek(state.project.durationMs) }
            SmallIconButton(JIcon.LOOP, if (state.loop) JColors.Cyan else JColors.Silver) { state.loop = !state.loop }
            Text(if (showOriginal) "Asli" else "Efek", color = if (showOriginal) JColors.Silver else JColors.Cyan, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { showOriginal = !showOriginal }.padding(8.dp))
        }

        if (!immersive) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${fmt(state.timeMs)} / ${fmt(state.project.durationMs)}", color = JColors.Silver, fontSize = 11.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { pxPerMs = (pxPerMs / 1.5f).coerceAtLeast(0.01f) }) { Text("-", fontSize = 16.sp) }
                TextButton(onClick = { pxPerMs = (pxPerMs * 1.5f).coerceAtMost(0.6f) }) { Text("+", fontSize = 16.sp) }
            }
            TimelineView(state, pxPerMs, scrollMs) { scrollMs = it }

            // panel alat (ketuk alat yang sama lagi untuk menutup)
            if (tool != null) {
                Box(Modifier.fillMaxWidth().height(230.dp).background(JColors.Surface)) {
                    when (tool) {
                        Tool.EDIT -> LayerPanel(state, { pickImage.launch(arrayOf("image/*")) }, stickers)
                        Tool.PROP -> PropertyPanel(state)
                        Tool.CURVE -> CurvePanel(state)
                        Tool.AUDIO -> InfoPanel("Audio belum tersedia", "Track audio, waveform, volume, dan fade belum ada di versi ini. Ini fase berikutnya setelah video.")
                        Tool.TEXT -> LayerPanel(state, { pickImage.launch(arrayOf("image/*")) }, stickers)
                        Tool.OVERLAY -> OverlayPanel(state, { pickImage.launch(arrayOf("image/*")) }, stickers)
                        Tool.FX -> EffectPanel(state, presets, luts, overlays, 0)
                        Tool.PRESET -> EffectPanel(state, presets, luts, overlays, 1)
                        Tool.PROJECT -> ProjectPanel(state, ::resolveName)
                        null -> Unit
                    }
                }
            }
            // toolbar bawah
            Row(Modifier.fillMaxWidth().background(JColors.Bg).border(1.dp, JColors.Line.copy(alpha = .25f)).horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                Tool.values().forEach { t ->
                    val on = tool == t
                    Column(Modifier.width(72.dp).clickable {
                        if (t == Tool.TEXT) { state.addLayer("Teks", LayerType.TEXT, LayerContent(text = "Teks Baru")); tool = Tool.TEXT }
                        else tool = if (on) null else t
                    }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        JIconView(t.icon, 24.dp, if (on) JColors.Cyan else JColors.Silver)
                        Text(t.label, color = if (on) JColors.Cyan else JColors.Silver, fontSize = 11.sp)
                    }
                }
            }
        }
    }
    if (showExport) ExportOverlay(state, onClose = { showExport = false }, onExportFrame = { exportFrame() })
    }
}

/** Kotak seleksi + gesture: ketuk = pilih layer, seret = geser, cubit = skala + rotasi (otomatis keyframe jika properti beranimasi). */
@Composable
private fun PreviewOverlay(state: StudioState, bitmaps: LayerBitmapCache) {
    var lastEvent by remember { mutableLongStateOf(0L) }
    val v = state.version
    Canvas(
        Modifier.fillMaxSize()
            .pointerInput(state.project) {
                detectTapGestures { o ->
                    val p = state.project; val k = p.width / size.width.toFloat()
                    val cx = (o.x - size.width / 2f) * k; val cy = (o.y - size.height / 2f) * k
                    val hit = p.layers.asReversed().firstOrNull { l ->
                        l.isActiveAt(state.timeMs) && bitmaps.sizeOf(l)?.let { (w, h) -> Transform.hit(l.stateAt(state.timeMs), w, h, cx, cy) } == true
                    }
                    if (hit != null) state.selectedId = hit.id
                }
            }
            .pointerInput(state.project) {
                detectTransformGestures { _, pan, zoom, rot ->
                    val l = state.selected ?: return@detectTransformGestures
                    if (l.locked || !l.isActiveAt(state.timeMs)) return@detectTransformGestures
                    val now = System.currentTimeMillis()
                    if (now - lastEvent > 400) state.checkpoint()      // satu snapshot undo per gestur
                    lastEvent = now
                    val k = state.project.width / size.width.toFloat()
                    val st = l.stateAt(state.timeMs)
                    if (pan != Offset.Zero) { state.setProp(l.posX, st.posX + pan.x * k); state.setProp(l.posY, st.posY + pan.y * k) }
                    if (zoom != 1f) { state.setProp(l.scaleX, st.scaleX * zoom); state.setProp(l.scaleY, st.scaleY * zoom) }
                    if (rot != 0f) state.setProp(l.rotation, st.rotationDeg + rot)
                }
            }
    ) {
        val p = state.project; val l = state.selected ?: return@Canvas
        if (!l.isActiveAt(state.timeMs)) return@Canvas
        val (w, h) = bitmaps.sizeOf(l) ?: return@Canvas
        val k = size.width / p.width
        val c = Transform.corners(l.stateAt(state.timeMs), w, h)
        val path = Path()
        for (i in 0 until 4) {
            val x = size.width / 2f + c[i * 2] * k; val y = size.height / 2f + c[i * 2 + 1] * k
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, JColors.Cyan, style = Stroke(3f))
        for (i in 0 until 4) drawCircle(JColors.Cyan, 7f, Offset(size.width / 2f + c[i * 2] * k, size.height / 2f + c[i * 2 + 1] * k))
        if (v < 0) return@Canvas
    }
}
