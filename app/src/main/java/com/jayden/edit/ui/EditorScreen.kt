@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, UnstableApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.jayden.edit.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.jayden.edit.data.Prefs
import com.jayden.edit.data.safely
import com.jayden.edit.data.tr
import com.jayden.edit.engine.KeyframeEngine
import com.jayden.edit.engine.TimelineOps
import com.jayden.edit.media.FxCatalog
import com.jayden.edit.media.Preview
import com.jayden.edit.media.ThumbCache
import com.jayden.edit.model.*
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.roundToInt

private enum class Tool(val icon: androidx.compose.ui.graphics.vector.ImageVector, val id: String, val en: String) {
    EDIT(Icons.Filled.ContentCut, "Edit", "Edit"), AUDIO(Icons.Filled.MusicNote, "Audio", "Audio"),
    TEXT(Icons.Filled.TextFields, "Teks", "Text"), STICKER(Icons.Filled.EmojiEmotions, "Stiker", "Sticker"),
    LAYER(Icons.Filled.Layers, "Layer", "Layer"),
    FX(Icons.Filled.AutoAwesome, "Efek", "Effects"), FILTER(Icons.Filled.Tune, "Filter", "Filter"),
    KEY(Icons.Filled.Timeline, "Keyframe", "Keyframe"), TRANS(Icons.Filled.SwapHoriz, "Transisi", "Transition")
}

private val RULER_H = 22.dp
private val TRACK_H = 44.dp

