# NimeKu 3.0 (Android)

Aplikasi anime (data katalog AniList) dengan pemutar bawaan, komunitas, akun, unduhan offline, Premium, dan admin dashboard.
Seluruh ikon memakai SVG buatan sendiri (`www/js/core/icons.js`), tanpa emoji.

**Mulai dari sini:** `docs/PANDUAN-SERVER.md` (membuat server, admin, video, Premium, iklan).

## Isi proyek
```
www/                 aplikasi (HTML/CSS/JS modular, dibungkus Capacitor)
  js/core            router, api AniList, setelan, i18n, ikon, progres, koleksi
  js/cloud           klien Supabase: login, sinkronisasi, komunitas, iklan, konfigurasi
  js/pages           beranda, cari, detail, tonton, forum, profil, unduhan, premium, dll.
  js/player          pemutar (HLS/MP4/YouTube), kualitas, subtitle, skip, PiP
  js/downloads       unduhan offline (Range, jeda/lanjut)
  js/notify          notifikasi lokal terjadwal
backend/schema.sql   database Supabase (tabel, RLS, trigger, fungsi)
admin/               admin dashboard (situs statis)
scripts/             patch-android.py (PiP, deep link, izin), make-hls.sh (ffmpeg)
docs/                panduan dan contoh manifest
.github/workflows    build APK otomatis
```

## Build APK
1. Isi `www/js/config.js` (lihat panduan Bagian 2). Tanpa ini aplikasi tetap jalan, hanya fitur server yang nonaktif.
2. Unggah ke GitHub, lalu Actions > Build Android APK > Run workflow. Unduh artifact `nimeku-debug-apk`.

Lokal: `npm install && npx cap add android && python3 scripts/patch-android.py && npx cap sync android && cd android && ./gradlew assembleDebug`

## Fitur yang sengaja belum ada
Pembayaran otomatis Google Play Billing, notifikasi push (FCM), dan notifikasi "anime baru rilis". Lihat panduan Bagian 9 dan 11.
