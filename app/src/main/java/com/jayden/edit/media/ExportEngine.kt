package com.jayden.edit.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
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
    private var outFile: File? = null
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var running = false

    companion object {
        fun estimateBytes(totalMs: Long, s: Settings): Long = ((s.bitrate + 128_000L) / 8.0 * totalMs / 1000.0).toLong()

        fun layerSettings(c: Clip, presentationTimeUs: Long): OverlaySettings {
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

    fun isRunning() = running

    /** Wajib dipanggil dari main thread. */
    fun start(p: Project, s: Settings, onProgress: (Int) -> Unit, onDone: (File?, String?) -> Unit) {
        try { startInternal(p, s, onProgress, onDone) }
        catch (e: Throwable) { running = false; outFile?.delete(); com.jayden.edit.data.CrashLog.record(e); onDone(null, e.message ?: e.javaClass.simpleName) }
    }

    private fun startInternal(p: Project, s: Settings, onProgress: (Int) -> Unit, onDone: (File?, String?) -> Unit) {
        val main = TimelineOps.main(p)
        if (main.isEmpty()) { onDone(null, "Timeline kosong / Empty timeline"); return }
        val videoTotal = main.sumOf { it.durMs }
        val outH = s.height
        val outW = ((outH * p.aspectW / p.aspectH) / 2) * 2

        val sequences = ArrayList<EditedMediaItemSequence>()
        sequences += EditedMediaItemSequence(main.map { editedVideoItem(it, s) })

        // Audio dipasang berurutan & dipotong agar tidak melebihi durasi video.
        val audioItems = ArrayList<EditedMediaItem>()
        var acc = 0L
        for (a in TimelineOps.clips(p, TrackType.AUDIO).sortedBy { it.startMs }) {
            val room = videoTotal - acc
            if (room < 100) break
            val dur = minOf(a.durMs, room)
            audioItems += editedAudioItem(a, dur)
            acc += dur
        }
        if (audioItems.isNotEmpty()) sequences += EditedMediaItemSequence(audioItems)

        val overlays = ArrayList<TextureOverlay>()
        // Urutan z: gambar overlay -> shape -> teks/stiker
        TimelineOps.clips(p, TrackType.OVERLAY).filter { it.startMs < videoTotal }.forEach { c ->
            overlayBitmap(c, outW)?.let { overlays += LayerOverlay(c, it) }
        }
        TimelineOps.clips(p, TrackType.SHAPE).filter { it.startMs < videoTotal }.forEach { c ->
            overlays += LayerOverlay(c, ShapeRender.bitmap(c, outW, outH))
        }
        (TimelineOps.clips(p, TrackType.TEXT) + TimelineOps.clips(p, TrackType.STICKER))
            .filter { it.text.isNotEmpty() && it.startMs < videoTotal }
            .forEach { overlays += TimedText(it, outH) }
        if (s.watermark) overlays += TextOverlay.createStaticTextOverlay(
            SpannableString("Jayden Edit").also {
                it.setSpan(ForegroundColorSpan(0xCCFFFFFF.toInt()), 0, it.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                it.setSpan(AbsoluteSizeSpan((outH / 30).coerceAtLeast(10)), 0, it.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            },
            OverlaySettings.Builder().setBackgroundFrameAnchor(0.75f, -0.9f).build()
        )
        val compFx = ArrayList<Effect>()
        compFx += Presentation.createForAspectRatio(outW.toFloat() / outH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
        compFx += Presentation.createForHeight(outH)
        if (overlays.isNotEmpty()) compFx += OverlayEffect(ImmutableList.copyOf(overlays))

        val composition = Composition.Builder(sequences).setEffects(Effects(emptyList(), compFx)).build()
        val out = File(ctx.cacheDir, "export_${System.currentTimeMillis()}.mp4")
        outFile = out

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

    fun cancel() {
        val was = running
        running = false
        if (was) {
            transformer?.cancel()
            outFile?.delete()
        }
    }

    private fun audioFx(c: Clip): ArrayList<AudioProcessor> {
        val l = ArrayList<AudioProcessor>()
        if (c.speed != 1f || c.pitch != 1f) l += SonicAudioProcessor().apply { setSpeed(c.speed); setPitch(c.pitch) }
        if (c.volume != 1f) l += volumeProcessor(c.volume)
        return l
    }

    private fun editedVideoItem(c: Clip, s: Settings): EditedMediaItem {
        val b = MediaItem.Builder().setUri(Uri.parse(c.uri))
        if (c.isImage) {
            b.setMimeType(MediaUtil.imageMime(ctx, c.uri))
            b.setImageDurationMs(c.durMs)
        } else {
            b.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.srcInMs).setEndPositionMs(c.srcOutMs).build()
            )
        }
        val e = EditedMediaItem.Builder(b.build())
            .setEffects(Effects(if (c.isImage) emptyList() else audioFx(c), ClipFx.build(c, export = true)))
            .setRemoveAudio(c.muted || c.isImage)
        if (c.isImage) e.setFrameRate(s.fps)
        return e.build()
    }

    /** [durMs] = durasi yang boleh dipakai (sudah dibatasi sisa durasi video). */
    private fun editedAudioItem(c: Clip, durMs: Long): EditedMediaItem {
        val out = c.srcInMs + (durMs * c.speed).toLong()
        val end = if (c.srcLenMs > 0) minOf(out, c.srcLenMs) else out
        val mi = MediaItem.Builder().setUri(Uri.parse(c.uri)).setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.srcInMs).setEndPositionMs(end).build()
        ).build()
        return EditedMediaItem.Builder(mi).setEffects(Effects(audioFx(c), emptyList())).setRemoveVideo(true).setRemoveAudio(c.muted).build()
    }

    /** Decode gambar overlay ke lebar target (shapeW * lebar output), aspek dipertahankan. */
    private fun overlayBitmap(c: Clip, outW: Int): Bitmap? = runCatching {
        val tw = (c.shapeW * outW).toInt().coerceIn(2, 4096)
        val uri = Uri.parse(c.uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return@runCatching null
        var ss = 1
        while (bounds.outWidth / (ss * 2) >= tw) ss *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = ss }
        val src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return@runCatching null
        val th = (tw.toFloat() * src.height / src.width).toInt().coerceAtLeast(2)
        Bitmap.createScaledBitmap(src, tw, th, true)
    }.getOrNull()

    private fun volumeProcessor(v: Float) = ChannelMixingAudioProcessor().apply {
        for (ch in 1..2) putChannelMixingMatrix(ChannelMixingMatrix.create(ch, ch).scaleBy(v))
    }

    /** Overlay bitmap (shape / gambar): tampil hanya pada rentang klipnya, transform mengikuti keyframe. */
    private class LayerOverlay(private val c: Clip, private val bmp: Bitmap) : BitmapOverlay() {
        override fun getBitmap(presentationTimeUs: Long): Bitmap = bmp
        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = layerSettings(c, presentationTimeUs)
    }

    /** Overlay teks/stiker: tampil hanya pada rentang klipnya, posisi/skala/opacity mengikuti keyframe. */
    private class TimedText(private val c: Clip, private val outH: Int) : TextOverlay() {
        private val blank = SpannableString(" ")
        private val shown = SpannableString(c.text).also { s ->
            s.setSpan(ForegroundColorSpan(c.textColor), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            s.setSpan(AbsoluteSizeSpan((c.textSize * outH / 1080f).toInt().coerceAtLeast(8)), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val style = when { c.bold && c.italic -> Typeface.BOLD_ITALIC; c.bold -> Typeface.BOLD; c.italic -> Typeface.ITALIC; else -> Typeface.NORMAL }
            s.setSpan(StyleSpan(style), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        override fun getText(presentationTimeUs: Long): SpannableString {
            val ms = presentationTimeUs / 1000
            return if (ms < c.startMs || ms >= c.endMs) blank else shown
        }

        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = layerSettings(c, presentationTimeUs)
    }
}