@Composable
fun EditorScreen(vm: MainVM, onBack: () -> Unit, onExport: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.project
    if (p == null) { LaunchedEffect(Unit) { onBack() }; return }
    val preview = remember { Preview(ctx) }
    DisposableEffect(Unit) { preview.onFallback = { vm.say(it) }; onDispose { preview.release() } }
    var playing by remember { mutableStateOf(false) }
    var tool by remember { mutableStateOf<Tool?>(Tool.EDIT) }
    var fullscreen by remember { mutableStateOf(false) }
    var safeArea by remember { mutableStateOf(false) }
    var dpPerSec by remember { mutableFloatStateOf(70f) }
    var renaming by remember { mutableStateOf(false) }
    var aspectMenu by remember { mutableStateOf(false) }
    var assetDialog by remember { mutableStateOf(false) }
    val total = TimelineOps.totalMs(p)

    LaunchedEffect(Unit) { safely { preview.setQuality(Prefs.previewQuality) } }
    LaunchedEffect(p) {
        safely {
            preview.load(p, vm.playheadMs)
            delay(120)
            if (!playing) preview.refreshFrame()
        }
    }
    LaunchedEffect(playing) {
        safely { if (playing) {
            val t0 = TimelineOps.totalMs(vm.project ?: p)
            if (vm.playheadMs >= t0 - 50) { preview.seek(0); vm.playheadMs = 0 }
            preview.play()
            var last = System.nanoTime()
            while (playing) {
                val now = System.nanoTime(); val dt = (now - last) / 1_000_000; last = now
                val cur = vm.project ?: break
                val tot = TimelineOps.totalMs(cur)
                val videoEnd = TimelineOps.main(cur).lastOrNull()?.endMs ?: 0L
                // Setelah video habis tetapi teks/audio masih ada, playhead lanjut berjalan dengan jam sistem.
                val pos = if (preview.ended() || vm.playheadMs >= videoEnd) vm.playheadMs + dt else preview.positionMs()
                vm.playheadMs = pos.coerceAtMost(tot)
                preview.clockMs = vm.playheadMs
                preview.syncAudio(cur, vm.playheadMs, true)
                if (vm.playheadMs >= tot - 20) playing = false
                delay(16)
            }
        } }
        runCatching { preview.pause() }
    }
    fun seek(ms: Long) {
        val m = ms.coerceIn(0, max(total, 1)); vm.playheadMs = m
        runCatching { preview.seek(m); preview.syncAudio(p, m, false); if (!playing) preview.refreshFrame() }
    }

    val media = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { runCatching { ctx.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        if (uris.isNotEmpty()) vm.addMedia(uris)
    }
    val overlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { runCatching { ctx.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        if (uris.isNotEmpty()) vm.addOverlayImages(uris)
    }
    val landscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp

    BackHandler { if (fullscreen) fullscreen = false else { playing = false; vm.saveNow(); onBack() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { playing = false; vm.saveQuiet() }

    @Composable fun PreviewArea(mod: Modifier) = Column(mod) {
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.aspectRatio(p.aspectW / p.aspectH.toFloat()).clip(RoundedCornerShape(6.dp)).background(Color.Black)
                .pointerInput(vm.selectedId) {
                    // Gizmo: geser = posisi, pinch = skala, dua jari memutar = rotasi (auto-keyframe bila sudah ada keyframe)
                    detectTransformGestures { _, pan, zoom, rot ->
                        val id = vm.selectedId ?: return@detectTransformGestures
                        val cur = vm.project?.let { pr -> TimelineOps.find(pr, id) } ?: return@detectTransformGestures
                        if (cur.track == TrackType.AUDIO) return@detectTransformGestures
                        val m = HashMap<String, Float>()
                        if (pan.x != 0f) m["posX"] = (vm.current(cur, "posX") + pan.x / (size.width / 2f)).coerceIn(-2f, 2f)
                        if (pan.y != 0f) m["posY"] = (vm.current(cur, "posY") - pan.y / (size.height / 2f)).coerceIn(-2f, 2f)
                        if (zoom != 1f) m["scale"] = (vm.current(cur, "scale") * zoom).coerceIn(.1f, 3f)
                        if (rot != 0f) m["rotation"] = ((vm.current(cur, "rotation") - rot + 180f) % 360f + 360f) % 360f - 180f
                        if (m.isNotEmpty()) vm.setProps(id, m)
                    }
                }) {
                AndroidView({ c -> PlayerView(c).apply { player = preview.player; useController = false; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM; setShutterBackgroundColor(android.graphics.Color.TRANSPARENT) } }, Modifier.fillMaxSize())
                listOf(TrackType.OVERLAY, TrackType.SHAPE, TrackType.TEXT, TrackType.STICKER).forEach { tt ->
                    TimelineOps.clips(p, tt).filter { vm.playheadMs >= it.startMs && vm.playheadMs < it.endMs }.forEach { c -> LayerView(vm, c) }
                }
                if (safeArea) Box(Modifier.fillMaxSize().padding(maxWidth * .05f, maxHeight * .05f).border(1.dp, JColors.Cyan.copy(alpha = .7f)))
            }
        }
        Row(Modifier.fillMaxWidth().background(JColors.Navy2).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("%d:%02d.%02d / %d:%02d".format(vm.playheadMs / 60000, vm.playheadMs / 1000 % 60, vm.playheadMs % 1000 / 10, total / 60000, total / 1000 % 60), color = JColors.Text, fontSize = 12.sp)
            Row {
                IconButton({ seek(vm.playheadMs - 33) }) { Icon(Icons.Filled.SkipPrevious, null, tint = Color.White) }
                IconButton({ playing = !playing }) { Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = JColors.Cyan, modifier = Modifier.size(34.dp)) }
                IconButton({ seek(vm.playheadMs + 33) }) { Icon(Icons.Filled.SkipNext, null, tint = Color.White) }
            }
            Row {
                IconButton({ safeArea = !safeArea }) { Icon(Icons.Filled.GridOn, null, tint = if (safeArea) JColors.Cyan else JColors.Muted) }
                Box {
                    IconButton({ aspectMenu = true }) { Icon(Icons.Filled.Crop, null, tint = JColors.Text) }
                    DropdownMenu(aspectMenu, { aspectMenu = false }) {
                        listOf(16 to 9, 9 to 16, 1 to 1, 4 to 5, 21 to 9).forEach { (w, h) -> DropdownMenuItem({ Text("$w:$h") }, { vm.setAspect(w, h); aspectMenu = false }) }
                    }
                }
                IconButton({ fullscreen = !fullscreen }) { Icon(Icons.Filled.Fullscreen, null, tint = JColors.Text) }
            }
        }
    }

    @Composable fun Bottom(mod: Modifier) = Column(mod) {
        TimelineView(vm, p, dpPerSec, playing, ::seek, { dpPerSec = it }, Modifier.weight(1f))
        tool?.let { t -> Box(Modifier.fillMaxWidth().heightIn(max = 210.dp).background(JColors.Navy2).verticalScroll(rememberScrollState()).padding(10.dp)) {
            ToolPanel(t, vm, { media.launch(arrayOf("video/*", "image/*")) }, { media.launch(arrayOf("audio/*")) }, { assetDialog = true }, { overlayPicker.launch(arrayOf("image/*")) })
        } }
        LazyRow(Modifier.fillMaxWidth().background(JColors.Navy).padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            items(Tool.values().toList()) { t ->
                val on = tool == t
                Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { tool = if (on) null else t }.padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(13.dp))
                            .background(if (on) Brush.linearGradient(listOf(toolColor(t.ordinal), JColors.Blue)) else Brush.linearGradient(listOf(Color(0xFF14264F), Color(0xFF0E1B3D))))
                            .border(1.dp, toolColor(t.ordinal).copy(alpha = if (on) .9f else .35f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) { Icon(t.icon, null, tint = if (on) Color.White else toolColor(t.ordinal), modifier = Modifier.size(21.dp)) }
                    Text(tr(t.id, t.en), fontSize = 10.sp, color = if (on) toolColor(t.ordinal) else JColors.Text, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }

    Column(Modifier.screenBg().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ playing = false; vm.saveNow(); onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text(p.name, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f).clickable { renaming = true })
            IconButton({ vm.undo() }, enabled = vm.canUndo) { Icon(Icons.Filled.Undo, null, tint = if (vm.canUndo) Color.White else Color.Gray) }
            IconButton({ vm.redo() }, enabled = vm.canRedo) { Icon(Icons.Filled.Redo, null, tint = if (vm.canRedo) Color.White else Color.Gray) }
            IconButton({ vm.saveNow() }) { Icon(Icons.Filled.Save, null, tint = Color.White) }
            GradientButton(tr("Ekspor", "Export"), { playing = false; vm.saveNow(); onExport() }, Modifier.padding(end = 6.dp).height(40.dp))
        }
        if (landscape) Row(Modifier.weight(1f)) { PreviewArea(Modifier.weight(1f)); if (!fullscreen) Bottom(Modifier.weight(1.3f)) }
        else Column(Modifier.weight(1f)) {
            PreviewArea(Modifier.weight(if (fullscreen) 1f else .85f)); if (!fullscreen) Bottom(Modifier.weight(1.3f))
        }
    }
    if (renaming) {
        var n by remember { mutableStateOf(p.name) }
        AlertDialog({ renaming = false }, title = { Text(tr("Ganti nama project", "Rename project")) }, text = { OutlinedTextField(n, { n = it }, singleLine = true) },
            confirmButton = { TextButton({ vm.rename(n); renaming = false }) { Text("OK") } })
    }
    if (assetDialog) AssetPickerDialog({ assetDialog = false }) { uri -> vm.addMedia(listOf(Uri.parse(uri))); assetDialog = false }
}

@Composable
private fun BoxWithConstraintsScope.LayerView(vm: MainVM, c: Clip) {
    val ctx = LocalContext.current
    val rel = vm.playheadMs - c.startMs
    val kf = c.keyframes
    val sc = KeyframeEngine.value(kf["scale"], rel, c.scale)
    val hPx = with(LocalDensity.current) { maxHeight.toPx() }
    val common = Modifier.align(Alignment.Center)
        .offset(x = maxWidth / 2 * KeyframeEngine.value(kf["posX"], rel, c.posX), y = -(maxHeight / 2) * KeyframeEngine.value(kf["posY"], rel, c.posY))
        .pointerInput(c.id) { detectTapGestures { vm.selectedId = c.id } }
        .graphicsLayer { scaleX = sc; scaleY = sc; rotationZ = -KeyframeEngine.value(kf["rotation"], rel, c.rotation); alpha = KeyframeEngine.value(kf["opacity"], rel, c.opacity) }
        .then(if (vm.selectedId == c.id) Modifier.border(1.dp, JColors.Cyan) else Modifier)
    when (c.track) {
        TrackType.TEXT, TrackType.STICKER ->
            Text(c.text, color = Color(c.textColor), fontSize = with(LocalDensity.current) { (c.textSize * hPx / 1080f).toSp() },
                fontWeight = if (c.bold) FontWeight.Bold else FontWeight.Normal, fontStyle = if (c.italic) FontStyle.Italic else FontStyle.Normal,
                modifier = common)
        TrackType.SHAPE ->
            androidx.compose.foundation.Canvas(common.size(maxWidth * c.shapeW, maxHeight * c.shapeH)) { drawShapeLayer(c) }
        TrackType.OVERLAY -> {
            val bmp by produceState<Bitmap?>(null, c.uri) { value = ThumbCache.load(ctx, c.uri, true) }
            bmp?.let { b -> Image(b.asImageBitmap(), null, common.width(maxWidth * c.shapeW).aspectRatio(b.width / b.height.toFloat()), contentScale = ContentScale.FillBounds) }
        }
        else -> {}
    }
}

private fun DrawScope.drawShapeLayer(c: Clip) {
    val col = Color(c.textColor)
    val w = size.width; val h = size.height
    when (c.shape) {
        "circle" -> drawOval(col, Offset.Zero, size)
        "triangle" -> drawPath(Path().apply { moveTo(w / 2f, 0f); lineTo(w, h); lineTo(0f, h); close() }, col)
        "star" -> drawPath(Path().apply {
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) 1.0 else 0.45
                val a = -Math.PI / 2 + i * Math.PI / 5
                val x = (w / 2f + cos(a) * r * w / 2f).toFloat(); val y = (h / 2f + sin(a) * r * h / 2f).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }, col)
        else -> drawRoundRect(col, Offset.Zero, size, CornerRadius(c.corner * minOf(w, h) / 2f))
    }
}

@Composable
private fun AssetPickerDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var tab by remember { mutableStateOf("audio") }
    val list = Prefs.assets.filter { it.startsWith("$tab|") }.sortedByDescending { it in Prefs.favAssets }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Asset") },
        confirmButton = { TextButton(onDismiss) { Text(tr("Tutup", "Close")) } },
        text = {
            Column {
                Row { JChip("Audio", tab == "audio") { tab = "audio" }; JChip(tr("Gambar", "Images"), tab == "image") { tab = "image" } }
                if (list.isEmpty()) Text(tr("Belum ada asset. Impor lewat menu Asset di Beranda.", "No assets yet. Import them from Assets on Home."), color = JColors.Muted, fontSize = 12.sp)
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(list) { a ->
                        val parts = a.split("|", limit = 3)
                        Text((if (a in Prefs.favAssets) "★ " else "") + parts.getOrElse(2) { "?" }, color = JColors.Text, maxLines = 1,
                            modifier = Modifier.fillMaxWidth().clickable { onPick(parts.getOrElse(1) { "" }) }.padding(10.dp))
                    }
                }
            }
        })
}

