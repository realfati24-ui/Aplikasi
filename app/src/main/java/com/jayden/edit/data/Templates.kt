package com.jayden.edit.data

import androidx.compose.ui.graphics.Color
import com.jayden.edit.engine.TimelineOps
import com.jayden.edit.model.*

data class Template(
    val key: String, val id: String, val en: String, val category: String,
    val aspectW: Int, val aspectH: Int, val fx: List<Pair<String, Float>>,
    val brightness: Float, val contrast: Float, val saturation: Float,
    val title: String, val velocity: Boolean, val chopMs: Long, val transition: String?, val color: Color,
    val premium: Boolean = false
)

object Templates {
    val categories = listOf("Semua", "Anime", "Cinematic", "Velocity", "Beat Sync", "Aesthetic", "Gaming", "AMV", "Travel", "Social", "Intro/Outro")
    val all = listOf(
        Template("anime", "Gaya Anime", "Anime Style", "Anime", 9, 16, listOf("glow" to .35f, "chromatic" to .25f), .05f, .15f, .35f, "ANIME EDIT", false, 0, "flash", Color(0xFF2D7BFF)),
        Template("cine", "Sinematik", "Cinematic", "Cinematic", 16, 9, listOf("vignette" to .6f, "sharpen" to .2f), -.05f, .25f, -.1f, "CINEMATIC", false, 0, "fade", Color(0xFF0E7490)),
        Template("velo", "Velocity", "Velocity", "Velocity", 9, 16, listOf("zoom_blur" to .3f), 0f, .1f, .2f, "", true, 0, "zoom", Color(0xFF22D3EE)),
        Template("beat", "Beat Sync", "Beat Sync", "Beat Sync", 9, 16, listOf("rgb_split" to .3f), .05f, .1f, .25f, "", false, 700, "flash", Color(0xFF3B82F6)),
        Template("aes", "Aesthetic", "Aesthetic", "Aesthetic", 9, 16, listOf("blur" to .08f, "glow" to .3f), .08f, -.05f, .1f, "aesthetic", false, 0, "fade", Color(0xFF60A5FA)),
        Template("game", "Gaming", "Gaming", "Gaming", 16, 9, listOf("glitch" to .35f, "shake" to .2f), 0f, .2f, .3f, "GAMEPLAY", false, 900, "glitch", Color(0xFF1D4ED8)),
        Template("amv", "AMV", "AMV", "AMV", 16, 9, listOf("chromatic" to .3f, "glow" to .4f), .05f, .2f, .4f, "AMV", true, 1000, "zoom", Color(0xFF0EA5E9), true),
        Template("travel", "Travel", "Travel", "Travel", 16, 9, emptyList(), .05f, .12f, .25f, "TRAVEL DIARY", false, 0, "slide", Color(0xFF0891B2)),
        Template("social", "Media Sosial", "Social Media", "Social", 9, 16, listOf("sharpen" to .15f), .03f, .1f, .2f, "", false, 0, "slide", Color(0xFF2563EB)),
        Template("intro", "Intro/Outro", "Intro/Outro", "Intro/Outro", 16, 9, listOf("vignette" to .4f), 0f, .1f, .1f, "JAYDEN EDIT", false, 0, "wipe", Color(0xFF38BDF8))
    )

    /** Bangun project yang bisa diedit penuh dari media pengguna. */
    fun build(t: Template, media: List<Clip>, name: String): Project {
        var p = Project(name = name, aspectW = t.aspectW, aspectH = t.aspectH)
        media.filter { it.track == TrackType.VIDEO }.forEach { p = TimelineOps.add(p, it) }
        media.filter { it.track == TrackType.AUDIO }.forEach { p = TimelineOps.add(p, it) }
        if (t.chopMs > 0) {
            for (c in TimelineOps.main(p)) {
                var at = c.startMs + t.chopMs
                var cur = c.id
                while (true) {
                    val cl = TimelineOps.find(p, cur) ?: break
                    if (at >= cl.endMs - 200) break
                    val before = TimelineOps.main(p).map { it.id }.toSet()
                    p = TimelineOps.split(p, cur, at)
                    cur = TimelineOps.main(p).map { it.id }.firstOrNull { it !in before } ?: break
                    at += t.chopMs
                }
            }
        }
        val ids = TimelineOps.main(p).map { it.id }
        ids.forEachIndexed { i, id ->
            p = TimelineOps.update(p, id) { c ->
                c.copy(
                    brightness = t.brightness, contrast = t.contrast, saturation = t.saturation,
                    effects = t.fx.map { Fx(type = it.first, intensity = it.second) },
                    speed = if (t.velocity && !c.isImage) (if (i % 2 == 0) 1.6f else 0.6f) else c.speed,
                    trIn = if (i > 0 && t.transition != null) Transition(t.transition, 400) else null,
                    trOut = if (i < ids.lastIndex && t.transition != null) Transition(t.transition, 400) else null
                )
            }
        }
        if (t.title.isNotEmpty()) p = TimelineOps.add(p, Clip(
            track = TrackType.TEXT, text = t.title, name = t.title, startMs = 300, srcOutMs = 2500, textSize = 96f, bold = true,
            textColor = 0xFFE6F0FF.toInt(), posY = 0.6f,
            keyframes = mapOf("opacity" to listOf(Keyframe(0, 0f), Keyframe(500, 1f, Easing.EASE_OUT), Keyframe(2000, 1f), Keyframe(2500, 0f)))
        ))
        return p
    }
}
