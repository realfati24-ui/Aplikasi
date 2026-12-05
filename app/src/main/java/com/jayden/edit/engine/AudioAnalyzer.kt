package com.jayden.edit.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.sqrt

/** Dekode audio -> waveform + deteksi beat (lonjakan energi terhadap rata-rata lokal). */
object AudioAnalyzer {
    data class Result(val waveform: List<Float>, val beatsMs: List<Long>)
    private const val WIN_MS = 25

    suspend fun analyze(ctx: Context, uri: Uri, maxMs: Long = 600_000): Result = withContext(Dispatchers.Default) {
        val ex = MediaExtractor()
        var codecRef: MediaCodec? = null
        try {
            ex.setDataSource(ctx, uri, null)
            val idx = (0 until ex.trackCount).firstOrNull {
                ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return@withContext Result(emptyList(), emptyList())
            ex.selectTrack(idx)
            val fmt = ex.getTrackFormat(idx)
            val sr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codecRef = codec
            codec.configure(fmt, null, null, 0); codec.start()
            val info = MediaCodec.BufferInfo()
            val energies = ArrayList<Float>()
            val win = sr * ch * WIN_MS / 1000
            var acc = 0.0; var n = 0; var eos = false; var done = false
            var guard = 0
            while (!done && guard++ < 400_000) {
                if (!eos) {
                    val i = codec.dequeueInputBuffer(5000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i) ?: continue
                        val sz = ex.readSampleData(buf, 0)
                        if (sz < 0 || ex.sampleTime / 1000 > maxMs) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); eos = true
                        } else { codec.queueInputBuffer(i, 0, sz, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 5000)
                if (o >= 0) {
                    val ob = codec.getOutputBuffer(o)
                    if (ob == null) { codec.releaseOutputBuffer(o, false); continue }
                    ob.position(info.offset); ob.limit(info.offset + info.size)
                    val sb = ob.order(ByteOrder.nativeOrder()).asShortBuffer()
                    while (sb.hasRemaining()) {
                        val s = sb.get() / 32768.0
                        acc += s * s; n++
                        if (n >= win) { energies.add(sqrt(acc / n).toFloat()); acc = 0.0; n = 0 }
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) done = true
                }
            }
            codec.stop(); codec.release(); codecRef = null

            val beats = ArrayList<Long>()
            val r = 20; var last = -1000L
            for (i in energies.indices) {
                val lo = (i - r).coerceAtLeast(0); val hi = (i + r).coerceAtMost(energies.lastIndex)
                val avg = energies.subList(lo, hi + 1).average().toFloat()
                val e = energies[i]
                val isPeak = e > 1.45f * avg && e > 0.03f &&
                    e >= energies.getOrElse(i - 1) { 0f } && e >= energies.getOrElse(i + 1) { 0f }
                val t = i.toLong() * WIN_MS
                if (isPeak && t - last >= 250) { beats.add(t); last = t }
            }
            val mx = (energies.maxOrNull() ?: 1f).coerceAtLeast(1e-4f)
            val bucket = (energies.size / 300).coerceAtLeast(1)
            val wave = energies.chunked(bucket).map { (it.maxOrNull() ?: 0f) / mx }
            Result(wave, beats)
        } catch (e: Exception) {
            Result(emptyList(), emptyList())
        } finally {
            runCatching { codecRef?.release() }
            ex.release()
        }
    }
}