// ============================ TIMELINE ============================
@Composable
private fun TimelineView(vm: MainVM, p: Project, dpPerSec: Float, playing: Boolean, seek: (Long) -> Unit, setZoom: (Float) -> Unit, modifier: Modifier) {
    val scroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val density = LocalDensity.current
    val total = TimelineOps.totalMs(p)
    // Compose gagal (crash) bila lebar layout > ~262k px: batasi zoom efektif & lebar konten.
    val spanMs = max(total + 6000, 12000)
    val maxDps = ((190_000f / density.density) / (spanMs / 1000f)).coerceAtLeast(5f)
    val dps = dpPerSec.coerceIn(minOf(15f, maxDps), maxDps)
    val dpPerMs = dps / 1000f
    fun x(ms: Long): Dp = (ms * dpPerMs).dp
    val contentW = x(spanMs)
    val bodyH = RULER_H + TRACK_H * TrackType.values().size
    LaunchedEffect(vm.playheadMs, playing) { if (playing) scroll.scrollTo(max(0, with(density) { x(vm.playheadMs).roundToPx() } - 250)) }

    Column(modifier.background(JColors.bg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Timeline", "Timeline"), color = JColors.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            IconButton({ setZoom((dpPerSec / 1.4f).coerceAtLeast(15f)) }, Modifier.size(28.dp)) { Icon(Icons.Filled.ZoomOut, null, tint = JColors.Text) }
            IconButton({ setZoom((dpPerSec * 1.4f).coerceAtMost(500f).coerceAtMost(maxDps)) }, Modifier.size(28.dp)) { Icon(Icons.Filled.ZoomIn, null, tint = JColors.Text) }
        }
        Row(Modifier.weight(1f).fillMaxWidth().verticalScroll(vScroll)) {
            Column(Modifier.width(34.dp)) {
                Spacer(Modifier.height(RULER_H))
                listOf(Icons.Filled.Movie, Icons.Filled.MusicNote, Icons.Filled.TextFields, Icons.Filled.EmojiEmotions, Icons.Filled.Category, Icons.Filled.Image).forEach {
                    Box(Modifier.height(TRACK_H).fillMaxWidth(), contentAlignment = Alignment.Center) { Icon(it, null, tint = JColors.Muted, modifier = Modifier.size(18.dp)) } }
            }
            Box(Modifier.weight(1f).height(bodyH).horizontalScroll(scroll)) {
                Column(Modifier.width(contentW)) {
                    // ruler: tap / drag untuk seek
                    Box(Modifier.fillMaxWidth().height(RULER_H).background(JColors.Navy2)
                        .pointerInput(dpPerSec) { detectTapGestures { o -> seek((o.x / density.density / dpPerMs).toLong()) } }
                        .pointerInput(dpPerSec) { detectHorizontalDragGestures { c, _ -> seek((c.position.x / density.density / dpPerMs).toLong()) } }) {
                        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                            val step = if (dpPerSec < 40) 5 else 1
                            val paint = android.graphics.Paint().apply { color = android.graphics.Color.LTGRAY; textSize = 22f }
                            var s = 0
                            while (s * 1000 * dpPerMs * density.density < size.width) {
                                val xx = s * 1000 * dpPerMs * density.density
                                drawLine(JColors.Muted, Offset(xx, size.height * .55f), Offset(xx, size.height), 1f)
                                drawContext.canvas.nativeCanvas.drawText("%d:%02d".format(s / 60, s % 60), xx + 4, size.height * .6f, paint)
                                s += step
                            }
                        }
                    }
                    TrackType.values().forEach { tt ->
                        Box(Modifier.fillMaxWidth().height(TRACK_H).padding(vertical = 3.dp).background(Color(0x14FFFFFF))
                            .pointerInput(dpPerSec) { detectTapGestures { o -> vm.selectedId = null; seek((o.x / density.density / dpPerMs).toLong()) } }) {
                            TimelineOps.clips(p, tt).forEach { c -> ClipBox(vm, c, dpPerMs, ::x) }
                        }
                    }
                }
                // playhead
                Box(Modifier.offset(x = x(vm.playheadMs)).width(2.dp).height(bodyH).background(Color.White))
            }
        }
    }
}

