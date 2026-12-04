package com.jayden.edit.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.jayden.edit.engine.TimelineOps
import com.jayden.edit.model.Clip
import com.jayden.edit.model.Project
import com.jayden.edit.model.TrackType

/** Pemutar preview: playlist track VIDEO + player audio yang disinkronkan. Efek GL sama dengan export. */
@UnstableApi
class Preview(private val ctx: Context) {
    val player: ExoPlayer = ExoPlayer.Builder(ctx).build()
    private val audio: ExoPlayer = ExoPlayer.Builder(ctx).build()
    private var items: List<Clip> = emptyList()
    private var sig: List<String> = emptyList()
    private var audioId: String? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = applyFx(player.currentMediaItemIndex)
        })
    }

    private fun mediaItem(c: Clip): MediaItem {
        val b = MediaItem.Builder().setUri(Uri.parse(c.uri)).setMediaId(c.id)
        if (c.isImage) {
            ctx.contentResolver.getType(Uri.parse(c.uri))?.let { b.setMimeType(it) }
            b.setImageDurationMs(c.durMs)
        } else b.setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.srcInMs).setEndPositionMs(c.srcOutMs).build()
        )
        return b.build()
    }

    fun setQuality(h: Int) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setMaxVideoSize(h * 16 / 9, h).build()
    }

    fun load(p: Project) {
        val main = TimelineOps.main(p)
        val newSig = main.map { "${it.id}|${it.uri}|${it.srcInMs}|${it.srcOutMs}" }
        val pos = positionMs()
        val rebuild = newSig != sig
        items = main
        if (rebuild) {
            sig = newSig
            player.setMediaItems(main.map(::mediaItem)); player.prepare()
            if (main.isNotEmpty()) seek(pos)
        }
        applyFx(player.currentMediaItemIndex)
    }

    private fun applyFx(i: Int) {
        val c = items.getOrNull(i) ?: return
        player.setVideoEffects(ClipFx.build(c, export = false))
        if (player.playbackParameters.speed != c.speed) player.playbackParameters = PlaybackParameters(c.speed)
        player.volume = if (c.muted) 0f else c.volume.coerceIn(0f, 1f)
    }

    fun positionMs(): Long {
        val c = items.getOrNull(player.currentMediaItemIndex) ?: return 0
        return c.startMs + (player.currentPosition / c.speed).toLong()
    }

    fun seek(ms: Long) {
        if (items.isEmpty()) return
        val i = items.indexOfFirst { ms >= it.startMs && ms < it.endMs }.let { if (it < 0) items.lastIndex else it }
        val c = items[i]
        player.seekTo(i, ((ms - c.startMs) * c.speed).toLong().coerceAtLeast(0))
        audioId = null
    }

    fun play() { if (items.isNotEmpty()) player.play() }
    fun pause() { player.pause(); audio.pause() }
    fun ended() = player.playbackState == Player.STATE_ENDED

    fun syncAudio(p: Project, ms: Long, playing: Boolean) {
        val c = TimelineOps.clips(p, TrackType.AUDIO).firstOrNull { ms >= it.startMs && ms < it.endMs }
        if (c == null) { if (audio.isPlaying) audio.pause(); audioId = null; return }
        if (audioId != c.id) {
            audioId = c.id
            audio.setMediaItem(mediaItem(c)); audio.prepare()
            audio.seekTo(((ms - c.startMs) * c.speed).toLong())
        }
        if (audio.playbackParameters.speed != c.speed) audio.playbackParameters = PlaybackParameters(c.speed)
        val rel = ms - c.startMs
        var v = if (c.muted) 0f else c.volume
        if (c.fadeInMs > 0 && rel < c.fadeInMs) v *= rel.toFloat() / c.fadeInMs
        if (c.fadeOutMs > 0 && c.durMs - rel < c.fadeOutMs) v *= (c.durMs - rel).toFloat() / c.fadeOutMs
        audio.volume = v.coerceIn(0f, 1f)
        audio.playWhenReady = playing
    }

    fun release() { player.release(); audio.release() }
}
