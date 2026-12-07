package com.jayden.motionstudio.scene

import com.jayden.motionstudio.animation.Easing

/** Jenis interpolasi dari keyframe ini menuju keyframe berikutnya. */
enum class InterpKind { LINEAR, HOLD, BEZIER }

/**
 * Satu keyframe. Untuk BEZIER, (x1,y1,x2,y2) adalah kurva cubic-bezier segmen yang DIMULAI di keyframe ini
 * (sama seperti graph editor Alight Motion: kurva menempel di keyframe awal segmen).
 */
data class Keyframe(
    val timeMs: Long,
    val value: Float,
    val kind: InterpKind = InterpKind.BEZIER,
    val x1: Float = 0.42f, val y1: Float = 0f, val x2: Float = 0.58f, val y2: Float = 1f
)

/**
 * Properti yang bisa dianimasikan. Tanpa keyframe -> nilai konstan [base].
 * Dengan 1 keyframe -> nilai keyframe itu di semua waktu. Keyframe selalu terurut menurut waktu, tanpa waktu kembar.
 */
class AnimatedFloat(var base: Float, keys: List<Keyframe> = emptyList()) {
    private val _keys = ArrayList<Keyframe>(keys.sortedBy { it.timeMs })
    val keys: List<Keyframe> get() = _keys
    val isAnimated: Boolean get() = _keys.isNotEmpty()

    fun valueAt(timeMs: Long): Float {
        if (_keys.isEmpty()) return base
        if (timeMs <= _keys.first().timeMs) return _keys.first().value
        if (timeMs >= _keys.last().timeMs) return _keys.last().value
        // binary search segmen
        var lo = 0; var hi = _keys.size - 1
        while (hi - lo > 1) { val mid = (lo + hi) ushr 1; if (_keys[mid].timeMs <= timeMs) lo = mid else hi = mid }
        val a = _keys[lo]; val b = _keys[hi]
        val span = (b.timeMs - a.timeMs).toFloat()
        if (span <= 0f) return b.value
        val t = (timeMs - a.timeMs) / span
        val e = when (a.kind) {
            InterpKind.HOLD -> return a.value
            InterpKind.LINEAR -> t
            InterpKind.BEZIER -> Easing.cubicBezier(a.x1, a.y1, a.x2, a.y2, t)
        }
        return a.value + (b.value - a.value) * e
    }

    /** Tambah keyframe, atau ganti nilai jika sudah ada keyframe di waktu yang sama (toleransi 1 ms). */
    fun setKey(timeMs: Long, value: Float, template: Keyframe? = null) {
        val i = _keys.indexOfFirst { kotlin.math.abs(it.timeMs - timeMs) <= 1 }
        if (i >= 0) { _keys[i] = _keys[i].copy(value = value); return }
        val k = (template ?: Keyframe(timeMs, value)).copy(timeMs = timeMs, value = value)
        val at = _keys.indexOfFirst { it.timeMs > timeMs }
        if (at < 0) _keys.add(k) else _keys.add(at, k)
    }

    fun removeKeyAt(timeMs: Long): Boolean {
        val i = _keys.indexOfFirst { kotlin.math.abs(it.timeMs - timeMs) <= 1 }
        if (i < 0) return false
        _keys.removeAt(i); return true
    }

    fun keyIndexAt(timeMs: Long, tolMs: Long = 1): Int = _keys.indexOfFirst { kotlin.math.abs(it.timeMs - timeMs) <= tolMs }

    fun updateKey(index: Int, k: Keyframe) { if (index in _keys.indices) _keys[index] = k }

    /** Geser keyframe ke waktu baru; urutan dipertahankan (tidak boleh melewati tetangga). */
    fun moveKey(index: Int, newTimeMs: Long) {
        if (index !in _keys.indices) return
        val lo = if (index > 0) _keys[index - 1].timeMs + 1 else 0L
        val hi = if (index < _keys.size - 1) _keys[index + 1].timeMs - 1 else Long.MAX_VALUE
        _keys[index] = _keys[index].copy(timeMs = newTimeMs.coerceIn(lo, hi))
    }

    /** Geser semua keyframe (dipakai saat klip layer digeser di timeline). */
    fun shiftAll(deltaMs: Long) { for (i in _keys.indices) _keys[i] = _keys[i].copy(timeMs = (_keys[i].timeMs + deltaMs).coerceAtLeast(0)) }

    fun copyDeep(): AnimatedFloat = AnimatedFloat(base, _keys.toList())
}
