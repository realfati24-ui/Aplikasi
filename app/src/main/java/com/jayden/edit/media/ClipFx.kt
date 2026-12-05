package com.jayden.edit.media

import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.SpeedChangeEffect
import com.jayden.edit.engine.KeyframeEngine
import com.jayden.edit.model.Clip
import com.jayden.edit.model.Transition

/** Katalog efek: tipe -> definisi tampilan. */
data class FxDef(val type: String, val id: String, val en: String, val category: String)

object FxCatalog {
    val categories = listOf("Blur", "Cahaya", "Glitch", "Distorsi", "Warna", "Stilisasi", "Retro")
    val all = listOf(
        // Blur
        FxDef("blur", "Blur", "Blur", "Blur"), FxDef("zoom_blur", "Zoom Blur", "Zoom Blur", "Blur"),
        FxDef("motion_blur", "Motion Blur", "Motion Blur", "Blur"), FxDef("bokeh", "Bokeh", "Bokeh", "Blur"),
        FxDef("tilt_shift", "Tilt Shift", "Tilt Shift", "Blur"),
        // Cahaya
        FxDef("glow", "Glow", "Glow", "Cahaya"), FxDef("lens_flare", "Lens Flare", "Lens Flare", "Cahaya"),
        FxDef("light_leak", "Light Leak", "Light Leak", "Cahaya"), FxDef("dream", "Mimpi", "Dream", "Cahaya"),
        FxDef("particles", "Partikel", "Particles", "Cahaya"), FxDef("strobe", "Strobo", "Strobe", "Cahaya"),
        // Glitch
        FxDef("glitch", "Glitch", "Glitch", "Glitch"), FxDef("rgb_split", "RGB Split", "RGB Split", "Glitch"),
        FxDef("chromatic", "Chromatic Aberration", "Chromatic Aberration", "Glitch"), FxDef("shake", "Getar", "Shake", "Glitch"),
        FxDef("pulse", "Denyut", "Pulse", "Glitch"),
        // Distorsi
        FxDef("wave", "Wave Warp", "Wave Warp", "Distorsi"), FxDef("ripple", "Riak", "Ripple", "Distorsi"),
        FxDef("swirl", "Pusaran", "Swirl", "Distorsi"), FxDef("fisheye", "Fisheye", "Fisheye", "Distorsi"),
        FxDef("kaleidoscope", "Kaleidoskop", "Kaleidoscope", "Distorsi"), FxDef("mirror", "Cermin", "Mirror", "Distorsi"),
        FxDef("mirror_v", "Cermin Vertikal", "Vertical Mirror", "Distorsi"), FxDef("tile", "Ubin", "Tile", "Distorsi"),
        // Warna
        FxDef("exposure", "Exposure", "Exposure", "Warna"), FxDef("color", "Kontras", "Contrast", "Warna"),
        FxDef("vibrance", "Vibrance", "Vibrance", "Warna"), FxDef("hue_shift", "Geser Hue", "Hue Shift", "Warna"),
        FxDef("duotone", "Duotone", "Duotone", "Warna"), FxDef("thermal", "Termal", "Thermal", "Warna"),
        FxDef("sepia", "Sepia", "Sepia", "Warna"), FxDef("bw", "Hitam Putih", "Black & White", "Warna"),
        FxDef("invert", "Negatif", "Invert", "Warna"), FxDef("posterize", "Posterize", "Posterize", "Warna"),
        FxDef("sharpen", "Sharpen", "Sharpen", "Warna"),
        // Stilisasi
        FxDef("pixelate", "Pixelate", "Pixelate", "Stilisasi"), FxDef("mosaic", "Mosaik", "Mosaic", "Stilisasi"),
        FxDef("halftone", "Halftone", "Halftone", "Stilisasi"), FxDef("cartoon", "Kartun", "Cartoon", "Stilisasi"),
        FxDef("neon", "Neon", "Neon", "Stilisasi"), FxDef("edge", "Sketsa", "Sketch", "Stilisasi"),
        FxDef("emboss", "Emboss", "Emboss", "Stilisasi"), FxDef("vignette", "Vignette", "Vignette", "Stilisasi"),
        FxDef("shadow", "Bayangan", "Shadow", "Stilisasi"), FxDef("noise", "Noise", "Noise", "Stilisasi"),
        // Retro
        FxDef("vhs", "VHS", "VHS", "Retro"), FxDef("old_film", "Film Tua", "Old Film", "Retro"),
        FxDef("fade_film", "Film Pudar", "Faded Film", "Retro"), FxDef("scanlines", "Scanline", "Scanlines", "Retro"),
        FxDef("cinema_bars", "Bar Sinema", "Cinema Bars", "Retro")
    )
    val transitions = listOf("fade", "zoom", "slide", "wipe", "spin", "glitch", "blur", "flash", "3d", "camera")
}

