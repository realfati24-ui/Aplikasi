package com.jayden.motionstudio.scene

import com.jayden.motionstudio.engine.StackItem

enum class LayerType { IMAGE, TEXT, SHAPE, STICKER }
enum class ShapeKind { RECT, ROUNDED_RECT, ELLIPSE, TRIANGLE, STAR, HEART }
enum class BlendMode { NORMAL, ADD, SCREEN, MULTIPLY }

/** Efek pada layer. Intensitas bisa dianimasikan (keyframe). */
class LayerEffect(
    val uid: Long,
    val kind: StackItem.Kind,
    val refId: String,
    val name: String,
    val intensity: AnimatedFloat = AnimatedFloat(1f),
    var enabled: Boolean = true
)

/** Isi layer (yang di-rasterisasi ke bitmap sebelum di-upload ke GL). */
data class LayerContent(
    val imageUri: String? = null,       // IMAGE
    val stickerRes: String? = null,     // STICKER (nama drawable st_*)
    val text: String = "Teks",          // TEXT
    val fontSizePx: Float = 120f,
    val fontBold: Boolean = true,
    val color: Int = 0xFFFFFFFF.toInt(),// TEXT / SHAPE (ARGB)
    val strokeColor: Int = 0,           // 0 = tanpa outline
    val strokeWidthPx: Float = 0f,
    val shape: ShapeKind = ShapeKind.ROUNDED_RECT,
    val shapeW: Float = 400f, val shapeH: Float = 400f
)

/**
 * Layer di kanvas. Koordinat posisi dalam piksel kanvas proyek, titik (0,0) = pusat kanvas, +Y ke bawah.
 * Waktu layer: aktif pada [startMs, endMs).
 */
class Layer(
    val id: Long,
    var name: String,
    val type: LayerType,
    var content: LayerContent,
    var startMs: Long = 0,
    var endMs: Long = 5000,
    var visible: Boolean = true,
    var locked: Boolean = false,
    var blend: BlendMode = BlendMode.NORMAL
) {
    val posX = AnimatedFloat(0f)
    val posY = AnimatedFloat(0f)
    val scaleX = AnimatedFloat(1f)
    val scaleY = AnimatedFloat(1f)
    val rotation = AnimatedFloat(0f)     // derajat, searah jarum jam
    val opacity = AnimatedFloat(1f)      // 0..1
    val effects = ArrayList<LayerEffect>()

    fun isActiveAt(t: Long) = visible && t >= startMs && t < endMs

    /** Semua properti yang bisa dianimasikan, untuk panel properti dan graph editor. */
    fun properties(): List<Pair<String, AnimatedFloat>> = listOf(
        "Posisi X" to posX, "Posisi Y" to posY, "Skala X" to scaleX, "Skala Y" to scaleY,
        "Rotasi" to rotation, "Opasitas" to opacity
    )

    /** Pindahkan klip; keyframe ikut bergeser supaya animasi tetap sinkron dengan klipnya. */
    fun moveTo(newStartMs: Long) {
        val s = newStartMs.coerceAtLeast(0); val d = s - startMs
        val len = endMs - startMs
        startMs = s; endMs = s + len
        properties().forEach { it.second.shiftAll(d) }
        effects.forEach { it.intensity.shiftAll(d) }
    }

    fun trimStart(newStart: Long) { startMs = newStart.coerceIn(0, endMs - MIN_CLIP_MS) }
    fun trimEnd(newEnd: Long) { endMs = newEnd.coerceAtLeast(startMs + MIN_CLIP_MS) }

    companion object { const val MIN_CLIP_MS = 100L }
}
