package com.jayden.motionstudio.auth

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
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

sealed class AuthResult {
    data class Success(
        val provider: String, val id: String, val name: String?,
        val email: String?, val token: String
    ) : AuthResult()
    data class Failure(val message: String) : AuthResult()
    object Cancelled : AuthResult()
}

/** Semua fungsi di sini TIDAK melempar exception ke UI; hasilnya selalu AuthResult. */
object Auth {

    // ===================== GOOGLE =====================
    suspend fun google(activity: Activity): AuthResult {
        if (!AuthConfig.googleReady) {
            return AuthResult.Failure("Login Google belum dikonfigurasi (GOOGLE_WEB_CLIENT_ID kosong).")
        }
        return try {
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(AuthConfig.GOOGLE_WEB_CLIENT_ID)
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val response = CredentialManager.create(activity).getCredential(activity, request)
            val cred = response.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val g = GoogleIdTokenCredential.createFrom(cred.data)
                AuthResult.Success("google", g.id, g.displayName, g.id, g.idToken)
            } else {
                AuthResult.Failure("Tipe kredensial Google tidak dikenal.")
            }
        } catch (e: GetCredentialCancellationException) {
            AuthResult.Cancelled
        } catch (e: NoCredentialException) {
            AuthResult.Failure("Tidak ada akun Google di perangkat. Tambahkan akun Google lalu coba lagi.")
        } catch (e: GetCredentialException) {
            // Biasanya: SHA-1 / Client ID salah, atau Play Services belum update.
            AuthResult.Failure("Login Google gagal: ${e.type} - ${e.message}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AuthResult.Failure("Login Google error: ${e.message}")
        }
    }

    // ===================== TIKTOK =====================
    private const val PREF = "jayden_auth"

    /** Buka halaman login TikTok di browser. Hasilnya diterima di finishTikTok(). */
    fun startTikTok(activity: Activity): AuthResult? {
        if (!AuthConfig.tiktokReady) {
            return AuthResult.Failure("Login TikTok belum dikonfigurasi (Client Key / Redirect URI / Exchange URL kosong).")
        }
        return try {
            val state = randomString(24)
            val verifier = randomString(64)
            activity.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString("tiktok_state", state)
                .putString("tiktok_verifier", verifier)
                .apply()
            // Catatan: TikTok memakai SHA256 yang di-encode HEX untuk code_challenge. Cek docs terbaru jika berubah.
            val challenge = MessageDigest.getInstance("SHA-256")
                .digest(verifier.toByteArray())
                .joinToString("") { "%02x".format(it) }
            val uri = Uri.parse("https://www.tiktok.com/v2/auth/authorize/").buildUpon()
                .appendQueryParameter("client_key", AuthConfig.TIKTOK_CLIENT_KEY)
                .appendQueryParameter("scope", AuthConfig.TIKTOK_SCOPE)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("redirect_uri", AuthConfig.TIKTOK_REDIRECT_URI)
                .appendQueryParameter("state", state)
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("code_challenge_method", "S256")
                .build()
            activity.startActivity(Intent(Intent.ACTION_VIEW, uri))
            null // null = browser dibuka, tunggu callback
        } catch (e: Throwable) {
            AuthResult.Failure("Tidak bisa membuka login TikTok: ${e.message}")
        }
    }

    /** Panggil dari MainActivity.onCreate / onNewIntent dengan intent.data saat redirect masuk. */
    suspend fun finishTikTok(context: Context, data: Uri?): AuthResult {
        if (data == null) return AuthResult.Failure("Callback TikTok kosong.")
        return try {
            val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            val savedState = prefs.getString("tiktok_state", null)
            val verifier = prefs.getString("tiktok_verifier", null)
            prefs.edit().remove("tiktok_state").remove("tiktok_verifier").apply()

            data.getQueryParameter("error")?.let {
                return if (it == "access_denied") AuthResult.Cancelled
                else AuthResult.Failure("TikTok menolak login: $it")
            }
            val code = data.getQueryParameter("code")
                ?: return AuthResult.Failure("TikTok tidak mengirim code.")
            if (savedState == null || savedState != data.getQueryParameter("state")) {
                return AuthResult.Failure("State TikTok tidak cocok. Coba login lagi.")
            }
            exchangeOnServer(code, verifier ?: "")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AuthResult.Failure("Login TikTok error: ${e.message}")
        }
    }

    private suspend fun exchangeOnServer(code: String, verifier: String): AuthResult =
        withContext(Dispatchers.IO) {
            val conn = URL(AuthConfig.TIKTOK_EXCHANGE_URL).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                val body = JSONObject()
                    .put("code", code)
                    .put("code_verifier", verifier)
                    .put("redirect_uri", AuthConfig.TIKTOK_REDIRECT_URI)
                    .toString()
                conn.outputStream.use { it.write(body.toByteArray()) }
                val ok = conn.responseCode in 200..299
                val text = (if (ok) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: ""
                if (!ok) return@withContext AuthResult.Failure("Server login error ${conn.responseCode}")
                val j = JSONObject(text)
                AuthResult.Success(
                    "tiktok", j.optString("id"), j.optString("name").ifBlank { null },
                    null, j.optString("token")
                )
            } finally {
                conn.disconnect()
            }
        }

    // ===================== TAMU (tanpa kredensial) =====================
    /** Mode tamu lokal: app tetap bisa dipakai walau Google/TikTok belum dikonfigurasi. */
    fun guest(): AuthResult = AuthResult.Success("guest", "guest", "Tamu", null, "")

    // ===================== SIGN OUT =====================
    suspend fun signOut(context: Context) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Throwable) { /* abaikan, jangan crash */ }
    }

    private fun randomString(n: Int): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val r = SecureRandom()
        return buildString { repeat(n) { append(chars[r.nextInt(chars.length)]) } }
    }
}
