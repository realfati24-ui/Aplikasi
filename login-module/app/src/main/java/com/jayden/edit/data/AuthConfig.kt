package com.jayden.edit.data

/**
 * SEMUA kredensial login diisi di SINI (satu tempat).
 * Jangan taruh Client Secret TikTok di app. Secret hanya boleh ada di server kamu.
 */
object AuthConfig {
    // ---- GOOGLE ----
    // Isi dengan *Web application* Client ID (bukan Android Client ID).
    // Contoh: "1234567890-abcdefg.apps.googleusercontent.com"
    const val GOOGLE_WEB_CLIENT_ID = ""

    // ---- TIKTOK ----
    const val TIKTOK_CLIENT_KEY = ""
    // Harus PERSIS sama dengan Redirect URI di TikTok Developer Portal.
    // TikTok minta https, jadi pakai Android App Link, mis. "https://domainkamu.com/auth/tiktok"
    const val TIKTOK_REDIRECT_URI = ""
    const val TIKTOK_SCOPE = "user.info.basic"
    // Endpoint server kamu yang menukar `code` jadi access token (pakai Client Secret di server).
    // Menerima POST JSON {"code": "...", "code_verifier": "...", "redirect_uri": "..."}
    // dan membalas JSON {"id": "...", "name": "...", "token": "..."}
    const val TIKTOK_EXCHANGE_URL = ""

    val googleReady get() = GOOGLE_WEB_CLIENT_ID.isNotBlank()
    val tiktokReady get() =
        TIKTOK_CLIENT_KEY.isNotBlank() && TIKTOK_REDIRECT_URI.isNotBlank() && TIKTOK_EXCHANGE_URL.isNotBlank()
}
