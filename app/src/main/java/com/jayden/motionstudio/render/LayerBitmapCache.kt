package com.jayden.motionstudio.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.jayden.motionstudio.engine.ImageLoader
import com.jayden.motionstudio.scene.Layer
import com.jayden.motionstudio.scene.LayerType
import com.jayden.motionstudio.scene.ShapeKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Menyediakan bitmap (SUDAH di-flip vertikal untuk GL) tiap layer.
 * Gambar di-decode async (tidak pernah di GL thread); teks/bentuk/stiker di-rasterisasi sinkron (cepat) lalu di-cache.
 * Kunci cache = id layer + hash isi, jadi mengubah teks/warna/bentuk otomatis membuat bitmap baru.
 */
class LayerBitmapCache(private val ctx: Context, private val scope: CoroutineScope, private val onReady: () -> Unit, private val onError: (String) -> Unit) {
    class Entry(val key: String, val bitmap: Bitmap)
    private val map = ConcurrentHashMap<String, Bitmap>()
    private val loading = ConcurrentHashMap.newKeySet<String>()
    private val failed = ConcurrentHashMap.newKeySet<String>()

    fun keyOf(l: Layer) = "${l.id}:${l.type}:${l.content.hashCode()}"

    /** Dipanggil dari GL thread tiap frame. Mengembalikan null jika belum siap (gambar masih di-decode). */
    fun get(l: Layer): Entry? {
        val key = keyOf(l)
        map[key]?.let { return Entry(key, it) }
        if (key in failed) return null
        return when (l.type) {
            LayerType.IMAGE -> { requestImage(l, key); null }
            LayerType.TEXT -> rasterText(l).also { map[key] = it }.let { Entry(key, it) }
            LayerType.SHAPE -> rasterShape(l).also { map[key] = it }.let { Entry(key, it) }
            LayerType.STICKER -> rasterSticker(l, key)?.let { Entry(key, it) }
        }
    }

    /** Bitmap yang sudah siap untuk ukuran (UI butuh untuk hit-test sebelum frame pertama). */
    fun sizeOf(l: Layer): Pair<Int, Int>? = map[keyOf(l)]?.let { it.width to it.height }
        ?: when (l.type) {
            LayerType.TEXT -> measureText(l)
            LayerType.SHAPE -> max(8, l.content.shapeW.toInt()) to max(8, l.content.shapeH.toInt())
            else -> null
        }

    fun prune(live: Collection<Layer>) {
        val keep = live.map { keyOf(it) }.toSet()
        map.keys.filter { it !in keep }.forEach { map.remove(it)?.recycle() }
    }

    fun clear() { map.values.forEach { it.recycle() }; map.clear(); failed.clear() }

    private fun requestImage(l: Layer, key: String) {
        val uri = l.content.imageUri ?: run { failed.add(key); return }
        if (!loading.add(key)) return
        scope.launch(Dispatchers.IO) {
            val bmp = ImageLoader.load(ctx, Uri.parse(uri), 2048)
            loading.remove(key)
            if (bmp == null) { failed.add(key); onError("Gagal membuka gambar layer \"${l.name}\"") }
            else { map[key] = bmp; onReady() }
        }
    }

    private fun rasterSticker(l: Layer, key: String): Bitmap? {
        val name = l.content.stickerRes ?: run { failed.add(key); return null }
        val id = ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
        if (id == 0) { failed.add(key); onError("Stiker tidak ditemukan: $name"); return null }
        val o = BitmapFactory.Options().apply { inScaled = false; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val raw = BitmapFactory.decodeResource(ctx.resources, id, o) ?: run { failed.add(key); return null }
        val flipped = flip(raw); if (flipped !== raw) raw.recycle()
        map[key] = flipped
        return flipped
    }

    private fun flip(b: Bitmap): Bitmap {
        val m = android.graphics.Matrix().apply { postScale(1f, -1f) }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }

    // ------------------------------------------------------------ teks
    private fun textPaint(l: Layer) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = l.content.fontSizePx
        typeface = if (l.content.fontBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        color = l.content.color
        textAlign = Paint.Align.CENTER
    }

    private fun measureText(l: Layer): Pair<Int, Int> {
        val p = textPaint(l); val pad = l.content.strokeWidthPx + 8f
        val lines = l.content.text.split('\n')
        val w = lines.maxOf { p.measureText(it) } + pad * 2
        val fm = p.fontMetrics; val lh = fm.descent - fm.ascent
        return max(8, w.toInt()) to max(8, (lh * lines.size + pad * 2).toInt())
    }

    private fun rasterText(l: Layer): Bitmap {
        val (w, h) = measureText(l)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(1f, -1f, w / 2f, h / 2f)                 // flip untuk GL
        val p = textPaint(l); val fm = p.fontMetrics; val lh = fm.descent - fm.ascent
        val lines = l.content.text.split('\n')
        val pad = l.content.strokeWidthPx + 8f
        lines.forEachIndexed { i, s ->
            val y = pad + i * lh - fm.ascent
            if (l.content.strokeColor != 0 && l.content.strokeWidthPx > 0f) {
                val sp = Paint(p).apply { style = Paint.Style.STROKE; strokeWidth = l.content.strokeWidthPx * 2; color = l.content.strokeColor; strokeJoin = Paint.Join.ROUND }
                c.drawText(s, w / 2f, y, sp)
            }
            c.drawText(s, w / 2f, y, p)
        }
        return bmp
    }

    // ------------------------------------------------------------ bentuk
    private fun rasterShape(l: Layer): Bitmap {
        val w = max(8, l.content.shapeW.toInt()); val h = max(8, l.content.shapeH.toInt())
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp); c.scale(1f, -1f, w / 2f, h / 2f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = l.content.color; style = Paint.Style.FILL }
        val sw = l.content.strokeWidthPx
        val r = RectF(sw, sw, w - sw, h - sw)
        val path = Path()
        when (l.content.shape) {
            ShapeKind.RECT -> path.addRect(r, Path.Direction.CW)
            ShapeKind.ROUNDED_RECT -> path.addRoundRect(r, minOf(w, h) * 0.18f, minOf(w, h) * 0.18f, Path.Direction.CW)
            ShapeKind.ELLIPSE -> path.addOval(r, Path.Direction.CW)
            ShapeKind.TRIANGLE -> { path.moveTo(r.centerX(), r.top); path.lineTo(r.right, r.bottom); path.lineTo(r.left, r.bottom); path.close() }
            ShapeKind.STAR -> {
                val cx = r.centerX(); val cy = r.centerY(); val ro = minOf(r.width(), r.height()) / 2f; val ri = ro * 0.42f
                for (i in 0 until 10) {
                    val ang = Math.PI / 5 * i - Math.PI / 2; val rr = if (i % 2 == 0) ro else ri
                    val x = cx + (rr * cos(ang)).toFloat(); val y = cy + (rr * sin(ang)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            ShapeKind.HEART -> {
                val cx = r.centerX(); val top = r.top + r.height() * 0.28f
                path.moveTo(cx, r.bottom)
                path.cubicTo(r.left - r.width() * 0.1f, r.centerY() + r.height() * 0.05f, r.left, r.top - r.height() * 0.05f, cx, top)
                path.cubicTo(r.right, r.top - r.height() * 0.05f, r.right + r.width() * 0.1f, r.centerY() + r.height() * 0.05f, cx, r.bottom)
                path.close()
            }
        }
        c.drawPath(path, fill)
        if (l.content.strokeColor != 0 && sw > 0f) {
            c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; color = l.content.strokeColor; strokeJoin = Paint.Join.ROUND })
        }
        return bmp
    }
}