@Composable
private fun ClipBox(vm: MainVM, c: Clip, dpPerMs: Float, x: (Long) -> Dp) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val selected = vm.selectedId == c.id
    var dragMs by remember(c.id, c.startMs) { mutableFloatStateOf(0f) }
    val color = when (c.track) { TrackType.VIDEO -> Color(0xFF1D4ED8); TrackType.AUDIO -> Color(0xFF0E9AA7); TrackType.TEXT -> Color(0xFF5B6CFF); TrackType.STICKER -> Color(0xFF2563EB); TrackType.SHAPE -> Color(0xFF7C3AED); TrackType.OVERLAY -> Color(0xFF0891B2) }
    val thumb by produceState<Bitmap?>(null, c.uri, c.srcInMs) { if (c.track == TrackType.VIDEO || c.track == TrackType.OVERLAY) value = ThumbCache.load(ctx, c.uri, c.isImage, c.srcInMs) }

    Box(Modifier.offset(x = x(c.startMs) + (dragMs / density).dp).width(x(c.durMs).coerceAtLeast(6.dp)).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(color)
        .border(if (selected) 2.dp else 0.dp, if (selected) JColors.Cyan else Color.Transparent, RoundedCornerShape(8.dp))
        .pointerInput(c.id) { detectTapGestures { vm.selectedId = c.id } }
        .pointerInput(c.id, c.startMs) {
            detectDragGesturesAfterLongPress(
                onDragStart = { vm.selectedId = c.id },
                onDrag = { ch, d -> ch.consume(); dragMs += d.x },
                onDragEnd = { val ms = (dragMs / density / dpPerMs).toLong(); dragMs = 0f; vm.moveClip(c.id, c.startMs + ms) },
                onDragCancel = { dragMs = 0f })
        }) {
        thumb?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = .55f) }
        if (c.track == TrackType.AUDIO) {
            val wave = vm.waves[c.uri]
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val srcLen = (c.srcLenMs.takeIf { it > 0 } ?: c.srcOutMs).toFloat()
                wave?.let { w ->
                    val n = w.size
                    val fullW = size.width * (srcLen / c.speed) / c.durMs.toFloat()
                    val off = (c.srcInMs / srcLen) * fullW
                    for (i in 0 until n) {
                        val xx = i.toFloat() / n * fullW - off
                        if (xx in 0f..size.width) {
                            val h = w[i] * size.height * .9f
                            drawLine(Color.White.copy(alpha = .8f), Offset(xx, size.height / 2 - h / 2), Offset(xx, size.height / 2 + h / 2), 1.5f)
                        }
                    }
                }
                c.beats.forEach { b ->
                    val xx = ((b - c.srcInMs) / c.speed) * dpPerMs * density
                    if (xx in 0f..size.width) drawLine(Color(0xFFFFB020), Offset(xx, 0f), Offset(xx, size.height), 2f)
                }
            }
        }
        Text(c.name.ifEmpty { c.text }, color = Color.White, fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(start = 16.dp, top = 2.dp, end = 16.dp))
        // keyframe indicators
        c.keyframes.values.flatten().map { it.t }.distinct().forEach { t ->
            Box(Modifier.offset(x = x(t) - 3.dp, y = 28.dp).size(7.dp).rotate(45f).background(JColors.Cyan))
        }
        if (c.trOut != null) Box(Modifier.align(Alignment.CenterEnd).size(10.dp).clip(RoundedCornerShape(50)).background(Color(0xFFFFB020)))
        if (selected) {
            Box(Modifier.align(Alignment.CenterStart).width(16.dp).fillMaxHeight().background(JColors.Cyan.copy(alpha = .85f))
                .pointerInput(c.id) { detectHorizontalDragGestures { ch, d -> ch.consume(); vm.trimStart(c.id, (d / density / dpPerMs).toLong()) } })
            Box(Modifier.align(Alignment.CenterEnd).width(16.dp).fillMaxHeight().background(JColors.Cyan.copy(alpha = .85f))
                .pointerInput(c.id) { detectHorizontalDragGestures { ch, d -> ch.consume(); vm.trimEnd(c.id, (d / density / dpPerMs).toLong()) } })
        }
    }
}

