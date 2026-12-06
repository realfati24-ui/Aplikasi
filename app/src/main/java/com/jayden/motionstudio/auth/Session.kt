package com.jayden.motionstudio.auth

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow

/** Profil singkat pengguna yang login. Token TIDAK disimpan di perangkat. */
data class UserSession(val provider: String, val id: String, val name: String?, val email: String?) {
    val label: String get() = name ?: email ?: if (provider == "guest") "Tamu" else id
}

object SessionStore {
    private const val PREF = "jayden_session"
    fun save(ctx: Context, s: UserSession) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("provider", s.provider).putString("id", s.id)
            .putString("name", s.name).putString("email", s.email).apply()
    }
    fun load(ctx: Context): UserSession? {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val provider = p.getString("provider", null) ?: return null
        return UserSession(provider, p.getString("id", "") ?: "", p.getString("name", null), p.getString("email", null))
    }
    fun clear(ctx: Context) { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply() }
}

/** Jembatan callback App Link TikTok dari Activity ke UI. */
object AuthBus {
    val callback = MutableStateFlow<Uri?>(null)
}
