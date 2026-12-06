# Jayden Motion Studio — Efek Engine + Login + Library Aset (1200+ file)

Project Android Studio (package `com.jayden.motionstudio`, minSdk 26). Memproses gambar lewat OpenGL ES 2.0:
pilih gambar, tambahkan efek / preset / LUT / overlay ke effect stack, atur intensitas dan urutan, simpan dan muat stack.

## Cara membuka dan menjalankan (pemula)
1. Pasang Android Studio terbaru (JDK 17 bawaan).
2. File > Open > pilih folder ini. Tunggu Gradle Sync (butuh internet untuk Gradle 8.7 dan library).
3. Colokkan HP Android 8.0+ (USB debugging) atau pakai emulator, lalu Run.
4. Pilih Gambar, lalu ketuk item di grid. Tab: Efek Dasar, Warna, Glitch, Distorsi, Cahaya, Stilisasi, Blur, Kombo, LUT, Overlay.

## Isi library
| Aset | Jumlah | Lokasi | Terhubung ke UI/renderer |
|---|---|---|---|
| Efek dasar (shader) | 42 | assets/shaders/effects | Ya |
| Preset (6 shader family) | 500 | assets/presets/presets.json, assets/shaders/family | Ya |
| LUT 3D 17x17x17 | 120 | assets/luts/*.cube, res/drawable-nodpi/lut_*.png (strip), lutp_*.jpg (preview) | Ya (tab LUT, shaders/lut.frag) |
| Overlay (blend Screen) | 40 | res/drawable-nodpi/ov_*.png | Ya (tab Overlay, shaders/overlay.frag) |
| Transisi dua-klip | 12 | assets/shaders/transitions | Belum (butuh timeline) |
| Stiker | 112 | res/drawable-nodpi/st_*.png, assets/catalog/stickers.json | Belum (butuh layer + transform) |
| Efek suara (WAV sintetis) | 60 | res/raw/sfx_*.wav, assets/catalog/sfx.json | Belum (butuh audio track) |
| Kurva easing cubic-bezier | 48 | assets/curves/curves.json, animation/Easing.kt | Belum (butuh keyframe + graph editor) |

Catatan: LUT dibuat dari 120 preset Warna (tanpa vignette dan grain, karena LUT bersifat per-warna). Hasil strip PNG
berbeda paling besar sekitar 0,03 (skala 0-1) dari rumus aslinya karena sampling 17 titik. Efek suara dibuat
secara sintetis (bukan rekaman), jadi bebas hak cipta tetapi kualitasnya sederhana.

## Kode
- `effects/` EffectCatalog, PresetCatalog (42 efek + 500 preset), MediaCatalog (LUT, stiker, overlay, SFX)
- `engine/` EffectRenderer (ping-pong FBO, tekstur tambahan unit 1), GlUtil, ImageLoader, StackItem (EFFECT/PRESET/LUT/OVERLAY), StackSerializer
- `animation/` Easing (cubic-bezier solver) dan CurvePresets
- `MainActivity.kt` UI Compose

## Status
| Item | Status |
|---|---|
| Konsistensi katalog, shader, thumbnail, JSON (efek, preset, LUT, stiker, overlay, SFX, kurva) | PASS (skrip) |
| .cube 4913 baris, strip 289x17, WAV valid, 48 kurva | PASS (skrip) |
| Algoritma Easing (port Python dari Easing.kt: linear, simetri, monoton) | PASS (bukan eksekusi Kotlin) |
| Kurung seimbang dan import internal Kotlin | PASS |
| Build Gradle / Kotlin | NOT RUN (tidak ada Android SDK di lingkungan pembuat) |
| Compile shader (termasuk lut.frag dan overlay.frag) | NEEDS DEVICE |
| Preview live, intensitas, stacking, LUT, overlay | NEEDS DEVICE |
| Perilaku anti-crash (efek gagal dilewati, pencatat crash, context loss) | NEEDS DEVICE (logika diperiksa statis, belum dijalankan) |
| Pause/resume, context loss, simpan/muat stack | NEEDS DEVICE |

## Login Google, TikTok, Tamu
Sudah terpasang di app: layar login, sesi tersimpan, tombol Keluar, dan semua error login menjadi pesan (bukan crash).
Kunci penandatanganan dev (`keystore/jayden-dev.p12`) membuat SHA-1 sudah pasti; server penukar token TikTok dan
`assetlinks.json` (berisi SHA-256) ada di `server/`. Kamu hanya perlu mengisi 4 nilai di `credentials.properties`.
Langkah lengkap beserta SHA-1/SHA-256: **SETUP_LOGIN.md**.

| Item login | Status |
|---|---|
| Kode login, layar login, sesi, manifest (INTERNET, App Link), dependency | Terpasang |
| Keystore dev terbaca, SHA-1/SHA-256 cocok dengan dokumen, assetlinks.json valid | PASS (skrip) |
| server.js: syntax, /assetlinks, halaman cadangan, error rapi tanpa secret | PASS (dijalankan lokal) |
| Client ID Google, Client Key TikTok, domain HTTPS + deploy server | Belum: harus dari akunmu |
| Login Google/TikTok sungguhan end-to-end | NEEDS DEVICE + kredensial |

## Anti-crash (stabilitas)
- **Efek yang error tidak menjatuhkan app.** Tiap render pass dibungkus try/catch dan pengecekan `glGetError`. Jika sebuah shader gagal
  compile atau menghasilkan error GL, efek itu dilewati, otomatis dimatikan di effect stack, dan pesan penyebabnya tampil di layar.
  Sisa efek tetap dirender.
- **Semua callback GL dilindungi** (surface created / changed / draw), jadi exception di GL thread tidak menutup app.
- **Gambar dibatasi** `GL_MAX_TEXTURE_SIZE`; pemuatan gambar mencoba 1280px, lalu 960px, lalu 640px jika memori habis.
- **Render hemat daya:** preview hanya digambar saat ada perubahan. Loop terus-menerus hanya aktif jika ada efek beranimasi
  (VHS, Glitch, Gelombang, Riak, Grain, dll). Stack dibatasi 12 efek.
- **Context loss / pause-resume:** objek GL dibuat ulang dari bitmap yang masih tersimpan; `preserveEGLContextOnPause` aktif.
- **Katalog JSON rusak atau hilang** tidak membuat crash; muncul pesan error dan daftar kosong.
- **Pencatat crash:** jika app tetap berhenti, penyebabnya (stack trace, tipe HP, versi Android, nama GPU) disimpan ke `crash.log`.
  Saat app dibuka lagi muncul banner "Salin log" supaya bisa dikirim untuk diperbaiki.

Batas yang tidak bisa dijamin dari sini: bug driver GPU tertentu atau shader yang menggantung GPU (hang) hanya bisa dipastikan di perangkat.

## Belum ada
Video (butuh SurfaceTexture/Media3), timeline, keyframe + graph editor, audio track, teks, masking, kamera 3D, export,
penempatan stiker. Aset untuk beberapa di antaranya sudah ada di library ini tetapi belum dihubungkan.
