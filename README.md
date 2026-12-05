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

## Keterbatasan (jujur)
- **Belum pernah dikompilasi oleh pembuatnya** — kirim error build jika ada.
- Belum ada: reverse video, stabilisasi, chroma key, masking, blending mode, background removal, noise reduction, EQ,
  track overlay/PiP, FPS video custom saat export (mengikuti sumber).
- Audio export berurutan (offset awal/gap belum didukung) dan dipotong sesuai durasi video.
- Transisi = shader pada kepala/ekor tiap klip (bukan crossfade tumpang tindih).
- Premium hanya flag lokal (demo): 4K, hilangkan watermark, template AMV terkunci tanpa Premium.
- Ekspor tidak memakai Foreground Service: jangan tutup aplikasi selama ekspor.
