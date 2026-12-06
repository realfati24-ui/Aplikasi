package com.jayden.motionstudio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

object ImageLoader {
    /**
     * Decode gambar (EXIF-aware), kecilkan ke maxSide, lalu FLIP vertikal supaya cocok dengan
     * konvensi UV renderer. Dipanggil di background thread.
     */
    /** Coba 1280px; jika gagal (mis. kehabisan memori) ulangi dengan 960px lalu 640px. */
    suspend fun load(ctx: Context, uri: Uri, maxSide: Int = 1280): Bitmap? {
        for (side in listOf(maxSide, 960, 640)) {
            if (side > maxSide) continue
            val b = loadOnce(ctx, uri, side)
            if (b != null) return b
        }
        return null
    }

    private suspend fun loadOnce(ctx: Context, uri: Uri, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val cr = ctx.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@runCatching null
            val orientation = cr.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
            val m = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            }
            val s = min(1f, maxSide.toFloat() / max(raw.width, raw.height))
            m.postScale(s, s)
            m.postScale(1f, -1f) // flip untuk GL
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        }.getOrNull()
    }
}
