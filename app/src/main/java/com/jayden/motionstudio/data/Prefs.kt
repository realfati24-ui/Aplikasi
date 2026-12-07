package com.jayden.motionstudio.data

import android.content.Context
import org.json.JSONObject

/** Penyimpanan ringan: favorit, terbaru, dan "resep" (effect stack bernama). Semua operasi aman terhadap data rusak. */
class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("jayden_motion", Context.MODE_PRIVATE)

    fun favorites(): List<String> = (sp.getString("fav", "") ?: "").split("|").filter { it.isNotEmpty() }
    fun saveFavorites(list: List<String>) { sp.edit().putString("fav", list.joinToString("|")).apply() }

    fun recents(): List<String> = (sp.getString("recent", "") ?: "").split("|").filter { it.isNotEmpty() }
    fun pushRecent(key: String): List<String> {
        val l = ArrayList<String>(); l.add(key)
        recents().forEach { if (it != key && l.size < 60) l.add(it) }
        sp.edit().putString("recent", l.joinToString("|")).apply()
        return l
    }

    /** nama resep -> JSON stack */
    fun recipes(): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        runCatching {
            val o = JSONObject(sp.getString("recipes", "{}") ?: "{}")
            val it = o.keys()
            while (it.hasNext()) { val k = it.next(); out[k] = o.getString(k) }
        }
        return out
    }
    fun saveRecipe(name: String, json: String) {
        val m = recipes(); m[name] = json
        sp.edit().putString("recipes", JSONObject(m as Map<*, *>).toString()).apply()
    }
    fun deleteRecipe(name: String) {
        val m = recipes(); m.remove(name)
        sp.edit().putString("recipes", JSONObject(m as Map<*, *>).toString()).apply()
    }
}
