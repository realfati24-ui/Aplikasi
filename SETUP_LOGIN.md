# Setup Login Google + TikTok (Jayden Motion Studio)

Yang SUDAH dipasang di project ini:
- Layar login (Google, TikTok, Tamu), sesi tersimpan, tombol Keluar. Semua error login jadi pesan, bukan crash.
- Permission INTERNET, intent-filter App Link TikTok (host/path otomatis dari TIKTOK_REDIRECT_URI), dependency Google Credential Manager.
- Kunci penandatanganan tetap untuk dev: `keystore/jayden-dev.p12`, sehingga SHA-1 sudah pasti dan bisa langsung didaftarkan.
- Server penukar token TikTok: `server/tiktok-exchange/server.js` dan `server/.well-known/assetlinks.json` (sudah berisi SHA-256).

Yang HARUS kamu isi sendiri (hanya bisa dibuat dari akun Google/TikTok milikmu): 4 nilai di `credentials.properties`.

## Sidik jari kunci dev (sudah dihitung)
- Package : `com.jayden.motionstudio`
- SHA-1   : `6A:AC:57:EB:45:FB:BC:3E:DD:43:12:EF:4B:64:3A:0E:84:21:20:2E`
- SHA-256 : `77:C7:B1:6F:AB:13:ED:B4:96:0D:AA:3D:4D:23:AF:64:E7:D7:D6:0B:C4:BA:2F:0E:DC:4C:78:79:4E:FB:9D:5B`
(Debug dan release memakai kunci yang sama. Untuk Play Store, buat keystore sendiri dan daftarkan SHA-1 barunya.)

## A. Google (sekitar 10 menit)
1. console.cloud.google.com > buat project > APIs & Services > OAuth consent screen (isi nama app dan email). Selama masih "Testing", tambahkan emailmu di Test users.
2. Credentials > Create credentials > OAuth client ID:
   - Tipe **Android**: package `com.jayden.motionstudio`, SHA-1 di atas.
   - Tipe **Web application**: tanpa isian lain. Salin Client ID-nya.
3. Tempel Web Client ID ke `GOOGLE_WEB_CLIENT_ID` di `credentials.properties`.

## B. TikTok (butuh domain HTTPS dan server)
1. developers.tiktok.com > Manage apps > buat app > tambahkan produk **Login Kit**, scope `user.info.basic`.
2. Siapkan domain HTTPS (mis. `https://domainkamu.com`) yang menjalankan `server/tiktok-exchange/server.js` di belakang HTTPS
   (Node 18+: `TIKTOK_CLIENT_KEY=... TIKTOK_CLIENT_SECRET=... node server.js`).
3. Di TikTok Developers, isi Redirect URI: `https://domainkamu.com/auth/tiktok`.
4. Isi di `credentials.properties`:
   `TIKTOK_CLIENT_KEY`, `TIKTOK_REDIRECT_URI=https://domainkamu.com/auth/tiktok`, `TIKTOK_EXCHANGE_URL=https://domainkamu.com/exchange`.
   Client Secret hanya di server, JANGAN masuk app.
5. Selama app TikTok belum lolos review, tambahkan akunmu sebagai Target User/Sandbox.

## C. Aktifkan
1. Salin `credentials.properties.template` menjadi `credentials.properties`, isi nilainya.
2. Android Studio: Sync Gradle > Run. Tombol yang kredensialnya masih kosong menampilkan pesan "belum dikonfigurasi", bukan crash.
3. Tombol "Lanjut sebagai Tamu" selalu bisa dipakai.
