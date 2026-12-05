package com.jayden.edit.data

/**
 * ISI NILAI INI SEBELUM BUILD (tanpa ini tombol login menampilkan petunjuk, tidak crash).
 *
 * GOOGLE_WEB_CLIENT_ID : Google Cloud Console -> APIs & Services -> Credentials -> OAuth client ID tipe "Web application".
 *   Wajib juga membuat OAuth client tipe "Android" (package com.jayden.edit + SHA-1 keystore yang dipakai build).
 * TIKTOK_CLIENT_KEY    : developers.tiktok.com -> app Anda -> Login Kit -> Client key.
 * TIKTOK_REDIRECT_URI  : URL https milik Anda (didaftarkan di app TikTok), mis. https://api.domainanda.com/tiktok/callback.
 *                        Halaman itu harus mengalihkan ke jaydenedit://auth/tiktok?code=..&state=.. (lihat backend-example/).
 * TIKTOK_BACKEND_URL   : endpoint POST di server Anda yang menukar `code` -> profil (client secret TikTok TIDAK boleh ada di aplikasi).
 */
object AuthConfig {
    val GOOGLE_WEB_CLIENT_ID: String = ""
    val TIKTOK_CLIENT_KEY: String = ""
    val TIKTOK_REDIRECT_URI: String = ""
    val TIKTOK_BACKEND_URL: String = ""
}
