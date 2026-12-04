package com.jayden.edit.media

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.graphics.Typeface
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.google.common.collect.ImmutableList
import com.jayden.edit.engine.KeyframeEngine
import com.jayden.edit.engine.TimelineOps
import com.jayden.edit.model.Clip
import com.jayden.edit.model.Project
import com.jayden.edit.model.TrackType
import java.io.File

@UnstableApi
class ExportEngine(private val ctx: Context) {
    data class Settings(val height: Int, val fps: Int, val bitrate: Int, val watermark: Boolean)

    private var transformer: Transformer? = null
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var running = false

    companion object {
        fun estimateBytes(totalMs: Long, s: Settings): Long = ((s.bitrate + 128_000L) / 8.0 * totalMs / 1000.0).toLong()
    }

    /** Wajib dipanggil dari main thread. */
    fun start(p: Project, s: Settings, onProgress: (Int) -> Unit, onDone: (File?, String?) -> Unit) {
        val main = TimelineOps.main(p)
        if (main.isEmpty()) { onDone(null, "Timeline kosong / Empty timeline"); return }
        val outH = s.height
        val outW = ((outH * p.aspectW / p.aspectH) / 2) * 2

        val videoItems = main.map { editedVideoItem(it, s) }
        val sequences = ArrayList<EditedMediaItemSequence>()
        sequences += EditedMediaItemSequence(videoItems)
        val audioItems = TimelineOps.clips(p, TrackType.AUDIO).sortedBy { it.startMs }.map { editedAudioItem(it) }
        if (audioItems.isNotEmpty()) sequences += EditedMediaItemSequence(audioItems)

        val overlays = ArrayList<TextureOverlay>()
        (TimelineOps.clips(p, TrackType.TEXT) + TimelineOps.clips(p, TrackType.STICKER)).forEach { overlays += TimedText(it, outH) }
        if (s.watermark) overlays += TextOverlay.createStaticTextOverlay(
            SpannableString("Jayden Edit").also {
                it.setSpan(ForegroundColorSpan(0xCCFFFFFF.toInt()), 0, it.length, 0)
                it.setSpan(AbsoluteSizeSpan(outH / 30), 0, it.length, 0)
            },
            OverlaySettings.Builder().setBackgroundFrameAnchor(0.75f, -0.9f).build()
        )
        val compFx = ArrayList<Effect>()
        compFx += Presentation.createForAspectRatio(outW.toFloat() / outH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
        compFx += Presentation.createForHeight(outH)
        if (overlays.isNotEmpty()) compFx += OverlayEffect(ImmutableList.copyOf(overlays))

        val composition = Composition.Builder(sequences).setEffects(Effects(emptyList(), compFx)).build()
        val out = File(ctx.cacheDir, "export_${System.currentTimeMillis()}.mp4")

        val enc = DefaultEncoderFactory.Builder(ctx)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(s.bitrate).build()).build()
        val t = Transformer.Builder(ctx)
            .setVideoMimeType(if (outH >= 2160) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(enc)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) { running = false; onDone(out, null) }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    running = false; out.delete(); onDone(null, exportException.message ?: "Export error")
                }
            }).build()
        transformer = t
        running = true
        t.start(composition, out.absolutePath)
        val holder = ProgressHolder()
        val poll = object : Runnable {
            override fun run() {
                if (!running) return
                if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
                handler.postDelayed(this, 300)
            }
        }
        handler.post(poll)
    }

    fun cancel() { running = false; transformer?.cancel() }

    private fun editedVideoItem(c: Clip, s: Settings): EditedMediaItem {
        val b = MediaItem.Builder().setUri(Uri.parse(c.uri))
        if (c.isImage) {
            ctx.contentResolver.getType(Uri.parse(c.uri))?.let { b.setMimeType(it) }
            b.setImageDurationMs(c.durMs)
        } else b.setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.srcInMs).setEndPositionMs(c.srcOutMs).build()
        )
        val audioFx = ArrayList<AudioProcessor>()
        if (!c.isImage && c.speed != 1f) audioFx += SonicAudioProcessor().apply { setSpeed(c.speed) }
        if (!c.isImage && c.volume != 1f) audioFx += volumeProcessor(c.volume)
        val e = EditedMediaItem.Builder(b.build())
            .setEffects(Effects(audioFx, ClipFx.build(c, export = true)))
            .setRemoveAudio(c.muted || c.isImage)
        if (c.isImage) e.setFrameRate(s.fps)
        return e.build()
    }

    private fun editedAudioItem(c: Clip): EditedMediaItem {
        val mi = MediaItem.Builder().setUri(Uri.parse(c.uri)).setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.srcInMs).setEndPositionMs(c.srcOutMs).build()
        ).build()
        val fx = ArrayList<AudioProcessor>()
        if (c.speed != 1f) fx += SonicAudioProcessor().apply { setSpeed(c.speed) }
        if (c.volume != 1f) fx += volumeProcessor(c.volume)
        return EditedMediaItem.Builder(mi).setEffects(Effects(fx, emptyList())).setRemoveVideo(true).setRemoveAudio(c.muted).build()
    }

    private fun volumeProcessor(v: Float) = ChannelMixingAudioProcessor().apply {
        for (ch in 1..2) putChannelMixingMatrix(ChannelMixingMatrix.create(ch, ch).scaleBy(v))
    }

    /** Overlay teks/stiker: tampil hanya pada rentang klipnya, posisi/skala/opacity mengikuti keyframe. */
    private class TimedText(private val c: Clip, private val outH: Int) : TextOverlay() {
        override fun getText(presentationTimeUs: Long): SpannableString {
            val ms = presentationTimeUs / 1000
            if (ms < c.startMs || ms >= c.endMs || c.text.isEmpty()) return SpannableString(" ")
            val s = SpannableString(c.text)
            s.setSpan(ForegroundColorSpan(c.textColor), 0, s.length, 0)
            s.setSpan(AbsoluteSizeSpan((c.textSize * outH / 1080f).toInt().coerceAtLeast(8)), 0, s.length, 0)
            val style = when { c.bold && c.italic -> Typeface.BOLD_ITALIC; c.bold -> Typeface.BOLD; c.italic -> Typeface.ITALIC; else -> Typeface.NORMAL }
            s.setSpan(StyleSpan(style), 0, s.length, 0)
            return s
        }

        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
            val rel = presentationTimeUs / 1000 - c.startMs
            val kf = c.keyframes
            val sc = KeyframeEngine.value(kf["scale"], rel, c.scale)
            val visible = rel in 0 until c.durMs
            return OverlaySettings.Builder()
                .setBackgroundFrameAnchor(KeyframeEngine.value(kf["posX"], rel, c.posX), KeyframeEngine.value(kf["posY"], rel, c.posY))
                .setScale(sc, sc)
                .setRotationDegrees(KeyframeEngine.value(kf["rotation"], rel, c.rotation))
                .setAlphaScale(if (visible) KeyframeEngine.value(kf["opacity"], rel, c.opacity) else 0f)
                .build()
        }
    }
}
