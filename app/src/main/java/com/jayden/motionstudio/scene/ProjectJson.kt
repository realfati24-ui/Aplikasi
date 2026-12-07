package com.jayden.motionstudio.scene

import com.jayden.motionstudio.engine.StackItem
import org.json.JSONArray
import org.json.JSONObject

/** Simpan/muat proyek (format v2). Properti yang tidak dikenal diabaikan; efek dengan ID tak dikenal dilewati lewat resolveName. */
object ProjectJson {
    private fun enc(a: AnimatedFloat) = JSONObject().put("b", a.base.toDouble()).put("k", JSONArray().also { arr ->
        a.keys.forEach { k -> arr.put(JSONObject().put("t", k.timeMs).put("v", k.value.toDouble()).put("i", k.kind.name)
            .put("c", JSONArray(listOf(k.x1.toDouble(), k.y1.toDouble(), k.x2.toDouble(), k.y2.toDouble())))) }
    })

    private fun dec(o: JSONObject?, def: Float): AnimatedFloat {
        if (o == null) return AnimatedFloat(def)
        val keys = ArrayList<Keyframe>()
        val arr = o.optJSONArray("k")
        if (arr != null) for (i in 0 until arr.length()) {
            val k = arr.getJSONObject(i); val c = k.optJSONArray("c")
            keys.add(Keyframe(k.getLong("t"), k.getDouble("v").toFloat(),
                runCatching { InterpKind.valueOf(k.getString("i")) }.getOrDefault(InterpKind.BEZIER),
                c?.optDouble(0, 0.42)?.toFloat() ?: 0.42f, c?.optDouble(1, 0.0)?.toFloat() ?: 0f,
                c?.optDouble(2, 0.58)?.toFloat() ?: 0.58f, c?.optDouble(3, 1.0)?.toFloat() ?: 1f))
        }
        return AnimatedFloat(o.optDouble("b", def.toDouble()).toFloat(), keys)
    }

    fun encode(p: Project): String {
        val ls = JSONArray()
        p.layers.forEach { l ->
            val c = l.content
            ls.put(JSONObject().put("id", l.id).put("name", l.name).put("type", l.type.name)
                .put("s", l.startMs).put("e", l.endMs).put("vis", l.visible).put("lock", l.locked).put("blend", l.blend.name)
                .put("content", JSONObject().put("uri", c.imageUri ?: JSONObject.NULL).put("st", c.stickerRes ?: JSONObject.NULL)
                    .put("text", c.text).put("fs", c.fontSizePx.toDouble()).put("bold", c.fontBold).put("col", c.color)
                    .put("sc", c.strokeColor).put("sw", c.strokeWidthPx.toDouble()).put("shape", c.shape.name)
                    .put("sw0", c.shapeW.toDouble()).put("sh0", c.shapeH.toDouble()))
                .put("px", enc(l.posX)).put("py", enc(l.posY)).put("sx", enc(l.scaleX)).put("sy", enc(l.scaleY))
                .put("rot", enc(l.rotation)).put("op", enc(l.opacity))
                .put("fx", JSONArray().also { a -> l.effects.forEach { e ->
                    a.put(JSONObject().put("k", e.kind.name).put("id", e.refId).put("nm", e.name).put("en", e.enabled).put("int", enc(e.intensity))) } }))
        }
        return JSONObject().put("v", 2).put("name", p.name).put("w", p.width).put("h", p.height).put("fps", p.fps)
            .put("dur", p.durationMs).put("bg", p.bgColor).put("layers", ls).toString()
    }

    fun decode(json: String, resolveName: (StackItem.Kind, String) -> String?, nextUid: () -> Long): Project {
        val o = JSONObject(json)
        val p = Project(o.optString("name", "Proyek"), o.optInt("w", 1080).coerceIn(16, 4096), o.optInt("h", 1920).coerceIn(16, 4096),
            o.optInt("fps", 30).coerceIn(1, 120), o.optLong("dur", 10_000).coerceAtLeast(100), o.optInt("bg", 0xFF080B12.toInt()))
        val ls = o.optJSONArray("layers") ?: JSONArray()
        for (i in 0 until ls.length()) {
            val j = ls.getJSONObject(i)
            val type = runCatching { LayerType.valueOf(j.getString("type")) }.getOrNull() ?: continue
            val c = j.optJSONObject("content") ?: JSONObject()
            val content = LayerContent(
                imageUri = if (c.isNull("uri")) null else c.optString("uri"), stickerRes = if (c.isNull("st")) null else c.optString("st"),
                text = c.optString("text", "Teks"), fontSizePx = c.optDouble("fs", 120.0).toFloat(), fontBold = c.optBoolean("bold", true),
                color = c.optInt("col", -1), strokeColor = c.optInt("sc", 0), strokeWidthPx = c.optDouble("sw", 0.0).toFloat(),
                shape = runCatching { ShapeKind.valueOf(c.getString("shape")) }.getOrDefault(ShapeKind.ROUNDED_RECT),
                shapeW = c.optDouble("sw0", 400.0).toFloat(), shapeH = c.optDouble("sh0", 400.0).toFloat())
            val l = Layer(j.getLong("id"), j.optString("name", "Layer"), type, content, j.optLong("s", 0), j.optLong("e", 5000),
                j.optBoolean("vis", true), j.optBoolean("lock", false),
                runCatching { BlendMode.valueOf(j.getString("blend")) }.getOrDefault(BlendMode.NORMAL))
            fun load(key: String, dst: AnimatedFloat) { val a = dec(j.optJSONObject(key), dst.base); dst.base = a.base; a.keys.forEach { dst.setKey(it.timeMs, it.value, it) } }
            load("px", l.posX); load("py", l.posY); load("sx", l.scaleX); load("sy", l.scaleY); load("rot", l.rotation); load("op", l.opacity)
            val fx = j.optJSONArray("fx")
            if (fx != null) for (n in 0 until fx.length()) {
                val e = fx.getJSONObject(n)
                val kind = runCatching { StackItem.Kind.valueOf(e.getString("k")) }.getOrNull() ?: continue
                val id = e.getString("id"); val nm = resolveName(kind, id) ?: e.optString("nm").ifEmpty { null } ?: continue
                l.effects.add(LayerEffect(nextUid(), kind, id, nm, dec(e.optJSONObject("int"), 1f), e.optBoolean("en", true)))
            }
            p.layers.add(l)
        }
        p.syncIds()
        return p
    }
}
