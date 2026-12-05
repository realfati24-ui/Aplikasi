package com.jayden.edit.model

import kotlinx.serialization.Serializable
import java.util.UUID

fun uid(): String = UUID.randomUUID().toString().take(8)

@Serializable enum class TrackType { VIDEO, AUDIO, TEXT, STICKER, SHAPE, OVERLAY }
@Serializable enum class Easing { LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT, BEZIER }

@Serializable
data class Keyframe(
    val t: Long,                       // ms relatif terhadap awal klip (timeline)
    val v: Float,
    val easing: Easing = Easing.LINEAR,
    val bz: List<Float> = listOf(0.25f, 0.1f, 0.25f, 1f)
)

@Serializable data class Fx(val id: String = uid(), val type: String, val intensity: Float = 0.5f)
@Serializable data class Transition(val type: String = "fade", val durMs: Long = 500, val intensity: Float = 1f)

@Serializable
data class Clip(
    val id: String = uid(),
    val track: TrackType,
    val uri: String = "",
    val name: String = "",
    val isImage: Boolean = false,
    val srcLenMs: Long = 0,            // 0 = tak terbatas (gambar/teks)
    val startMs: Long = 0,
    val srcInMs: Long = 0,
    val srcOutMs: Long = 3000,
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val volume: Float = 1f,
    val fadeInMs: Long = 0,
    val fadeOutMs: Long = 0,
    val muted: Boolean = false,
    val shape: String = "",           // rect | circle | triangle | star (track SHAPE)
    val shapeW: Float = 0.4f,          // lebar relatif terhadap frame (SHAPE & OVERLAY)
    val shapeH: Float = 0.4f,
    val corner: Float = 0f,            // 0..1 radius sudut (rect)
    val text: String = "",
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val textSize: Float = 64f,         // px pada tinggi 1080
    val bold: Boolean = false,
    val italic: Boolean = false,
    val posX: Float = 0f,              // -1..1
    val posY: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val flipH: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val effects: List<Fx> = emptyList(),
    val trIn: Transition? = null,
    val trOut: Transition? = null,
    val keyframes: Map<String, List<Keyframe>> = emptyMap(),
    val beats: List<Long> = emptyList() // posisi beat dalam waktu sumber (ms)
) {
    val durMs: Long get() = ((srcOutMs - srcInMs) / speed).toLong().coerceAtLeast(1)
    val endMs: Long get() = startMs + durMs
}

@Serializable data class Track(val type: TrackType, val clips: List<Clip> = emptyList())

@Serializable
data class Project(
    val id: String = uid(),
    val name: String = "Project",
    val aspectW: Int = 16,
    val aspectH: Int = 9,
    val fps: Int = 30,
    val tracks: List<Track> = TrackType.values().map { Track(it) },
    val updatedAt: Long = 0,
    val version: Int = 1
)
