package com.jayden.edit.media

import android.graphics.Matrix
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.SpeedChangeEffect
import com.jayden.edit.engine.KeyframeEngine
import com.jayden.edit.model.Clip
import com.jayden.edit.model.Transition

/** Katalog efek: tipe -> definisi tampilan. */
data class FxDef(val type: String, val id: String, val en: String, val category: String)

object FxCatalog {
    val categories = listOf("Blur", "Glow", "Glitch", "Distorsi", "Warna", "Stilisasi")
    val all = listOf(
        FxDef("blur", "Blur", "Blur", "Blur"), FxDef("zoom_blur", "Zoom Blur", "Zoom Blur", "Blur"),
        FxDef("glow", "Glow", "Glow", "Glow"), FxDef("shake", "Getar", "Shake", "Glitch"),
        FxDef("rgb_split", "RGB Split", "RGB Split", "Glitch"), FxDef("chromatic", "Chromatic Aberration", "Chromatic Aberration", "Glitch"),
        FxDef("glitch", "Glitch", "Glitch", "Glitch"), FxDef("wave", "Wave Warp", "Wave Warp", "Distorsi"),
        FxDef("exposure", "Exposure", "Exposure", "Warna"), FxDef("color", "Koreksi Warna (Kontras)", "Color Correction (Contrast)", "Warna"),
        FxDef("sharpen", "Sharpen", "Sharpen", "Warna"), FxDef("pixelate", "Pixelate", "Pixelate", "Stilisasi"),
        FxDef("mosaic", "Mosaik", "Mosaic", "Stilisasi"), FxDef("vignette", "Vignette", "Vignette", "Stilisasi"),
        FxDef("noise", "Noise", "Noise", "Stilisasi")
    )
    val transitions = listOf("fade", "zoom", "slide", "wipe", "spin", "glitch", "blur", "flash", "3d", "camera")
}

@UnstableApi
object ClipFx {
    private fun mode(type: String) = when (type) {
        "vignette" -> 1; "pixelate", "mosaic" -> 2; "rgb_split" -> 3; "glitch" -> 4; "noise" -> 5; "sharpen" -> 6
        "blur" -> 7; "wave" -> 8; "chromatic" -> 9; "shake" -> 10; "glow" -> 11; "zoom_blur" -> 12; else -> 0
    }
    private fun trMode(type: String) = when (type) {
        "fade" -> 13; "flash" -> 14; "zoom", "camera" -> 15; "spin", "3d" -> 16; "slide" -> 17; "wipe" -> 18
        "glitch" -> 4; "blur" -> 7; else -> 13
    }

    fun build(c: Clip, export: Boolean): List<Effect> {
        val l = ArrayList<Effect>()
        val kf = c.keyframes
        if (export && c.speed != 1f) l += SpeedChangeEffect(c.speed)

        val needM = c.posX != 0f || c.posY != 0f || c.scale != 1f || c.rotation != 0f || c.flipH ||
            listOf("posX", "posY", "scale", "rotation").any { kf.containsKey(it) }
        if (needM) l += MatrixTransformation { us ->
            val t = us / 1000
            Matrix().apply {
                val s = KeyframeEngine.value(kf["scale"], t, c.scale)
                postScale(if (c.flipH) -s else s, s)
                postRotate(-KeyframeEngine.value(kf["rotation"], t, c.rotation))
                postTranslate(KeyframeEngine.value(kf["posX"], t, c.posX), KeyframeEngine.value(kf["posY"], t, c.posY))
            }
        }
        if (c.brightness != 0f) l += Brightness(c.brightness.coerceIn(-1f, 1f))
        if (c.contrast != 0f) l += Contrast(c.contrast.coerceIn(-1f, 1f))
        if (c.saturation != 0f) l += HslAdjustment.Builder().adjustSaturation((c.saturation * 100f).coerceIn(-100f, 100f)).build()

        c.effects.forEach { fx ->
            when (fx.type) {
                "exposure" -> l += Brightness(((fx.intensity - 0.5f) * 1.6f).coerceIn(-1f, 1f))
                "color" -> l += Contrast(((fx.intensity - 0.5f) * 1.6f).coerceIn(-1f, 1f))
                else -> { val m = mode(fx.type); if (m > 0) l += FxEffect(m) { us -> KeyframeEngine.value(kf["fx:" + fx.id], us / 1000, fx.intensity) } }
            }
        }
        if (c.opacity != 1f || kf.containsKey("opacity"))
            l += FxEffect(19) { us -> KeyframeEngine.value(kf["opacity"], us / 1000, c.opacity) }

        c.trIn?.let { l += transition(it, head = true, c) }
        c.trOut?.let { l += transition(it, head = false, c) }
        return l
    }

    private fun transition(tr: Transition, head: Boolean, c: Clip): Effect = FxEffect(trMode(tr.type)) { us ->
        val ms = us / 1000f
        val p = (if (head) ms / tr.durMs else (c.durMs - ms) / tr.durMs).coerceIn(0f, 1f)
        val eased = p * p * (3 - 2 * p)
        (1f - eased) * tr.intensity
    }
}