// ============================ PANELS ============================
@Composable
private fun ToolPanel(tool: Tool, vm: MainVM, addVideo: () -> Unit, addAudio: () -> Unit, openAssets: () -> Unit, addOverlay: () -> Unit) {
    val c = vm.selected
    when (tool) {
        Tool.EDIT -> Column {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                SmallBtn(Icons.Filled.Add, tr("Media", "Media"), addVideo)
                SmallBtn(Icons.Filled.Folder, "Asset", openAssets)
                SmallBtn(Icons.Filled.ContentCut, "Split", { vm.split() }, c != null)
                SmallBtn(Icons.Filled.FirstPage, tr("Potong Kiri", "Trim Left"), { vm.trimToPlayhead(true) }, c != null)
                SmallBtn(Icons.Filled.LastPage, tr("Potong Kanan", "Trim Right"), { vm.trimToPlayhead(false) }, c != null)
                SmallBtn(Icons.Filled.ContentCopy, tr("Duplikat", "Duplicate"), { vm.duplicate() }, c != null)
                SmallBtn(Icons.Filled.Delete, tr("Hapus", "Delete"), { vm.delete() }, c != null)
                SmallBtn(Icons.Filled.Pause, "Freeze", { vm.freezeFrame() }, c != null)
                SmallBtn(Icons.Filled.Flip, "Flip", { vm.updateSel { it.copy(flipH = !it.flipH) } }, c != null)
                SmallBtn(Icons.Filled.RotateRight, "90°", { vm.updateSel { var r = it.rotation - 90f; if (r < -180f) r += 360f; it.copy(rotation = r) } }, c != null)
                SmallBtn(Icons.Filled.VolumeOff, if (c?.muted == true) "Unmute" else "Mute", { vm.updateSel { it.copy(muted = !it.muted) } }, c != null)
                SmallBtn(Icons.Filled.MusicNote, tr("Pisah Audio", "Detach Audio"), { vm.detachAudio() }, c != null && c.track == TrackType.VIDEO && !c.isImage)
            }
            if (c == null) Text(tr("Pilih klip di timeline", "Select a clip on the timeline"), color = JColors.Muted, fontSize = 12.sp)
            else {
                if (c.track != TrackType.AUDIO) {
                    PropSlider(vm, c, "scale", tr("Skala", "Scale"), .1f..3f); PropSlider(vm, c, "rotation", tr("Rotasi", "Rotate"), -180f..180f)
                    PropSlider(vm, c, "opacity", "Opacity", 0f..1f); PropSlider(vm, c, "posX", "Pos X", -1f..1f); PropSlider(vm, c, "posY", "Pos Y", -1f..1f)
                }
                if ((c.track == TrackType.VIDEO || c.track == TrackType.AUDIO) && !c.isImage)
                    LabeledSlider(tr("Kecepatan", "Speed"), c.speed, .25f..4f, { v -> vm.updateSel("speed") { it.copy(speed = v) } }) { "%.2fx".format(it) }
                if (c.track != TrackType.VIDEO && c.track != TrackType.AUDIO || c.isImage)
                    LabeledSlider(tr("Durasi", "Duration"), c.durMs / 1000f, .5f..30f, { v -> vm.updateSel("dur") { it.copy(srcOutMs = it.srcInMs + (v * 1000).toLong()) } }) { "%.1fs".format(it) }
            }
        }
        Tool.AUDIO -> Column {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                SmallBtn(Icons.Filled.Add, tr("Impor Audio", "Import Audio"), addAudio)
                SmallBtn(Icons.Filled.Folder, "Asset", openAssets)
                SmallBtn(Icons.Filled.MusicNote, tr("Pisah Audio", "Detach Audio"), { vm.detachAudio() }, c != null && c.track == TrackType.VIDEO && !c.isImage)
                SmallBtn(Icons.Filled.GraphicEq, tr("Potong di Beat", "Cut on Beats"), { vm.cutOnBeats() }, c?.track == TrackType.AUDIO)
            }
            if (c != null && (c.track == TrackType.AUDIO || (c.track == TrackType.VIDEO && !c.isImage))) {
                LabeledSlider("Volume", c.volume, 0f..2f, { v -> vm.updateSel("vol") { it.copy(volume = v) } })
                LabeledSlider("Pitch", c.pitch, .5f..2f, { v -> vm.updateSel("pitch") { it.copy(pitch = v) } }) { "%.2fx".format(it) }
                if (c.track == TrackType.AUDIO) {
                    LabeledSlider("Fade in", c.fadeInMs / 1000f, 0f..5f, { v -> vm.updateSel("fi") { it.copy(fadeInMs = (v * 1000).toLong()) } }) { "%.1fs".format(it) }
                    LabeledSlider("Fade out", c.fadeOutMs / 1000f, 0f..5f, { v -> vm.updateSel("fo") { it.copy(fadeOutMs = (v * 1000).toLong()) } }) { "%.1fs".format(it) }
                    LabeledSlider(tr("Kecepatan", "Speed"), c.speed, .5f..2f, { v -> vm.updateSel("aspd") { it.copy(speed = v) } }) { "%.2fx".format(it) }
                    Text(tr("Beat terdeteksi: ", "Beats detected: ") + c.beats.size, color = JColors.Muted, fontSize = 12.sp)
                }
            } else Text(tr("Pilih klip audio/video", "Select an audio/video clip"), color = JColors.Muted, fontSize = 12.sp)
        }
        Tool.TEXT -> {
            val tc = c?.takeIf { it.track == TrackType.TEXT }
            var txt by remember(c?.id) { mutableStateOf(tc?.text ?: "") }
            val colors = listOf(0xFFFFFFFF, 0xFF22D3EE, 0xFF3B82F6, 0xFFFBBF24, 0xFFFF5A5A, 0xFF000000).map { it.toInt() }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(txt, { v -> txt = v; if (tc != null) vm.updateSel("txt") { cl -> cl.copy(text = v, name = v) } }, Modifier.weight(1f), singleLine = true, placeholder = { Text(tr("Ketik teks…", "Type text…")) })
                    SmallBtn(Icons.Filled.Add, tr("Tambah", "Add"), { if (txt.isNotBlank()) vm.addText(txt) })
                }
                if (tc != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        colors.forEach { col -> Box(Modifier.padding(4.dp).size(26.dp).clip(RoundedCornerShape(50)).background(Color(col)).border(1.dp, Color.White, RoundedCornerShape(50)).clickable { vm.updateSel { it.copy(textColor = col) } }) }
                        JChip("B", tc.bold) { vm.updateSel { it.copy(bold = !it.bold) } }; JChip("I", tc.italic) { vm.updateSel { it.copy(italic = !it.italic) } }
                    }
                    LabeledSlider(tr("Ukuran", "Size"), tc.textSize, 20f..240f, { v -> vm.updateSel("tsz") { it.copy(textSize = v) } }) { "%.0f".format(it) }
                    Row { JChip(tr("Animasi: Fade", "Anim: Fade"), false) { animText(vm, tc, "fade") }; JChip("Pop", false) { animText(vm, tc, "pop") }; JChip("Slide", false) { animText(vm, tc, "slide") } }
                }
            }
        }
        Tool.STICKER -> {
            val emos = EMOJIS.sortedByDescending { ("emoji|" + it) in Prefs.favAssets }
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth()) {
                emos.forEach { e -> Text(e, fontSize = 28.sp, modifier = Modifier.padding(6.dp).clickable { vm.addSticker(e) }) }
            }
        }
        Tool.LAYER -> {
            val sc = c?.takeIf { it.track == TrackType.SHAPE }
            val oc = c?.takeIf { it.track == TrackType.OVERLAY }
            val cols = listOf(0xFFFFFFFF, 0xFF22D3EE, 0xFF3B82F6, 0xFFFBBF24, 0xFFFF5A5A, 0xFF22C55E, 0xFFA855F7, 0xFF000000).map { it.toInt() }
            Column {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    SmallBtn(Icons.Filled.CropSquare, tr("Kotak", "Rectangle"), { vm.addShape("rect") })
                    SmallBtn(Icons.Filled.RadioButtonUnchecked, tr("Lingkaran", "Circle"), { vm.addShape("circle") })
                    SmallBtn(Icons.Filled.ChangeHistory, tr("Segitiga", "Triangle"), { vm.addShape("triangle") })
                    SmallBtn(Icons.Filled.Star, tr("Bintang", "Star"), { vm.addShape("star") })
                    SmallBtn(Icons.Filled.Image, tr("Gambar", "Image"), addOverlay)
                }
                if (sc != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        cols.forEach { col -> Box(Modifier.padding(4.dp).size(26.dp).clip(RoundedCornerShape(50)).background(Color(col)).border(1.dp, Color.White, RoundedCornerShape(50)).clickable { vm.updateSel { it.copy(textColor = col) } }) }
                    }
                    LabeledSlider(tr("Lebar", "Width"), sc.shapeW, .05f..1f, { v -> vm.updateSel("sw") { it.copy(shapeW = v) } })
                    LabeledSlider(tr("Tinggi", "Height"), sc.shapeH, .05f..1f, { v -> vm.updateSel("sh") { it.copy(shapeH = v) } })
                    if (sc.shape == "rect") LabeledSlider(tr("Sudut", "Corner"), sc.corner, 0f..1f, { v -> vm.updateSel("sr") { it.copy(corner = v) } })
                } else if (oc != null) {
                    LabeledSlider(tr("Lebar", "Width"), oc.shapeW, .05f..1f, { v -> vm.updateSel("ow") { it.copy(shapeW = v, shapeH = v) } })
                } else Text(tr("Tambah shape atau gambar overlay; atur posisi/skala/rotasi/opacity di tab Edit & Keyframe, atau cubit/geser langsung di preview.", "Add a shape or image overlay; adjust position/scale/rotation/opacity in Edit & Keyframe, or pinch/drag directly in the preview."), color = JColors.Muted, fontSize = 12.sp)
            }
        }
        Tool.FX -> {
            var cat by remember { mutableStateOf("Semua") }
            Column {
                if (c == null || c.track != TrackType.VIDEO) Text(tr("Pilih klip video untuk menerapkan efek", "Select a video clip to apply effects"), color = JColors.Muted, fontSize = 12.sp)
                LazyRow(Modifier.padding(bottom = 6.dp)) { items(listOf("Semua", "★") + FxCatalog.categories) { k -> IconChip(catIcon(k), k, k == cat) { cat = k } } }
                LazyRow { items(FxCatalog.all.filter { cat == "Semua" || (cat == "★" && it.type in Prefs.favFx) || it.category == cat }) { f ->
                    val fav = f.type in Prefs.favFx
                    FxCard("fx", f.type, tr(f.id, f.en), false, fav, { Prefs.favFx = if (fav) Prefs.favFx - f.type else Prefs.favFx + f.type; Prefs.save() }) { vm.addFx(f.type) }
                } }
                if (c != null) c.effects.forEach { fx ->
                    val def = FxCatalog.all.firstOrNull { it.type == fx.type }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        FxThumb("fx", fx.type, Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) { PropSlider(vm, c, "fx:" + fx.id, def?.let { tr(it.id, it.en) } ?: fx.type, 0f..1f) }
                        IconButton({ vm.removeFx(fx.id) }) { Icon(Icons.Filled.Close, null, tint = JColors.Muted) }
                    }
                }
            }
        }
        Tool.FILTER -> if (c == null || c.track != TrackType.VIDEO) Text(tr("Pilih klip video", "Select a video clip"), color = JColors.Muted, fontSize = 12.sp) else Column {
            LabeledSlider(tr("Kecerahan", "Brightness"), c.brightness, -1f..1f, { v -> vm.updateSel("br") { it.copy(brightness = v) } })
            LabeledSlider(tr("Kontras", "Contrast"), c.contrast, -1f..1f, { v -> vm.updateSel("co") { it.copy(contrast = v) } })
            LabeledSlider(tr("Saturasi", "Saturation"), c.saturation, -1f..1f, { v -> vm.updateSel("sa") { it.copy(saturation = v) } })
            Row { JChip("Reset", false) { vm.updateSel { it.copy(brightness = 0f, contrast = 0f, saturation = 0f) } }
                JChip("Cinematic", false) { vm.updateSel { it.copy(brightness = -.05f, contrast = .25f, saturation = -.1f) } }
                JChip("Vivid", false) { vm.updateSel { it.copy(brightness = .05f, contrast = .15f, saturation = .5f) } }
                JChip("B&W", false) { vm.updateSel { it.copy(saturation = -1f) } } }
        }
        Tool.KEY -> KeyframePanel(vm, c)
        Tool.TRANS -> {
            var type by remember { mutableStateOf("fade") }; var dur by remember { mutableFloatStateOf(.5f) }; var inten by remember { mutableFloatStateOf(1f) }
            Column {
                Text(tr("Transisi antara klip terpilih dan klip berikutnya", "Transition between selected clip and the next"), color = JColors.Muted, fontSize = 12.sp)
                LazyRow { items(FxCatalog.transitions) { t -> FxCard("tr", t, t.replaceFirstChar { ch -> ch.uppercase() }, t == type) { type = t } } }
                LabeledSlider(tr("Durasi", "Duration"), dur, .1f..2f, { dur = it }) { "%.1fs".format(it) }
                LabeledSlider(tr("Intensitas", "Intensity"), inten, .2f..1f, { inten = it })
                Row { JChip(tr("Terapkan", "Apply"), true) { vm.setTransition(type, (dur * 1000).toLong(), inten) }; JChip(tr("Hapus", "Remove"), false) { vm.setTransition(null, 0, 0f) } }
            }
        }
    }
}