@UnstableApi
object ClipFx {
    private fun mode(type: String) = when (type) {
        "vignette" -> 1; "pixelate", "mosaic" -> 2; "rgb_split" -> 3; "glitch" -> 4; "noise" -> 5; "sharpen" -> 6
        "blur" -> 7; "wave" -> 8; "chromatic" -> 9; "shake" -> 10; "glow" -> 11; "zoom_blur" -> 12
        "motion_blur" -> 21; "lens_flare" -> 22; "particles" -> 23; "sepia" -> 24; "invert" -> 25
        "mirror" -> 26; "bw" -> 27; "edge" -> 28; "shadow" -> 29
        "bokeh" -> 30; "tilt_shift" -> 31; "duotone" -> 32; "posterize" -> 33; "halftone" -> 34; "vhs" -> 35
        "light_leak" -> 36; "kaleidoscope" -> 37; "fisheye" -> 38; "swirl" -> 39; "ripple" -> 40; "emboss" -> 41
        "cartoon" -> 42; "neon" -> 43; "thermal" -> 44; "hue_shift" -> 45; "fade_film" -> 46; "tile" -> 47
        "scanlines" -> 48; "old_film" -> 49; "dream" -> 50; "cinema_bars" -> 51; "strobe" -> 52; "vibrance" -> 53
        "pulse" -> 54; "mirror_v" -> 55; else -> 0
    }
    private fun trMode(type: String) = when (type) {
        "fade" -> 13; "flash" -> 14; "zoom", "camera" -> 15; "spin", "3d" -> 16; "slide" -> 17; "wipe" -> 18
        "glitch" -> 4; "blur" -> 7; else -> 13
    }

    /**
     * @param clock null = export (waktu relatif dihitung dari frame pertama);
     *              non-null = preview (jam timeline dalam ms, diset thread UI).
     */
    fun build(c: Clip, export: Boolean, clock: (() -> Long)? = null): List<Effect> {
        val l = ArrayList<Effect>()
        val kf = c.keyframes
        val clipClock: (() -> Long)? = if (clock == null) null else ({ clock() - c.startMs })
        if (export && c.speed != 1f) l += SpeedChangeEffect(c.speed)

        val needM = c.posX != 0f || c.posY != 0f || c.scale != 1f || c.rotation != 0f || c.flipH ||
            listOf("posX", "posY", "scale", "rotation").any { kf.containsKey(it) }
        if (needM) l += FxEffect(20, clipClock, xform = { ms ->
            floatArrayOf(
                KeyframeEngine.value(kf["posX"], ms, c.posX),
                KeyframeEngine.value(kf["posY"], ms, c.posY),
                KeyframeEngine.value(kf["scale"], ms, c.scale),
                Math.toRadians(KeyframeEngine.value(kf["rotation"], ms, c.rotation).toDouble()).toFloat(),
                if (c.flipH) 1f else 0f
            )
        })
        if (c.brightness != 0f) l += Brightness(c.brightness.coerceIn(-1f, 1f))
        if (c.contrast != 0f) l += Contrast(c.contrast.coerceIn(-1f, 1f))
        if (c.saturation != 0f) l += HslAdjustment.Builder().adjustSaturation((c.saturation * 100f).coerceIn(-100f, 100f)).build()

        c.effects.forEach { fx ->
            when (fx.type) {
                "exposure" -> l += Brightness(((fx.intensity - 0.5f) * 1.6f).coerceIn(-1f, 1f))
                "color" -> l += Contrast(((fx.intensity - 0.5f) * 1.6f).coerceIn(-1f, 1f))
                else -> {
                    val m = mode(fx.type)
                    if (m > 0) l += FxEffect(m, clipClock) { ms -> KeyframeEngine.value(kf["fx:" + fx.id], ms, fx.intensity) }
                }
            }
        }
        if (c.opacity != 1f || kf.containsKey("opacity"))
            l += FxEffect(19, clipClock) { ms -> KeyframeEngine.value(kf["opacity"], ms, c.opacity) }

        c.trIn?.let { l += transition(it, true, c, clipClock) }
        c.trOut?.let { l += transition(it, false, c, clipClock) }
        return l
    }

    private fun transition(tr: Transition, head: Boolean, c: Clip, clipClock: (() -> Long)?): Effect =
        FxEffect(trMode(tr.type), clipClock) { ms ->
            val dur = tr.durMs.coerceAtLeast(1L).toFloat()
            val p = (if (head) ms / dur else (c.durMs - ms) / dur).coerceIn(0f, 1f)
            val eased = p * p * (3 - 2 * p)
            (1f - eased) * tr.intensity
        }
}
