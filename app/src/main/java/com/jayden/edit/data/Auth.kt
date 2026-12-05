package com.jayden.edit.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Login akun. Semua fungsi mengembalikan null bila sukses, atau pesan error untuk ditampilkan. */
object Auth {
    private var tiktokState = ""

    private fun setAccount(provider: String, name: String, email: String, avatar: String) {
        Prefs.accProvider = provider; Prefs.accName = name; Prefs.accEmail = email; Prefs.accAvatar = avatar
        Prefs.save()
    }

    // ---------------- Google ----------------
    suspend fun google(activity: Activity): String? {
        if (AuthConfig.GOOGLE_WEB_CLIENT_ID.isBlank())
            return tr("Isi GOOGLE_WEB_CLIENT_ID di data/AuthConfig.kt", "Set GOOGLE_WEB_CLIENT_ID in data/AuthConfig.kt")
        return try {
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(AuthConfig.GOOGLE_WEB_CLIENT_ID).build()).build()
            val cred = CredentialManager.create(activity).getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val g = GoogleIdTokenCredential.createFrom(cred.data)
                setAccount("google", g.displayName ?: g.id, g.id, g.profilePictureUri?.toString() ?: "")
                null
            } else tr("Kredensial tidak dikenali", "Unrecognized credential")
        } catch (e: GetCredentialCancellationException) {
            tr("Login dibatalkan", "Sign-in cancelled")
        } catch (e: GetCredentialException) {
            e.message ?: "Google sign-in error"
        } catch (e: Exception) {
            e.message ?: "Google sign-in error"
        }
    }

    // ---------------- TikTok ----------------
    /** Buka halaman otorisasi TikTok di browser. Hasil kembali lewat deep link jaydenedit://auth/tiktok. */
    fun startTikTok(ctx: Context): String? {
        if (AuthConfig.TIKTOK_CLIENT_KEY.isBlank() || AuthConfig.TIKTOK_REDIRECT_URI.isBlank())
            return tr("Isi TIKTOK_CLIENT_KEY & TIKTOK_REDIRECT_URI di data/AuthConfig.kt", "Set TIKTOK_CLIENT_KEY & TIKTOK_REDIRECT_URI in data/AuthConfig.kt")
        tiktokState = UUID.randomUUID().toString().replace("-", "")
        val uri = Uri.parse("https://www.tiktok.com/v2/auth/authorize/").buildUpon()
            .appendQueryParameter("client_key", AuthConfig.TIKTOK_CLIENT_KEY)
            .appendQueryParameter("scope", "user.info.basic")
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", AuthConfig.TIKTOK_REDIRECT_URI)
            .appendQueryParameter("state", tiktokState)
            .build()
        return try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); null
        } catch (e: Exception) { e.message ?: "Tidak ada browser" }
    }

    /** Dipanggil MainActivity saat deep link kembali dari TikTok. */
    suspend fun finishTikTok(uri: Uri): String? {
        uri.getQueryParameter("error")?.let { return uri.getQueryParameter("error_description") ?: it }
        val code = uri.getQueryParameter("code") ?: return tr("Kode otorisasi tidak ada", "Authorization code missing")
        if (tiktokState.isEmpty() || uri.getQueryParameter("state") != tiktokState)
            return tr("State tidak cocok, ulangi login", "State mismatch, please retry")
        tiktokState = ""
        if (AuthConfig.TIKTOK_BACKEND_URL.isBlank())
            return tr("Isi TIKTOK_BACKEND_URL (server penukar token)", "Set TIKTOK_BACKEND_URL (token exchange server)")
        return withContext(Dispatchers.IO) {
            try {
                val conn = URL(AuthConfig.TIKTOK_BACKEND_URL).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"; conn.doOutput = true; conn.connectTimeout = 15000; conn.readTimeout = 15000
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(JSONObject().put("code", code).put("redirect_uri", AuthConfig.TIKTOK_REDIRECT_URI).toString().toByteArray()) }
                if (conn.responseCode !in 200..299) return@withContext "Server: HTTP ${conn.responseCode}"
                val j = JSONObject(conn.inputStream.bufferedReader().readText())
                val name = j.optString("display_name").ifBlank { "TikTok user" }
                setAccount("tiktok", name, j.optString("open_id"), j.optString("avatar_url"))
                null
            } catch (e: Exception) { e.message ?: "TikTok login error" }
        }
    }

    // ---------------- Logout ----------------
    suspend fun signOut(ctx: Context) {
        if (Prefs.accProvider == "google")
            runCatching { CredentialManager.create(ctx).clearCredentialState(ClearCredentialStateRequest()) }
        setAccount("", "", "", "")
    }
}
