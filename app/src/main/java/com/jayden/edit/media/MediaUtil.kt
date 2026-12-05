package com.jayden.edit.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import com.jayden.edit.model.Clip
import com.jayden.edit.model.TrackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object MediaUtil {
    data class Info(val isImage: Boolean, val isAudio: Boolean, val durMs: Long, val w: Int, val h: Int, val name: String)

    fun probe(ctx: Context, uri: Uri): Info {
        val type = ctx.contentResolver.getType(uri) ?: ""
        val name = displayName(ctx, uri)
        if (type.startsWith("image/")) {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            runCatching { ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } }
            return Info(true, false, 3000, o.outWidth, o.outHeight, name)
        }
        val mr = MediaMetadataRetriever()
        return try {
            mr.setDataSource(ctx, uri)
            val dur = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3000
            var w = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            var h = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
            Info(false, type.startsWith("audio/") || w == 0, dur, w, h, name)
        } catch (e: Exception) { Info(false, type.startsWith("audio/"), 3000, 0, 0, name) } finally { mr.release() }
    }

    /** Nama file asli (DISPLAY_NAME) bila tersedia. */
    fun displayName(ctx: Context, uri: Uri): String {
        runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0) c.getString(i)?.let { return it }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "media"
    }

    /** MIME gambar untuk Media3 (wajib agar gambar dikenali, termasuk URI file:// hasil Freeze Frame). */
    fun imageMime(ctx: Context, uri: String): String {
        val fromResolver = runCatching { ctx.contentResolver.getType(Uri.parse(uri)) }.getOrNull()
        if (fromResolver != null && fromResolver.startsWith("image/")) return fromResolver
        return when (uri.substringAfterLast('.', "").lowercase()) {
            "png" -> "image/png"; "webp" -> "image/webp"; "gif" -> "image/gif"; "bmp" -> "image/bmp"; else -> "image/jpeg"
        }
    }

    fun toClip(ctx: Context, uri: Uri): Clip {
        val i = probe(ctx, uri)
        val track = if (i.isAudio) TrackType.AUDIO else TrackType.VIDEO
        return Clip(track = track, uri = uri.toString(), name = i.name, isImage = i.isImage,
            srcLenMs = if (i.isImage) 0 else i.durMs, srcOutMs = i.durMs)
    }

    /** Simpan frame video pada ms tertentu sebagai gambar permanen (Freeze Frame). */
    fun extractFrame(ctx: Context, uri: String, ms: Long): String? {
        val mr = MediaMetadataRetriever()
        return try {
            mr.setDataSource(ctx, Uri.parse(uri))
            val bmp = mr.getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST) ?: return null
            val f = File(ctx.filesDir, "freeze_${System.currentTimeMillis()}.jpg")
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            Uri.fromFile(f).toString()
        } catch (e: Exception) { null } finally { mr.release() }
    }

    /** Salin hasil export ke Galeri (Movies/JaydenEdit). */
    fun saveToGallery(ctx: Context, file: File, name: String): Uri? {
        val cv = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "$name.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/JaydenEdit")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "JaydenEdit").apply { mkdirs() }
                put(MediaStore.Video.Media.DATA, File(dir, "$name.mp4").absolutePath)
            }
        }
        val uri = ctx.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv) ?: return null
        ctx.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        if (Build.VERSION.SDK_INT >= 29) {
            ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        }
        return uri
    }
}

object ThumbCache {
    private val cache = LruCache<String, Bitmap>(60)
    suspend fun load(ctx: Context, uri: String, isImage: Boolean, ms: Long = 0): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$uri@$ms"
        cache.get(key)?.let { return@withContext it }
        val b: Bitmap? = try {
            if (isImage) {
                val o = BitmapFactory.Options().apply { inSampleSize = 4 }
                ctx.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it, null, o) }
            } else {
                val mr = MediaMetadataRetriever()
                try {
                    mr.setDataSource(ctx, Uri.parse(uri))
                    mr.getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?.let { Bitmap.createScaledBitmap(it, 320, (320f * it.height / it.width).toInt().coerceAtLeast(1), true) }
                } finally { mr.release() }
            }
        } catch (e: Throwable) { null }
        b?.also { cache.put(key, it) }
    }
}
