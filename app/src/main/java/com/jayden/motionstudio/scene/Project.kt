package com.jayden.motionstudio.scene

import java.util.concurrent.atomic.AtomicLong

/** Proyek: kanvas + daftar layer. Urutan list = urutan gambar (index 0 paling bawah). */
class Project(
    var name: String = "Proyek Baru",
    var width: Int = 1080,
    var height: Int = 1920,
    var fps: Int = 30,
    var durationMs: Long = 10_000,
    var bgColor: Int = 0xFF080B12.toInt()
) {
    val layers = ArrayList<Layer>()
    private val ids = AtomicLong(1)
    fun nextId(): Long = ids.getAndIncrement()
    fun syncIds() { ids.set((layers.maxOfOrNull { it.id } ?: 0L) + 1) }

    fun frameMs(): Long = (1000L / fps.coerceAtLeast(1)).coerceAtLeast(1)
    fun snapToFrame(t: Long): Long { val f = frameMs(); return (t / f) * f }

    fun add(l: Layer) { layers.add(l); if (l.endMs > durationMs) durationMs = l.endMs }
    fun remove(id: Long) { layers.removeAll { it.id == id } }
    fun find(id: Long) = layers.firstOrNull { it.id == id }

    fun moveLayer(id: Long, delta: Int) {
        val i = layers.indexOfFirst { it.id == id }; if (i < 0) return
        val j = (i + delta).coerceIn(0, layers.size - 1); if (i == j) return
        val l = layers.removeAt(i); layers.add(j, l)
    }

    /** Pisahkan layer di waktu t menjadi dua klip. Keyframe disalin; nilai di titik potong dipertahankan. */
    fun split(id: Long, t: Long): Layer? {
        val a = find(id) ?: return null
        if (t <= a.startMs + Layer.MIN_CLIP_MS || t >= a.endMs - Layer.MIN_CLIP_MS) return null
        val b = Layer(nextId(), a.name + " (2)", a.type, a.content, t, a.endMs, a.visible, a.locked, a.blend)
        fun copyProp(src: AnimatedFloat, dst: AnimatedFloat) {
            dst.base = src.base
            if (src.isAnimated) {
                val v = src.valueAt(t)
                dst.setKey(t, v)
                src.keys.filter { it.timeMs > t }.forEach { dst.setKey(it.timeMs, it.value, it) }
            }
        }
        a.properties().zip(b.properties()).forEach { (p, q) -> copyProp(p.second, q.second) }
        a.effects.forEach { e ->
            val ne = LayerEffect(e.uid + 1_000_000L * b.id, e.kind, e.refId, e.name, AnimatedFloat(e.intensity.base), e.enabled)
            copyProp(e.intensity, ne.intensity); b.effects.add(ne)
        }
        a.endMs = t
        layers.add(layers.indexOf(a) + 1, b)
        return b
    }

    fun duplicate(id: Long): Layer? {
        val a = find(id) ?: return null
        val b = Layer(nextId(), a.name + " salinan", a.type, a.content, a.startMs, a.endMs, a.visible, false, a.blend)
        a.properties().zip(b.properties()).forEach { (p, q) -> q.second.base = p.second.base; p.second.keys.forEach { k -> q.second.setKey(k.timeMs, k.value, k) } }
        a.effects.forEach { e ->
            val ne = LayerEffect(e.uid + 1_000_000L * b.id, e.kind, e.refId, e.name, e.intensity.copyDeep(), e.enabled)
            b.effects.add(ne)
        }
        layers.add(layers.indexOf(a) + 1, b)
        return b
    }
}
