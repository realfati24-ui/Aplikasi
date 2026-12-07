package com.jayden.motionstudio.effects

import android.content.Context
import org.json.JSONObject

data class MediaItem(val id: String, val name: String, val group: String, val duration: Float = 0f)

/** Katalog LUT (120), stiker (112), overlay (40), efek suara (60). Data: assets/catalog/*.json. */
object MediaCatalog {
    private val cache = HashMap<String, List<MediaItem>>()

    private fun load(ctx: Context, path: String): List<MediaItem> = synchronized(cache) {
        cache.getOrPut(path) {
            val root = JSONObject(ctx.assets.open(path).bufferedReader().use { it.readText() })
            val arr = root.getJSONArray("items")
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                MediaItem(o.getString("id"), o.getString("name"), o.optString("group"), o.optDouble("duration", 0.0).toFloat())
            }
        }
    }

    fun luts(ctx: Context) = load(ctx, "catalog/luts.json")
    fun stickers(ctx: Context) = load(ctx, "catalog/stickers.json")
    fun overlays(ctx: Context) = load(ctx, "catalog/overlays.json")
    fun sfx(ctx: Context) = load(ctx, "catalog/sfx.json")

    /** Isi file .cube (untuk impor/ekspor LUT). */
    fun lutCube(ctx: Context, id: String): String =
        ctx.assets.open("luts/lut_$id.cube").bufferedReader().use { it.readText() }

    fun stickerRes(ctx: Context, id: String) = ctx.resources.getIdentifier("st_$id", "drawable", ctx.packageName)
    fun overlayRes(ctx: Context, id: String) = ctx.resources.getIdentifier("ov_$id", "drawable", ctx.packageName)
    /** res/raw/sfx_<id>.wav, 22.05 kHz 16-bit mono. */
    fun sfxRes(ctx: Context, id: String) = ctx.resources.getIdentifier("sfx_$id", "raw", ctx.packageName)
}
