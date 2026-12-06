package com.jayden.motionstudio.auth

import android.net.Uri
import com.jayden.motionstudio.BuildConfig

/** Nilai berasal dari credentials.properties (lihat credentials.properties.template). Tidak perlu edit kode. */
object AuthConfig {
    val GOOGLE_WEB_CLIENT_ID: String = BuildConfig.GOOGLE_WEB_CLIENT_ID
    val TIKTOK_CLIENT_KEY: String = BuildConfig.TIKTOK_CLIENT_KEY
    val TIKTOK_REDIRECT_URI: String = BuildConfig.TIKTOK_REDIRECT_URI
    val TIKTOK_EXCHANGE_URL: String = BuildConfig.TIKTOK_EXCHANGE_URL
    const val TIKTOK_SCOPE = "user.info.basic"

    val googleReady get() = GOOGLE_WEB_CLIENT_ID.isNotBlank()
    val tiktokReady get() =
        TIKTOK_CLIENT_KEY.isNotBlank() && TIKTOK_REDIRECT_URI.startsWith("https://") && TIKTOK_EXCHANGE_URL.startsWith("http")

    /** Apakah uri ini callback login TikTok kita? */
    fun isTikTokCallback(uri: Uri): Boolean {
        val r = Uri.parse(TIKTOK_REDIRECT_URI)
        return uri.scheme == r.scheme && uri.host == r.host && uri.path == r.path
    }
}
