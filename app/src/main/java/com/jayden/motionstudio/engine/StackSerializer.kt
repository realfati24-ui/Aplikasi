package com.jayden.motionstudio.engine

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

/** Simpan/muat effect stack sebagai JSON. ID bersifat stabil; ID yang tidak dikenal dilewati. */
object StackSerializer {
    private val counter = AtomicLong(1)
    fun nextUid(): Long = counter.getAndIncrement()

    fun encode(list: List<StackItem>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("k", it.kind.name).put("id", it.refId)
                .put("i", it.intensity.toDouble()).put("e", it.enabled))
        }
        return JSONObject().put("v", 1).put("stack", arr).toString()
    }

    /** resolveName(kind, id) -> nama tampilan, atau null jika ID tidak ada di katalog. */
    fun decode(json: String, resolveName: (StackItem.Kind, String) -> String?): List<StackItem> {
        val out = ArrayList<StackItem>()
        val arr = JSONObject(json).getJSONArray("stack")
        for (n in 0 until arr.length()) {
            val o = arr.getJSONObject(n)
            val kind = runCatching { StackItem.Kind.valueOf(o.getString("k")) }.getOrNull() ?: continue
            val id = o.getString("id")
            val name = resolveName(kind, id) ?: continue
            out.add(StackItem(nextUid(), kind, id, name,
                o.optDouble("i", 1.0).toFloat().coerceIn(0f, 1f), o.optBoolean("e", true)))
        }
        return out
    }
}
