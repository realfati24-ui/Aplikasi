package com.jayden.motionstudio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.jayden.motionstudio.scene.Layer
import kotlin.math.abs
import kotlin.math.max

private enum class Drag { NONE, SEEK, MOVE, TRIM_L, TRIM_R, PAN }

/**
 * Timeline multi-layer. Koordinat memakai viewport (tanpa scroll bawaan), jadi tidak ada jitter saat menggeser:
 * x = (waktu - scrollMs) * pxPerMs. Seret pada ruler = seek, badan klip = geser, tepi klip = trim, area kosong = pan.
 * Berlian kuning = keyframe layer terpilih. Pinch tidak dipakai; zoom lewat tombol +/- di luar komponen ini.
 */
@Composable
fun TimelineView(state: StudioState, pxPerMs: Float, scrollMs: Long, onScroll: (Long) -> Unit) {
    val rowH = 38f; val rulerH = 28f; val edge = 22f
    var topRow by remember { mutableFloatStateOf(0f) }
    val v = state.version                    // baca agar recompose saat berubah
    var viewW by remember { mutableFloatStateOf(0f) }
    // ikuti playhead saat playback: jika keluar dari layar kanan, geser tampilan
    androidx.compose.runtime.LaunchedEffect(state.timeMs, state.playing) {
        if (state.playing && viewW > 0f && (state.timeMs - scrollMs) * pxPerMs > viewW - 20f) onScroll(state.timeMs)
    }
    val p = state.project
    val rows = p.layers.size
    val visibleRows = 4

    fun xOf(t: Long) = (t - scrollMs) * pxPerMs
    fun tOf(x: Float) = (x / pxPerMs + scrollMs).toLong()

    val dens = androidx.compose.ui.platform.LocalDensity.current.density
    Canvas(
        Modifier.fillMaxWidth().height((rulerH + rowH * visibleRows + 6f).dp)
            .onSizeChanged { viewW = it.width / dens }
            .pointerInput(p, pxPerMs, scrollMs) {
                detectTapGestures { o ->
                    val d = density
                    val x = o.x / d; val y = o.y / d
                    if (y < rulerH) state.seek(p.snapToFrame(tOf(x)))
                    else {
                        val row = ((y - rulerH + topRow) / rowH).toInt()
                        val layer = p.layers.asReversed().getOrNull(row)      // layer teratas di baris pertama
                        if (layer != null) state.selectedId = layer.id
                    }
                }
            }
            .pointerInput(p, pxPerMs, scrollMs) {
                var kind = Drag.NONE; var target: Layer? = null; var grabOffset = 0L; var started = false
                detectDragGestures(
                    onDragStart = { o ->
                        val d = density; val x = o.x / d; val y = o.y / d
                        started = false; target = null
                        if (y < rulerH) { kind = Drag.SEEK; state.seek(p.snapToFrame(tOf(x))) }
                        else {
                            val row = ((y - rulerH + topRow) / rowH).toInt()
                            val l = p.layers.asReversed().getOrNull(row)
                            if (l != null && !l.locked && x >= xOf(l.startMs) - 6 && x <= xOf(l.endMs) + 6) {
                                target = l; state.selectedId = l.id
                                kind = when {
                                    x <= xOf(l.startMs) + edge -> Drag.TRIM_L
                                    x >= xOf(l.endMs) - edge -> Drag.TRIM_R
                                    else -> Drag.MOVE
                                }
                                grabOffset = tOf(x) - l.startMs
                            } else kind = Drag.PAN
                        }
                    },
                    onDrag = { change, amt ->
                        change.consume()
                        val d = density; val x = change.position.x / d
                        val t = p.snapToFrame(tOf(x))
                        when (kind) {
                            Drag.SEEK -> state.seek(t)
                            Drag.MOVE -> target?.let { l ->
                                if (!started) { state.checkpoint(); started = true }
                                l.moveTo(p.snapToFrame(tOf(x) - grabOffset)); if (l.endMs > p.durationMs) p.durationMs = l.endMs; state.touch()
                            }
                            Drag.TRIM_L -> target?.let { l -> if (!started) { state.checkpoint(); started = true }; l.trimStart(t); state.touch() }
                            Drag.TRIM_R -> target?.let { l ->
                                if (!started) { state.checkpoint(); started = true }
                                l.trimEnd(t); if (l.endMs > p.durationMs) p.durationMs = l.endMs; state.touch()
                            }
                            Drag.PAN -> {
                                onScroll(max(0L, scrollMs - (amt.x / d / pxPerMs).toLong()))
                                val maxTop = max(0f, rows * rowH - rowH * visibleRows)
                                topRow = (topRow - amt.y / d).coerceIn(0f, maxTop)
                            }
                            Drag.NONE -> Unit
                        }
                    },
                    onDragEnd = { kind = Drag.NONE; target = null }, onDragCancel = { kind = Drag.NONE; target = null }
                )
            }
    ) {
        val d = density
        val w = size.width / d
        drawRect(JColors.Surface, size = size)
        // ---- baris layer
        val sel = state.selectedId
        p.layers.asReversed().forEachIndexed { i, l ->
            val top = (rulerH + i * rowH - topRow)
            if (top + rowH < rulerH || top > rulerH + rowH * visibleRows) return@forEachIndexed
            val x0 = xOf(l.startMs); val x1 = xOf(l.endMs)
            val color = when (l.type.name) { "IMAGE" -> Color(0xFF168CFF); "TEXT" -> Color(0xFF7C5CFF); "SHAPE" -> Color(0xFF22C7A9); else -> Color(0xFFFF8A3D) }
            drawRect(if (l.id == sel) Color(0x22FFFFFF) else Color(0x08FFFFFF), Offset(0f, top * d), Size(size.width, rowH * d))
            drawRoundRectDp(d, x0, top + 4f, (x1 - x0), rowH - 8f, color.copy(alpha = if (l.visible) (if (l.id == sel) 1f else 0.7f) else 0.25f))
            if (l.id == sel) {                      // pegangan trim
                drawRect(Color.White, Offset((x0) * d, (top + 8f) * d), Size(3f * d, (rowH - 16f) * d))
                drawRect(Color.White, Offset((x1 - 3f) * d, (top + 8f) * d), Size(3f * d, (rowH - 16f) * d))
            }
            drawLabel(d, (if (l.locked) "[kunci] " else "") + l.name, max(x0, 0f) + 8f, top + rowH / 2f + 4f, Color.White, 12f)
            // keyframe layer terpilih
            if (l.id == sel) {
                val times = HashSet<Long>()
                l.properties().forEach { (_, a) -> a.keys.forEach { times.add(it.timeMs) } }
                l.effects.forEach { e -> e.intensity.keys.forEach { times.add(it.timeMs) } }
                times.forEach { t -> diamond(d, xOf(t), top + rowH - 8f, 5f, JColors.Key) }
            }
        }
        // ---- ruler
        drawRect(JColors.Bg, size = Size(size.width, rulerH * d))
        val stepMs = niceStep(60f / pxPerMs)
        var t = (scrollMs / stepMs) * stepMs
        while (xOf(t) < w) {
            val x = xOf(t)
            if (x >= 0f) {
                drawRect(JColors.Silver, Offset(x * d, (rulerH - 8f) * d), Size(1f * d, 8f * d))
                drawLabel(d, fmt(t), x + 3f, rulerH - 12f, JColors.Silver, 10f)
            }
            t += stepMs
        }
        // ---- akhir proyek + playhead
        val xe = xOf(p.durationMs)
        drawRect(JColors.Danger.copy(alpha = 0.6f), Offset(xe * d, rulerH * d), Size(2f * d, size.height - rulerH * d))
        val xp = xOf(state.timeMs)
        drawRect(JColors.Cyan, Offset(xp * d - d, 0f), Size(2f * d, size.height))
        val tri = Path().apply { moveTo((xp - 6f) * d, 0f); lineTo((xp + 6f) * d, 0f); lineTo(xp * d, 10f * d); close() }
        drawPath(tri, JColors.Cyan)
        val label = fmt(state.timeMs)
        val pw = 64f; val px0 = (xp - pw / 2f).coerceIn(0f, w - pw)
        drawRoundRect(Color(0xFF3A0B17), Offset(px0 * d, (rulerH + 2f) * d), Size(pw * d, 18f * d), androidx.compose.ui.geometry.CornerRadius(9f * d))
        drawLabel(d, label, px0 + 8f, rulerH + 15f, JColors.White, 11f)
        if (v < 0) return@Canvas   // memaksa lambda menangkap version supaya redraw saat state berubah
    }
}

