package com.jayden.edit.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.jayden.edit.model.Clip
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Menggambar layer Shape ke Bitmap untuk overlay saat ekspor (geometri sama dengan preview Compose). */
object ShapeRender {
    fun bitmap(c: Clip, outW: Int, outH: Int): Bitmap {
        val w = (c.shapeW * outW).toInt().coerceIn(2, 4096)
        val h = (c.shapeH * outH).toInt().coerceIn(2, 4096)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.textColor }
        val wf = w.toFloat(); val hf = h.toFloat()
        when (c.shape) {
            "circle" -> cv.drawOval(RectF(0f, 0f, wf, hf), paint)
            "triangle" -> cv.drawPath(Path().apply { moveTo(wf / 2f, 0f); lineTo(wf, hf); lineTo(0f, hf); close() }, paint)
            "star" -> cv.drawPath(Path().apply {
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 1.0 else 0.45
                    val a = -Math.PI / 2 + i * Math.PI / 5
                    val x = (wf / 2f + cos(a) * r * wf / 2f).toFloat()
                    val y = (hf / 2f + sin(a) * r * hf / 2f).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }, paint)
            else -> { val r = c.corner * min(wf, hf) / 2f; cv.drawRoundRect(RectF(0f, 0f, wf, hf), r, r, paint) }
        }
        return bmp
    }
}
