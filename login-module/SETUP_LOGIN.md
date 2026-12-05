# Setup Login Jayden Edit (Google + TikTok)

## 1. Ambil SHA-1 keystore
Debug dan release punya SHA-1 BERBEDA. Daftarkan dua-duanya.

    # debug
    keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
    # release
    keytool -list -v -keystore PATH/KEYSTORE-KAMU.jks -alias ALIAS-KAMU

Catatan: kalau APK dipasang dari Google Play dengan Play App Signing, pakai SHA-1 "App signing key"
dari Play Console > Setup > App signing.

## 2. Google
1. console.cloud.google.com > buat project > APIs & Services > OAuth consent screen (isi nama app, email).
2. Credentials > Create Credentials > OAuth client ID:
   - Tipe **Android**: package `com.jayden.edit` + SHA-1 (buat 2x: debug dan release).
   - Tipe **Web application**: tidak perlu isi apa-apa. Salin Client ID-nya.
3. Tempel Web Client ID itu ke `AuthConfig.GOOGLE_WEB_CLIENT_ID`.
4. Selama consent screen masih "Testing", tambahkan email kamu di Test users.

## 3. TikTok
1. developers.tiktok.com > Manage apps > Connect an app.
2. Tambahkan produk **Login Kit**, scope `user.info.basic`.
3. Redirect URI: harus https. Pakai Android App Link di domain kamu, lalu isi `AuthConfig.TIKTOK_REDIRECT_URI`
   (harus persis sama dengan di portal).
4. Isi `TIKTOK_CLIENT_KEY`. **Client Secret JANGAN masuk app.**
5. Buat endpoint server kecil (`TIKTOK_EXCHANGE_URL`) yang menukar `code` ke access token di
   https://open.tiktokapis.com/v2/oauth/token/ memakai Client Secret, lalu membalas {id, name, token}.
6. Selama app TikTok belum di-review, tambahkan akun kamu sebagai Target User/Sandbox.

## 4. Pasang di project
1. Salin `AuthConfig.kt` dan `Auth.kt` ke `app/src/main/java/com/jayden/edit/data/` (timpa yang lama).
2. Dependency di `app/build.gradle(.kts)` (versi sesuaikan yang sudah ada di project):
       androidx.credentials:credentials
       androidx.credentials:credentials-play-services-auth
       com.google.android.libraries.identity.googleid:googleid
3. AndroidManifest: tambahkan intent-filter App Link untuk redirect TikTok pada `MainActivity`:

       <intent-filter android:autoVerify="true">
         <action android:name="android.intent.action.VIEW"/>
         <category android:name="android.intent.category.DEFAULT"/>
         <category android:name="android.intent.category.BROWSABLE"/>
         <data android:scheme="https" android:host="domainkamu.com" android:path="/auth/tiktok"/>
       </intent-filter>
   Dan `android:launchMode="singleTop"` di MainActivity.
4. Di `MainActivity`, di `onCreate` dan `onNewIntent`, kalau `intent.data` ada:
       lifecycleScope.launch { handle(Auth.finishTikTok(this@MainActivity, intent.data)) }
5. Tombol login:
       Google : lifecycleScope.launch { handle(Auth.google(this@MainActivity)) }
       TikTok : Auth.startTikTok(this)?.let { handle(it) }
   `handle(result)` cukup `when(result)` untuk Success / Failure(message tampilkan Toast) / Cancelled.