private fun niceStep(minMs: Float): Long {
    val steps = longArrayOf(100, 200, 500, 1000, 2000, 5000, 10000, 30000, 60000, 300000)
    return steps.firstOrNull { it >= minMs } ?: steps.last()
}

fun fmt(ms: Long): String {
    val s = ms / 1000; val f = (ms % 1000) / 10
    return if (s >= 60) "%d:%02d.%02d".format(s / 60, s % 60, f) else "%d.%02d".format(s, f)
}

private fun DrawScope.drawRoundRectDp(d: Float, x: Float, y: Float, w: Float, h: Float, c: Color) =
    drawRoundRect(c, Offset(x * d, y * d), Size(max(w, 2f) * d, h * d), androidx.compose.ui.geometry.CornerRadius(6f * d))

private fun DrawScope.diamond(d: Float, cx: Float, cy: Float, r: Float, c: Color) {
    val path = Path().apply { moveTo(cx * d, (cy - r) * d); lineTo((cx + r) * d, cy * d); lineTo(cx * d, (cy + r) * d); lineTo((cx - r) * d, cy * d); close() }
    drawPath(path, c)
}

private fun DrawScope.drawLabel(d: Float, text: String, x: Float, y: Float, c: Color, sizeDp: Float) {
    drawIntoCanvas {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb((c.alpha * 255).toInt(), (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
            textSize = sizeDp * d
        }
        it.nativeCanvas.drawText(text, x * d, y * d, paint)
    }
}
