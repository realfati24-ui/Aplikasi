package com.jayden.motionstudio.effects

import android.content.Context
import android.opengl.GLES20
import org.json.JSONArray
import org.json.JSONObject

/** 500 preset efek. Tiap preset = 1-2 layer; tiap layer memakai salah satu dari 6 shader "family". */
data class FxLayer(
    val family: String,          // grade | glitch | distort | light | style | blur
    val mode: Float,
    val a: FloatArray, val b: FloatArray, val c: FloatArray,
    val col1: FloatArray, val col2: FloatArray
)
data class FxPreset(val id: String, val name: String, val category: String, val layers: List<FxLayer>) {
    /** nama drawable thumbnail (res/drawable-nodpi/fxp_<id>.jpg) */
    val thumbName get() = "fxp_$id"
}

object PresetCatalog {
    // category: WARNA, GLITCH, DISTORSI, CAHAYA, STILISASI, BLUR, KOMBO
    private var cache: List<FxPreset>? = null

    fun all(ctx: Context): List<FxPreset> = cache ?: load(ctx).also { cache = it }
    fun byCategory(ctx: Context, cat: String) = all(ctx).filter { it.category == cat }
    fun search(ctx: Context, q: String) = all(ctx).filter { it.name.contains(q, ignoreCase = true) }

    fun thumbRes(ctx: Context, p: FxPreset): Int =
        ctx.resources.getIdentifier(p.thumbName, "drawable", ctx.packageName)

    fun familyFragment(ctx: Context, family: String): String =
        ctx.assets.open("shaders/family/fx_$family.frag").bufferedReader().use { it.readText() }

    private fun load(ctx: Context): List<FxPreset> {
        val root = JSONObject(ctx.assets.open("presets/presets.json").bufferedReader().use { it.readText() })
        val arr = root.getJSONArray("presets")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ls = o.getJSONArray("layers")
            FxPreset(o.getString("id"), o.getString("name"), o.getString("cat"),
                (0 until ls.length()).map { j ->
                    val l = ls.getJSONObject(j)
                    FxLayer(l.getString("f"), l.getDouble("m").toFloat(),
                        fa(l.getJSONArray("a")), fa(l.getJSONArray("b")), fa(l.getJSONArray("c")),
                        fa(l.getJSONArray("c1")), fa(l.getJSONArray("c2")))
                })
        }
    }
    private fun fa(a: JSONArray) = FloatArray(a.length()) { a.getDouble(it).toFloat() }

    /**
     * Kirim parameter satu layer ke program GL yang sedang aktif (glUseProgram sudah dipanggil).
     * Program dibuat dari common.vert + familyFragment(layer.family). Tekstur uTex di-bind oleh pemanggil.
     * Preset 2 layer: render layer 1 ke FBO, lalu layer 2 dengan hasil layer 1 sebagai uTex.
     */
    fun applyUniforms(program: Int, l: FxLayer, timeSec: Float, intensity: Float, w: Int, h: Int) {
        fun loc(n: String) = GLES20.glGetUniformLocation(program, n)
        GLES20.glUniform1f(loc("uTime"), timeSec)
        GLES20.glUniform1f(loc("uIntensity"), intensity)
        GLES20.glUniform2f(loc("uRes"), w.toFloat(), h.toFloat())
        GLES20.glUniform1f(loc("uMode"), l.mode)
        GLES20.glUniform4fv(loc("uA"), 1, l.a, 0)
        GLES20.glUniform4fv(loc("uB"), 1, l.b, 0)
        GLES20.glUniform4fv(loc("uC"), 1, l.c, 0)
        GLES20.glUniform3fv(loc("uCol1"), 1, l.col1, 0)
        GLES20.glUniform3fv(loc("uCol2"), 1, l.col2, 0)
    }
}
