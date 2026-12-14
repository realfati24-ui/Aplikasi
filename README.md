# NimeKu 2.0 (Android)

Katalog anime (data AniList) dengan **pemutar video bawaan**, riwayat tonton, koleksi, jadwal tayang, dan tema gelap/terang.
Dibungkus menjadi APK dengan Capacitor. Seluruh ikon memakai SVG (`www/js/core/icons.js`), tanpa emoji.

## Build APK (otomatis di GitHub)
1. Buat repository, unggah seluruh isi folder ini (termasuk `.github`).
2. Tab **Actions** > **Build Android APK** > **Run workflow**.
3. Unduh artifact `nimeku-debug-apk`, pasang `app-debug.apk` di HP.

## Build lokal
```
npm install
npx cap add android
npx cap sync android
cd android && ./gradlew assembleDebug
```

## Struktur
```
www/index.html            pintu masuk
www/css/                  base, layout, components, pages, player
www/js/main.js            navigasi bawah + router
www/js/core/              router, api AniList, store, settings, icons, progress, library
www/js/ui/                card, section, topbar, modal, episodes, paginasi
www/js/pages/             home, list, search, genres, schedule, detail, watch, library, settings
www/js/player/            pemutar (HLS/MP4/YouTube), orientasi layar
www/js/sources/           penyedia sumber video (pola URL, manifest JSON, file lokal)
docs/manifest-contoh.json contoh manifest
```

## Sumber video
Aplikasi tidak membawa sumber video apa pun. Tambahkan sendiri di **Setelan > Sumber video**:
- **Pola URL**, misal `https://server-anda.com/{id}/{ep}.m3u8`. Placeholder: `{id}` ID AniList, `{ep}`, `{ep2}`, `{ep3}`, `{slug}`, `{title}`.
- **Manifest JSON**, lihat `docs/manifest-contoh.json` (kunci = ID AniList, lalu nomor episode; dukung `sub` berkas .vtt dan banyak kualitas).
- **File perangkat**, tombol di halaman tonton untuk memutar video milik sendiri.

Syarat server: HTTPS (atau HTTP, sudah diizinkan), dan header CORS (`Access-Control-Allow-Origin`) untuk HLS/subtitle.
Untuk HLS tanpa internet saat pemutaran, taruh `hls.min.js` di `www/vendor/` (jika tidak ada, dimuat dari CDN jsDelivr).
Format MKV umumnya tidak didukung WebView Android; gunakan MP4 (H.264/AAC) atau HLS.
