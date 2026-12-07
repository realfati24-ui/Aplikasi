package com.jayden.motionstudio.scene

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Transform layer pada satu waktu. Dipakai bersama oleh renderer GL dan overlay gesture di UI, supaya keduanya selalu cocok. */
data class LayerState(
    val posX: Float, val posY: Float, val scaleX: Float, val scaleY: Float,
    val rotationDeg: Float, val opacity: Float
)

fun Layer.stateAt(t: Long) = LayerState(
    posX.valueAt(t), posY.valueAt(t), scaleX.valueAt(t), scaleY.valueAt(t),
    rotation.valueAt(t), opacity.valueAt(t).coerceIn(0f, 1f)
)

object Transform {
    /**
     * Matriks 3x3 kolom-utama (untuk glUniformMatrix3fv, transpose=false) yang memetakan titik lokal
     * (u,v) dalam [-0.5..0.5] (v ke atas) ke clip space. Kanvas: piksel, pusat = (0,0), +Y ke bawah.
     * Rotasi positif = searah jarum jam di layar.
     */
    fun clipMatrix(s: LayerState, bmpW: Int, bmpH: Int, canvasW: Int, canvasH: Int): FloatArray {
        val a = -(s.rotationDeg * PI / 180.0)
        val c = cos(a).toFloat(); val sn = sin(a).toFloat()
        val w = bmpW * s.scaleX; val h = bmpH * s.scaleY
        val hx = canvasW / 2f; val hy = canvasH / 2f
        val a11 = w * c / hx;  val a12 = -h * sn / hx
        val a21 = w * sn / hy; val a22 = h * c / hy
        val tx = s.posX / hx;  val ty = -s.posY / hy
        return floatArrayOf(a11, a21, 0f, a12, a22, 0f, tx, ty, 1f)
    }

    /** Empat sudut layer di koordinat kanvas (piksel, Y ke bawah): kiri-atas, kanan-atas, kanan-bawah, kiri-bawah. */
    fun corners(s: LayerState, bmpW: Int, bmpH: Int): FloatArray {
        val r = s.rotationDeg * PI / 180.0
        val c = cos(r).toFloat(); val sn = sin(r).toFloat()
        val hw = bmpW * s.scaleX / 2f; val hh = bmpH * s.scaleY / 2f
        val local = floatArrayOf(-hw, -hh, hw, -hh, hw, hh, -hw, hh)
        val out = FloatArray(8)
        for (i in 0 until 4) {
            val x = local[i * 2]; val y = local[i * 2 + 1]
            out[i * 2] = x * c - y * sn + s.posX        // Y ke bawah + rotasi CW = matriks rotasi standar
            out[i * 2 + 1] = x * sn + y * c + s.posY
        }
        return out
    }

    /** Apakah titik kanvas (px,py) berada di dalam layer (memperhitungkan rotasi dan skala negatif). */
    fun hit(s: LayerState, bmpW: Int, bmpH: Int, px: Float, py: Float): Boolean {
        val r = -s.rotationDeg * PI / 180.0
        val c = cos(r).toFloat(); val sn = sin(r).toFloat()
        val dx = px - s.posX; val dy = py - s.posY
        val lx = dx * c - dy * sn; val ly = dx * sn + dy * c
        return abs(lx) <= abs(bmpW * s.scaleX) / 2f && abs(ly) <= abs(bmpH * s.scaleY) / 2f
    }
}
