# Jayden Edit (Android, Kotlin + Compose + Media3)

Buka di **Android Studio (Koala+)**, Sync Gradle, jalankan di Android 8.0+ (API 26+). Disarankan perangkat fisik.
CI: push ke GitHub -> workflow `Build JaydenEdit APK` menghasilkan APK debug + release (release ditandatangani key debug).

## Struktur
- `model/` Project, Track, Clip (kini + pitch), Keyframe
- `engine/` TimelineOps, KeyframeEngine, AudioAnalyzer (waveform + beat)
- `media/` GlFx (shader GLSL, 29 mode), ClipFx, Preview, ExportEngine, MediaUtil
- `data/` Room, ProjectRepository, Prefs (+inbox), Templates, Notifier
- `ui/` Splash, Onboarding, Home, Template, Inbox, Asset, Editor, Efek, Export, Settings, Premium

## Yang berfungsi (v3.1)
Editor: play/seek, split, trim kiri/kanan ke playhead, trim handle, duplikat, hapus, freeze frame, flip, rotasi 90°,
mute, **pisah audio**, kecepatan, **pitch**, volume/fade, transform sadar-aspek (posisi/skala/rotasi/flip), teks & stiker
(drag langsung di preview), keyframe + easing/bezier, efek (25, termasuk motion blur, lens flare, partikel, sepia, sketsa),
filter, transisi, potong di beat, undo/redo, autosave + simpan saat keluar. Asset library bisa dipakai di editor.
Beranda: cari, duplikat, rename, hapus (konfirmasi), backup `.jedit` (pilih lokasi), impor. Inbox mencatat hasil ekspor.
Ekspor: MP4 H.264/H.265, watermark, notifikasi selesai, simpan ke Galeri, putar/bagikan.

## Layer & animasi ala editor motion (v3.3)
- **Layer baru**: Shape (kotak/lingkaran/segitiga/bintang, warna, ukuran, sudut) dan Gambar overlay (PiP gambar), tab **Layer**.
  Keduanya punya posisi/skala/rotasi/opacity + keyframe, dan ikut diekspor (urutan z: overlay -> shape -> teks).
- **Gizmo di preview**: pilih layer lalu geser (posisi), cubit (skala), dua jari memutar (rotasi). Jika properti sudah
  punya keyframe, gerakan otomatis membuat/menggeser keyframe di playhead (auto-keyframe).
- **Graph editor keyframe**: seret titik untuk mengubah waktu dan nilai; easing linear/ease/bezier.
- Project lama otomatis dimigrasi (track Shape/Overlay ditambahkan saat dibuka).

## Login Google & TikTok (v3.2)
Layar Login muncul setelah onboarding (bisa dilewati); akun tampil & bisa keluar di tab Profil.
**Wajib diisi dulu di `data/AuthConfig.kt`** — tanpa itu tombol hanya menampilkan petunjuk.
- **Google**: buat OAuth client "Web application" (isi `GOOGLE_WEB_CLIENT_ID`) + client "Android"
  (package `com.jayden.edit` + SHA-1 keystore build; APK release memakai debug key, jadi pakai SHA-1 debug).
- **TikTok**: daftarkan app di developers.tiktok.com (Login Kit, scope `user.info.basic`), isi `TIKTOK_CLIENT_KEY`,
  `TIKTOK_REDIRECT_URI` (https), dan `TIKTOK_BACKEND_URL`. Penukaran `code` -> profil butuh client secret, jadi dilakukan
  di server Anda: lihat `backend-example/server.js`. Aplikasi menerima hasil lewat deep link `jaydenedit://auth/tiktok`.
- Belum diuji (tanpa kredensial & compiler). Login hanya menyimpan profil lokal; belum ada sinkronisasi cloud.

## Keterbatasan (jujur)
- **Belum pernah dikompilasi oleh pembuatnya** — kirim error build jika ada.
- Overlay hanya gambar/shape (belum video PiP). Belum ada blending mode, masking, chroma key, shape vektor bebas/pen tool.
- Belum ada: reverse video, stabilisasi, chroma key, masking, blending mode, background removal, noise reduction, EQ,
  track overlay/PiP, FPS video custom saat export (mengikuti sumber).
- Audio export berurutan (offset awal/gap belum didukung) dan dipotong sesuai durasi video.
- Transisi = shader pada kepala/ekor tiap klip (bukan crossfade tumpang tindih).
- Premium hanya flag lokal (demo): 4K, hilangkan watermark, template AMV terkunci tanpa Premium.
- Ekspor tidak memakai Foreground Service: jangan tutup aplikasi selama ekspor.
