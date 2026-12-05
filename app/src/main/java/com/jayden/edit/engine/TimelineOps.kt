package com.jayden.edit.engine

import com.jayden.edit.model.*
import kotlin.math.abs

/** Operasi murni (immutable) pada timeline. Track VIDEO bersifat magnetik (klip selalu berurutan rapat). */
object TimelineOps {
    fun clips(p: Project, t: TrackType): List<Clip> = p.tracks.firstOrNull { it.type == t }?.clips ?: emptyList()

    /** Pastikan semua jenis track ada (project lama dari versi sebelumnya belum punya SHAPE/OVERLAY). */
    fun normalize(p: Project): Project {
        if (TrackType.values().all { t -> p.tracks.any { it.type == t } }) return p
        return p.copy(tracks = TrackType.values().map { t -> p.tracks.firstOrNull { it.type == t } ?: Track(t) })
    }
    fun main(p: Project) = clips(p, TrackType.VIDEO)
    fun all(p: Project) = p.tracks.flatMap { it.clips }
    fun find(p: Project, id: String?) = all(p).firstOrNull { it.id == id }
    fun totalMs(p: Project) = all(p).maxOfOrNull { it.endMs } ?: 0L

    private fun relay(p: Project): Project = p.copy(tracks = p.tracks.map { tr ->
        if (tr.type != TrackType.VIDEO) tr else {
            var cur = 0L
            tr.copy(clips = tr.clips.map { c -> c.copy(startMs = cur).also { cur += it.durMs } })
        }
    })

    private fun mapTracks(p: Project, f: (Track) -> Track): Project = normalize(p).let { q -> relay(q.copy(tracks = q.tracks.map(f))) }

    fun update(p: Project, id: String, f: (Clip) -> Clip) =
        mapTracks(p) { tr -> tr.copy(clips = tr.clips.map { if (it.id == id) f(it) else it }) }

    fun add(p: Project, clip: Clip): Project = mapTracks(p) { tr ->
        if (tr.type != clip.track) tr
        else tr.copy(clips = tr.clips + if (tr.type == TrackType.VIDEO) clip.copy(startMs = tr.clips.sumOf { it.durMs }) else clip)
    }

    /** Sisipkan klip tepat setelah klip [afterId] pada track yang sama. */
    fun insertAfter(p: Project, afterId: String, clip: Clip): Project = mapTracks(p) { tr ->
        val i = tr.clips.indexOfFirst { it.id == afterId }
        if (i < 0 || tr.type != clip.track) tr
        else tr.copy(clips = tr.clips.toMutableList().also { it.add(i + 1, clip) })
    }

    fun remove(p: Project, id: String) = mapTracks(p) { tr -> tr.copy(clips = tr.clips.filter { it.id != id }) }

    fun split(p: Project, id: String, at: Long): Project {
        val c = find(p, id) ?: return p
        if (at <= c.startMs + 50 || at >= c.endMs - 50) return p
        val leftDur = at - c.startMs
        val cut = c.srcInMs + (leftDur * c.speed).toLong()
        val left = c.copy(srcOutMs = cut, trOut = null, keyframes = c.keyframes.mapValues { e -> e.value.filter { it.t <= leftDur } })
        val right = c.copy(
            id = uid(), startMs = at, srcInMs = cut, trIn = null,
            keyframes = c.keyframes.mapValues { e -> e.value.filter { it.t >= leftDur }.map { it.copy(t = it.t - leftDur) } }
        )
        return mapTracks(p) { tr ->
            if (tr.type != c.track) tr
            else tr.copy(clips = tr.clips.flatMap { if (it.id == id) listOf(left, right) else listOf(it) })
        }
    }

    fun duplicate(p: Project, id: String): Project {
        val c = find(p, id) ?: return p
        val copy = c.copy(id = uid(), startMs = c.endMs, trIn = null, trOut = null)
        return mapTracks(p) { tr ->
            if (tr.type != c.track) tr else {
                val i = tr.clips.indexOfFirst { it.id == id }
                tr.copy(clips = tr.clips.toMutableList().also { it.add(i + 1, copy) })
            }
        }
    }

    fun move(p: Project, id: String, newStart: Long): Project {
        val c = find(p, id) ?: return p
        return if (c.track == TrackType.VIDEO) mapTracks(p) { tr ->
            if (tr.type != TrackType.VIDEO) tr else {
                val others = tr.clips.filter { it.id != id }
                val idx = others.count { it.startMs + it.durMs / 2 < newStart + c.durMs / 2 }
                tr.copy(clips = others.toMutableList().also { it.add(idx, c) })
            }
        } else update(p, id) { it.copy(startMs = newStart.coerceAtLeast(0)) }
    }

    /** Trim sisi kiri dengan delta ms (timeline). */
    fun trimStart(p: Project, id: String, delta: Long): Project = update(p, id) { c ->
        val minD = -(c.srcInMs / c.speed).toLong()
        val maxD = maxOf(minD, c.durMs - 100)
        val d = delta.coerceIn(minD, maxD)
        c.copy(srcInMs = c.srcInMs + (d * c.speed).toLong(), startMs = if (c.track == TrackType.VIDEO) c.startMs else c.startMs + d)
    }

    fun trimEnd(p: Project, id: String, delta: Long): Project = update(p, id) { c ->
        var out = c.srcOutMs + (delta * c.speed).toLong()
        if (c.srcLenMs > 0 && !c.isImage) out = out.coerceAtMost(c.srcLenMs)
        c.copy(srcOutMs = out.coerceAtLeast(c.srcInMs + 100))
    }

    /** Magnet ke tepi klip / playhead. */
    fun snap(p: Project, ms: Long, playhead: Long, threshold: Long = 150, ignoreId: String? = null): Long {
        val pts = all(p).filter { it.id != ignoreId }.flatMap { listOf(it.startMs, it.endMs) } + playhead + 0L
        return pts.minByOrNull { abs(it - ms) }?.takeIf { abs(it - ms) <= threshold } ?: ms
    }
}
