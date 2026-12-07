package com.jayden.motionstudio.engine

/** Satu entri di effect stack. Urutan list = urutan render. */
data class StackItem(
    val uid: Long,
    val kind: Kind,
    val refId: String,        // id efek (fx_<id>) atau id preset (mis. grade_001)
    val name: String,
    val intensity: Float = 1f, // 0..1
    val enabled: Boolean = true
) {
    enum class Kind { EFFECT, PRESET, LUT, OVERLAY }
}
