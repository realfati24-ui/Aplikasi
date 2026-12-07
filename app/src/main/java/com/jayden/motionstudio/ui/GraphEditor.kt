package com.jayden.motionstudio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.motionstudio.animation.CurvePresets
import com.jayden.motionstudio.animation.Easing
import com.jayden.motionstudio.scene.AnimatedFloat
import com.jayden.motionstudio.scene.InterpKind
import com.jayden.motionstudio.scene.Keyframe
import kotlin.math.max
import kotlin.math.min

/**
 * Graph editor ala Alight Motion. Dua bagian:
 * 1) Pratinjau nilai-terhadap-waktu seluruh properti (titik = keyframe, garis cyan = playhead).
 * 2) Editor kurva segmen: pilih keyframe, seret dua handle bezier; atau pilih dari 48 preset easing / Linear / Hold.
 * Kurva menempel di keyframe awal segmen.
 */
@Composable
fun GraphEditor(state: StudioState, prop: AnimatedFloat, propName: String) {
    val ctx = LocalContext.current
    val v = state.version
    val curves = remember { runCatching { CurvePresets.all(ctx) }.getOrDefault(emptyList()) }
    var sel by remember(prop) { mutableIntStateOf(0) }
    val keys = prop.keys
    if (keys.size < 2) {
        Text("$propName: butuh minimal 2 keyframe untuk mengedit kurva. Tambahkan keyframe (tombol berlian di tab Properti) di dua waktu berbeda.",
            color = JColors.Silver, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
        return
    }
    val i = sel.coerceIn(0, keys.size - 2)
    val k = keys[i]

    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$propName, segmen ${i + 1}/${keys.size - 1}  (${fmt(k.timeMs)} -> ${fmt(keys[i + 1].timeMs)})", color = JColors.Cyan, fontSize = 12.sp)

        // ---- pratinjau nilai vs waktu
        Canvas(Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(8.dp)).background(JColors.Card)) {
            val t0 = keys.first().timeMs.toFloat(); val t1 = max(keys.last().timeMs.toFloat(), t0 + 1f)
            var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE
            val N = 120
            val samples = FloatArray(N + 1) { n -> prop.valueAt((t0 + (t1 - t0) * n / N).toLong()).also { lo = min(lo, it); hi = max(hi, it) } }
            if (hi - lo < 1e-4f) { hi = lo + 1f }
            val pad = 10f
            fun px(t: Float) = pad + (t - t0) / (t1 - t0) * (size.width - 2 * pad)
            fun py(vv: Float) = size.height - pad - (vv - lo) / (hi - lo) * (size.height - 2 * pad)
            val path = Path()
            samples.forEachIndexed { n, vv -> val x = px(t0 + (t1 - t0) * n / N); val y = py(vv); if (n == 0) path.moveTo(x, y) else path.lineTo(x, y) }
            drawPath(path, JColors.Blue, style = Stroke(3f))
            keys.forEachIndexed { n, kk -> drawCircle(if (n == i) JColors.Key else JColors.White, if (n == i) 9f else 6f, Offset(px(kk.timeMs.toFloat()), py(kk.value))) }
            val tp = state.timeMs.toFloat().coerceIn(t0, t1)
            drawLine(JColors.Cyan, Offset(px(tp), 0f), Offset(px(tp), size.height), 2f)
            if (v < 0) return@Canvas
        }

        // ---- pilih segmen
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = { sel = (i - 1).coerceAtLeast(0) }) { Text("< Sebelumnya", fontSize = 11.sp) }
            TextButton(onClick = { sel = (i + 1).coerceAtMost(keys.size - 2) }) { Text("Berikutnya >", fontSize = 11.sp) }
            TextButton(onClick = { state.seek(k.timeMs) }) { Text("Ke keyframe", fontSize = 11.sp) }
        }

        // ---- editor kurva segmen
        val editable = k.kind == InterpKind.BEZIER
        Canvas(
            Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(8.dp)).background(JColors.Card)
                .pointerInput(prop, i, k.kind) {
                    if (!editable) return@pointerInput
                    var which = 0; var started = false
                    detectDragGestures(
                        onDragStart = { o ->
                            val pad = 24f * density; val w = size.width - 2 * pad; val h = size.height - 2 * pad
                            val cur = prop.keys[i]
                            val h1 = Offset(pad + cur.x1 * w, size.height - pad - cur.y1 * h)
                            val h2 = Offset(pad + cur.x2 * w, size.height - pad - cur.y2 * h)
                            which = if ((o - h1).getDistance() <= (o - h2).getDistance()) 1 else 2
                            started = false
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            if (!started) { state.checkpoint(); started = true }
                            val pad = 24f * density; val w = size.width - 2 * pad; val h = size.height - 2 * pad
                            val nx = ((change.position.x - pad) / w).coerceIn(0f, 1f)      // x wajib 0..1 (kurva harus fungsi waktu)
                            val ny = ((size.height - pad - change.position.y) / h).coerceIn(-0.5f, 1.5f)   // y boleh overshoot
                            val cur = prop.keys[i]
                            prop.updateKey(i, if (which == 1) cur.copy(x1 = nx, y1 = ny) else cur.copy(x2 = nx, y2 = ny))
                            state.touch()
                        }
                    )
                }
        ) {
            val pad = 24f * density; val w = size.width - 2 * pad; val h = size.height - 2 * pad
            fun X(x: Float) = pad + x * w
            fun Y(y: Float) = size.height - pad - y * h
            drawRect(JColors.Silver.copy(alpha = 0.25f), Offset(X(0f), Y(1f)), androidx.compose.ui.geometry.Size(w, h), style = Stroke(1f))
            drawLine(JColors.Silver.copy(alpha = 0.25f), Offset(X(0f), Y(0f)), Offset(X(1f), Y(1f)), 1f)
            val path = Path()
            val N = 80
            for (n in 0..N) {
                val t = n / N.toFloat()
                val e = when (k.kind) { InterpKind.LINEAR -> t; InterpKind.HOLD -> if (n == N) 1f else 0f; InterpKind.BEZIER -> Easing.cubicBezier(k.x1, k.y1, k.x2, k.y2, t) }
                if (n == 0) path.moveTo(X(t), Y(e)) else path.lineTo(X(t), Y(e))
            }
            drawPath(path, JColors.Cyan, style = Stroke(4f))
            if (editable) {
                drawLine(JColors.Key, Offset(X(0f), Y(0f)), Offset(X(k.x1), Y(k.y1)), 2f)
                drawLine(JColors.Key, Offset(X(1f), Y(1f)), Offset(X(k.x2), Y(k.y2)), 2f)
                drawCircle(JColors.Key, 14f, Offset(X(k.x1), Y(k.y1))); drawCircle(JColors.Key, 14f, Offset(X(k.x2), Y(k.y2)))
            }
            if (v < 0) return@Canvas
        }
        Text(if (editable) "Seret dua titik kuning. Overshoot: geser titik di atas/bawah kotak." else "Segmen ${k.kind.name}: pilih \"Kurva\" untuk mengedit.",
            color = JColors.Silver, fontSize = 11.sp)

        // ---- jenis + preset
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(InterpKind.LINEAR to "Linear", InterpKind.HOLD to "Hold", InterpKind.BEZIER to "Kurva").forEach { (kind, label) ->
                Text(label, color = JColors.White, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp))
                    .background(if (k.kind == kind) JColors.Blue else JColors.Card)
                    .clickable { state.checkpoint(); prop.updateKey(i, k.copy(kind = kind)); state.touch() }
                    .padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(curves, key = { it.id }) { c ->
                Text(c.name, color = JColors.White, fontSize = 11.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(JColors.Card)
                    .clickable { state.checkpoint(); prop.updateKey(i, k.copy(kind = InterpKind.BEZIER, x1 = c.x1, y1 = c.y1, x2 = c.x2, y2 = c.y2)); state.touch() }
                    .padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
    }
}
