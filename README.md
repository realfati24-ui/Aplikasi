# Vexmera Android

Aplikasi ini membungkus `www/index.html` (Vexmera) menjadi APK dengan Capacitor.

## Cara paling mudah: build otomatis di GitHub (tanpa install apa pun)
1. Buat repository baru di GitHub, lalu upload semua isi folder ini
   (termasuk folder `.github`).
2. Buka tab **Actions** → workflow **Build Android APK** → **Run workflow**
   (atau otomatis jalan setiap push ke `main`).
3. Setelah hijau (sekitar 5-8 menit), buka run-nya, unduh artifact
   **vexmera-debug-apk**, ekstrak, lalu pasang `app-debug.apk` di HP.
   Aktifkan "Pasang dari sumber tidak dikenal" bila diminta.

## Build lokal (butuh Node 20, JDK 17, Android SDK)
```
npm install
npx cap add android
# tambahkan izin RECORD_AUDIO di android/app/src/main/AndroidManifest.xml
npx cap sync android
cd android && ./gradlew assembleDebug
```
APK: `android/app/build/outputs/apk/debug/app-debug.apk`

## Mengubah isi aplikasi
Edit `www/index.html`, push lagi, lalu build ulang.

## Catatan
- APK debug cukup untuk dipakai pribadi. Untuk Play Store perlu APK/AAB release
  yang ditandatangani (keystore sendiri).
- Tombol "Simpan atau Bagikan Gambar" memakai plugin Filesystem dan Share
  (sudah termasuk) lewat lembar bagikan Android.
