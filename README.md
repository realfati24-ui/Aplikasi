# Jayden Edit (Android, Kotlin + Compose + Media3)

Buka folder ini di **Android Studio (Koala+)**, Sync Gradle, jalankan di perangkat/emulator Android 8.0+ (API 26+).
Disarankan perangkat fisik: preview & export memakai MediaCodec/OpenGL.

## Struktur
- `model/` Project, Track, Clip, Keyframe (serializable JSON)
- `engine/` TimelineOps (split/trim/duplicate/move/snap), KeyframeEngine (linear/ease/bezier), AudioAnalyzer (waveform + beat)
- `media/` GlFx (shader GLSL), ClipFx (susun efek), Preview (ExoPlayer), ExportEngine (Media3 Transformer), MediaUtil
- `data/` Room DB, ProjectRepository (autosave, duplikat, backup .jedit, relink), Prefs, Templates
- `ui/` Compose: Splash, Onboarding, Home, Template, Asset, Editor, Efek, Export, Settings, Premium

## Alur uji (lakukan berurutan, kirim error ke saya jika ada)
1. Build & Run -> Splash -> Onboarding -> Beranda.
2. Tekan + -> pilih 1-2 video -> Editor terbuka. Play/Pause, seek di ruler.
3. Split, Duplikat, Hapus, trim (tarik pegangan cyan), geser klip (tahan lalu geser), Undo/Redo.
4. Tab Efek: tambah efek, geser intensitas. Tab Keyframe: Tambah keyframe di 2 posisi, ubah nilai.
5. Tab Teks/Stiker, Audio (impor MP3, lihat waveform & beat), Transisi.
6. Ekspor -> cek file di Galeri (Movies/JaydenEdit).

## Keterbatasan yang diketahui (jujur)
- Belum pernah di-compile di lingkungan pembuatnya: kemungkinan ada error kompilasi kecil yang perlu diperbaiki.
- Reverse video, stabilisasi, chroma key, masking, blending mode, background removal, noise reduction, EQ, pitch,
  shadow/lens flare/particle/motion blur, track overlay/PiP/efek terpisah: BELUM diimplementasikan.
- Transisi & efek dirender sebagai shader pada tiap klip (bukan crossfade dua klip yang tumpang tindih).
- Audio export: klip audio diputar berurutan (celah/offset awal belum didukung); fade audio hanya di preview.
- FPS export mengikuti sumber (kontrol FPS berlaku penuh untuk klip gambar saja).
- Premium: hanya flag lokal (belum ada Google Play Billing). Asset "download" = impor lokal (tanpa server).
- Background export membutuhkan Foreground Service (belum ada); export berhenti bila aplikasi dimatikan.
