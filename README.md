# Jayden Motion Studio — Studio Multi-Layer + Keyframe (v0.3, tampilan Merah Gelap)

Project Android Studio (package `com.jayden.motionstudio`, minSdk 26). Dibangun di atas Efek Engine v0.1
(42 efek, 500 preset, 120 LUT, 40 overlay, 112 stiker, 48 kurva easing) menjadi editor bergaya Alight Motion / KeyFlow.


## Tampilan v0.3 (mengikuti mockup)
Tema Merah Gelap (crimson neon) di seluruh app. Navigasi: Splash > Beranda (Beranda / Proyek / Efek / Pengaturan) > Proyek Baru (Preset / Rasio / Pengaturan, 6 rasio) > Editor (preview, transport, timeline, toolbar Edit / Keyframe / Kurva / Audio / Teks / Overlay / Efek / Preset / Proyek) > Ekspor.
Berkas: `ui/Screens.kt` (semua layar), `ui/Design.kt` (ikon vektor, komponen neon), `ui/StudioScreen.kt` (editor), `ui/Theme.kt` (warna).
Catatan jujur tentang tampilan:
- Artwork anime di mockup tidak dipakai (bukan aset kita). Banner, thumbnail proyek, dan logo digambar vektor/gradien; ganti dengan gambar Anda sendiri di `HomeTab` / `ProjectCard`.
- Branding Alight Motion dan Keyframe di splash mockup tidak dipakai; splash memakai logo Jayden.
- Tombol Template, Tutorial, Audio, Video, dan Ekspor MP4 tampil tetapi menjelaskan bahwa fiturnya belum ada; tidak ada tombol palsu. Tema dan Bahasa hanya satu pilihan.
- Layar Keyframe di mockup = tab Keyframe (berlian + slider) dan Kurva (graph editor).

## Cara menjalankan
1. Android Studio terbaru (JDK 17). File > Open > folder ini. Tunggu Gradle Sync.
2. Run di HP Android 8.0+ atau emulator (GPU diaktifkan).
3. Unit test logika: `./gradlew :app:testDebugUnitTest`.

## Yang baru di v0.2
| Fitur | Berkas | Status |
|---|---|---|
| Model proyek: kanvas, fps, durasi, layer | `scene/Project.kt`, `Layer.kt` | kode selesai |
| Layer: Gambar, Teks, Bentuk (6), Stiker (112) | `render/LayerBitmapCache.kt` | kode selesai |
| Keyframe semua properti (posisi, skala, rotasi, opasitas, intensitas efek) | `scene/Keyframe.kt` | kode selesai; logika PASS (port Python) |
| Interpolasi Linear / Hold / Bezier + 48 preset easing | `Keyframe.kt`, `animation/Easing.kt` | kode selesai |
| Graph editor (seret 2 handle bezier, overshoot) | `ui/GraphEditor.kt` | kode selesai, NEEDS DEVICE |
| Timeline: ruler, seek, geser klip, trim, pan, zoom, diamond keyframe | `ui/Timeline.kt` | kode selesai, NEEDS DEVICE |
| Gesture di preview: ketuk pilih, seret, cubit skala + rotasi, auto-key | `ui/StudioScreen.kt` | kode selesai, NEEDS DEVICE |
| Efek per layer (stack, urutan, intensitas beranimasi) | `render/SceneRenderer.kt` | kode selesai, NEEDS DEVICE |
| Blend mode: Normal, Add, Screen, Multiply | `SceneRenderer.kt` | kode selesai, NEEDS DEVICE |
| Potong (split), duplikat, kunci, sembunyi, urutan layer | `scene/Project.kt` | kode selesai |
| Undo / Redo (60 langkah) | `ui/StudioState.kt` | kode selesai |
| Simpan / buka proyek (JSON v2, atomik) | `scene/ProjectStore.kt` | kode selesai |
| Ekspor frame PNG (render offscreen ukuran kanvas, jalur yang sama dengan preview) | `SceneRenderer.snapshotNow` | kode selesai, NEEDS DEVICE |

Waktu efek memakai waktu proyek (ms), bukan jam dinding, jadi preview dan hasil ekspor identik dan deterministik.

## Status verifikasi
| Item | Status |
|---|---|
| Logika keyframe, interpolasi, geser/ubah key, matriks transform GL == sudut overlay UI, hit-test berotasi (port Python, 14 cek) | PASS (bukan eksekusi Kotlin) |
| `SceneLogicTest.kt` (JUnit, JVM) | NOT RUN |
| Build Gradle / Kotlin | NOT RUN (tidak ada Android SDK / kotlinc / jaringan di lingkungan pembuat). Kemungkinan ada error compile kecil; kirim log-nya, akan diperbaiki. |
| Compile shader (`layer.vert/frag` baru), preview, gesture, timeline, graph editor, playback, undo, simpan/muat | NEEDS DEVICE |

## Belum ada (jujur)
- **Video**: import klip video, decode (Media3 / SurfaceTexture), thumbnail timeline, trim video.
- **Ekspor video MP4** (MediaCodec + EGL encoder surface), ekspor GIF.
- **Audio**: track audio, waveform, volume, fade, efek suara (60 WAV sudah ada di library tapi belum dihubungkan).
- **Transisi** antar klip (12 shader sudah ada, belum dihubungkan).
- **Masking**, **kamera 3D / parent-child**, **time remap**, **motion blur**, **vector path editor**, **teks per-karakter animasi**.
- **Keyframe pada warna dan parameter efek** selain intensitas. **Preset animasi** (in/out), **multi-select layer**, **grup**.
- Ekspor frame PNG di Android 8-9 (API 26-28) butuh izin penyimpanan; saat ini gagal dengan pesan di sana.
- Login Google/TikTok belum ada.
