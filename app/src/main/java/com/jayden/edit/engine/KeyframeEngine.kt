package com.jayden.edit.engine

import com.jayden.edit.model.Easing
import com.jayden.edit.model.Keyframe

object KeyframeEngine {
    /** Nilai properti pada waktu t (ms relatif klip). */
    fun value(kfs: List<Keyframe>?, t: Long, default: Float): Float {
        if (kfs.isNullOrEmpty()) return default
        val k = if (kfs.size > 1) kfs.sortedBy { it.t } else kfs
        if (t <= k.first().t) return k.first().v
        if (t >= k.last().t) return k.last().v
        var i = 0
        while (i < k.size - 2 && t >= k[i + 1].t) i++
        val a = k[i]; val b = k[i + 1]
        val p = (t - a.t).toFloat() / (b.t - a.t).coerceAtLeast(1)
        return a.v + (b.v - a.v) * ease(a, p)
    }

    fun ease(a: Keyframe, p: Float): Float = when (a.easing) {
        Easing.LINEAR -> p
        Easing.EASE_IN -> bezier(0.42f, 0f, 1f, 1f, p)
        Easing.EASE_OUT -> bezier(0f, 0f, 0.58f, 1f, p)
        Easing.EASE_IN_OUT -> bezier(0.42f, 0f, 0.58f, 1f, p)
        Easing.BEZIER -> bezier(a.bz.getOrElse(0) { .25f }, a.bz.getOrElse(1) { .1f }, a.bz.getOrElse(2) { .25f }, a.bz.getOrElse(3) { 1f }, p)
    }

    /** Cubic bezier ala CSS: cari parameter s sehingga x(s)=p, kembalikan y(s). */
    fun bezier(x1: Float, y1: Float, x2: Float, y2: Float, p: Float): Float {
        fun f(a: Float, b: Float, s: Float): Float { val u = 1 - s; return 3 * u * u * s * a + 3 * u * s * s * b + s * s * s }
        var lo = 0f; var hi = 1f
        repeat(20) { val m = (lo + hi) / 2; if (f(x1, x2, m) < p) lo = m else hi = m }
        return f(y1, y2, (lo + hi) / 2)
    }

    fun upsert(list: List<Keyframe>?, kf: Keyframe): List<Keyframe> =
        ((list ?: emptyList()).filter { it.t != kf.t } + kf).sortedBy { it.t }

    fun remove(list: List<Keyframe>?, t: Long, tol: Long = 120): List<Keyframe> =
        (list ?: emptyList()).filter { kotlin.math.abs(it.t - t) > tol }

    fun nearest(list: List<Keyframe>?, t: Long, tol: Long = 120): Keyframe? =
        list?.minByOrNull { kotlin.math.abs(it.t - t) }?.takeIf { kotlin.math.abs(it.t - t) <= tol }
}