private fun animText(vm: MainVM, c: Clip, kind: String) {
    val d = minOf(c.durMs, 600L)
    val kf: Map<String, List<Keyframe>> = when (kind) {
        "pop" -> mapOf("scale" to listOf(Keyframe(0, .2f, Easing.EASE_OUT), Keyframe(d, 1.15f, Easing.EASE_IN_OUT), Keyframe(d + 150, 1f)))
        "slide" -> mapOf("posX" to listOf(Keyframe(0, -1.2f, Easing.EASE_OUT), Keyframe(d, c.posX)))
        else -> mapOf("opacity" to listOf(Keyframe(0, 0f), Keyframe(d, 1f, Easing.EASE_OUT)))
    }
    vm.update(c.id) { it.copy(keyframes = it.keyframes + kf) }
}

/** Slider properti yang sadar-keyframe (jika sudah ada keyframe, mengubah nilai = sisipkan keyframe di playhead). */
@Composable
private fun PropSlider(vm: MainVM, c: Clip, key: String, label: String, range: ClosedFloatingPointRange<Float>) {
    val keyed = !c.keyframes[key].isNullOrEmpty()
    LabeledSlider((if (keyed) "◆ " else "") + label, vm.current(c, key), range, { vm.setProp(c, key, it) })
}

@Composable
private fun KeyframePanel(vm: MainVM, c: Clip?) {
    if (c == null) { Text(tr("Pilih klip", "Select a clip"), color = JColors.Muted, fontSize = 12.sp); return }
    val base = listOf("posX" to "Pos X", "posY" to "Pos Y", "scale" to tr("Skala", "Scale"), "rotation" to tr("Rotasi", "Rotation"), "opacity" to "Opacity")
    val props = base + c.effects.map { ("fx:" + it.id) to (FxCatalog.all.firstOrNull { d -> d.type == it.type }?.en ?: it.type) }
    var key by remember(c.id) { mutableStateOf("scale") }
    var easing by remember { mutableStateOf(Easing.EASE_IN_OUT) }
    var bz by remember { mutableStateOf(listOf(.25f, .1f, .25f, 1f)) }
    if (props.none { it.first == key }) key = "scale"
    val range = when { key == "scale" -> .1f..3f; key == "rotation" -> -180f..180f; key.startsWith("pos") -> -1f..1f; else -> 0f..1f }
    Column {
        LazyRow { items(props) { (k, l) -> JChip(l, k == key) { key = k } } }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            SmallBtn(Icons.Filled.Diamond, tr("Tambah", "Add"), { vm.addKeyframe(c, key, easing, bz) })
            SmallBtn(Icons.Filled.Delete, tr("Hapus", "Delete"), { vm.deleteKeyframe(c, key) })
            SmallBtn(Icons.Filled.ContentCopy, tr("Salin", "Copy"), { vm.copyKeyframes(c, key) })
            SmallBtn(Icons.Filled.ContentPaste, tr("Tempel", "Paste"), { vm.pasteKeyframes(c, key) })
        }
        LazyRow { items(Easing.values().toList()) { e -> JChip(e.name.lowercase().replace('_', ' '), e == easing) { easing = e; vm.setEasing(c, key, e, bz) } } }
        if (easing == Easing.BEZIER) {
            LabeledSlider("x1", bz[0], 0f..1f, { v -> bz = bz.toMutableList().also { l -> l[0] = v }; vm.setEasing(c, key, easing, bz) })
            LabeledSlider("y1", bz[1], -.5f..1.5f, { v -> bz = bz.toMutableList().also { l -> l[1] = v }; vm.setEasing(c, key, easing, bz) })
            LabeledSlider("x2", bz[2], 0f..1f, { v -> bz = bz.toMutableList().also { l -> l[2] = v }; vm.setEasing(c, key, easing, bz) })
            LabeledSlider("y2", bz[3], -.5f..1.5f, { v -> bz = bz.toMutableList().also { l -> l[3] = v }; vm.setEasing(c, key, easing, bz) })
        }
        LabeledSlider(tr("Nilai", "Value"), vm.current(c, key), range, { vm.setProp(c, key, it) })
        // Graph editor
        val kfs = c.keyframes[key]
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF071230))
            .pointerInput(c.id, key) {
                // Drag titik keyframe: geser horizontal = waktu, vertikal = nilai
                var curT: Long? = null
                detectDragGestures(
                    onDragStart = { o ->
                        val cl = vm.project?.let { pr -> TimelineOps.find(pr, c.id) }
                        val d = (cl?.durMs ?: 1L).toFloat().coerceAtLeast(1f)
                        curT = cl?.keyframes?.get(key)?.minByOrNull { k -> abs(size.width * k.t / d - o.x) }
                            ?.takeIf { k -> abs(size.width * k.t / d - o.x) < 48f }?.t
                    },
                    onDragEnd = { curT = null }, onDragCancel = { curT = null }
                ) { ch, _ ->
                    val t0 = curT
                    val cl = vm.project?.let { pr -> TimelineOps.find(pr, c.id) }
                    if (t0 != null && cl != null) {
                        ch.consume()
                        val nt = (ch.position.x / size.width * cl.durMs).toLong().coerceIn(0L, cl.durMs)
                        val nv = (range.endInclusive - (ch.position.y / size.height) * (range.endInclusive - range.start)).coerceIn(range.start, range.endInclusive)
                        vm.moveKeyframe(c.id, key, t0, nt, nv); curT = nt
                    }
                }
            }) {
            val dur = c.durMs.toFloat().coerceAtLeast(1f)
            val path = Path()
            val lo = range.start; val hi = range.endInclusive
            for (i in 0..120) {
                val t = (dur * i / 120).toLong()
                val v = KeyframeEngine.value(kfs, t, vm.baseValue(c, key))
                val xx = size.width * i / 120f; val yy = size.height * (1 - ((v - lo) / (hi - lo)).coerceIn(0f, 1f))
                if (i == 0) path.moveTo(xx, yy) else path.lineTo(xx, yy)
            }
            drawPath(path, JColors.Cyan, style = Stroke(3f))
            kfs?.forEach { k -> val xx = size.width * k.t / dur; val yy = size.height * (1 - ((k.v - lo) / (hi - lo)).coerceIn(0f, 1f))
                drawCircle(Color.White, 7f, Offset(xx, yy)) }
            val px = size.width * ((vm.playheadMs - c.startMs) / dur).coerceIn(0f, 1f)
            drawLine(Color.White.copy(alpha = .6f), Offset(px, 0f), Offset(px, size.height), 2f)
        }
    }
}
