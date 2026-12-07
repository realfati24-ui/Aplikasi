# Jayden Motion Studio

Editor foto berbasis GPU (OpenGL ES 2.0) untuk Android. **Tanpa login, tanpa akun, tanpa internet.**
Foto tidak pernah keluar dari perangkat.

## Fitur
- Beranda baru dengan galeri efek bergerak dan **8 foto contoh** (coba langsung tanpa memilih foto)
- **1.600+ preset** (Warna, Sinema, Potret, Neon, Glitch, Distorsi, Cahaya, Stilisasi, Blur, Kombo), **320 LUT 3D**, 42 efek dasar
- **Stiker** (262): geser, cubit untuk memperbesar, putar dengan dua jari; atur opasitas
- **Bingkai** (60, 9-slice sehingga tebal bingkai konsisten di semua rasio) dan **Overlay** (120)
- Effect stack hingga 12 lapisan: intensitas, urutan, duplikat, nyalakan/matikan, hapus
- **Undo / Redo**, tahan tombol mata untuk membandingkan dengan foto asli
- **Simpan ke Galeri** (resolusi penuh) dan **Bagikan**
- Favorit (tekan lama), Terbaru, pencarian, tombol Acak, dan **Resep** (simpan susunan efek untuk dipakai ulang)

## Build
Android Studio Koala+ / Gradle 8.7, JDK 17. Buka folder ini lalu **Run**. minSdk 26, targetSdk 34.
Tidak ada konfigurasi tambahan (tanpa keystore, tanpa `credentials.properties`).

## Ketahanan terhadap crash render
- **Render off-screen**: GPU bekerja di thread sendiri (EGL pbuffer), tanpa `GLSurfaceView`. UI hanya menampilkan gambar hasil, jadi tidak pernah menunggu GPU dan tidak terpengaruh resize layout.
- Setiap pass GL dibungkus try/catch + `glGetError`. Efek yang gagal dimatikan otomatis dan sisa stack tetap tampil.
- Semua exception di thread GPU ditangkap; permintaan render beruntun digabung sehingga GPU yang sibuk tidak menumpuk antrean.
- Ukuran gambar kerja 1600 px (1080 px di HP RAM kecil) dan dibatasi `GL_MAX_TEXTURE_SIZE`; ada fallback bertingkat jika memori kurang.
- Jika sebuah frame terlalu lama (GPU lemah), resolusi *preview* diturunkan otomatis. Ekspor selalu resolusi penuh.
- Data preset divalidasi saat dimuat (array uniform selalu sepanjang yang dibutuhkan; entri rusak dilewati).
- Shader diperbaiki: `smoothstep` dengan edge sama (NaN di beberapa GPU), `atan(0,0)`, pembagian dengan nol.
- Crash yang tetap terjadi dicatat ke `crash.log` dan ditampilkan di Beranda saat app dibuka lagi.

## Jumlah file
Proyek ini berisi **3.200+ file** (aset gambar, shader, katalog, kode). Rinciannya: 1.602 thumbnail preset, 320 LUT (strip + preview),
262 stiker, 120 overlay (+ thumbnail), 60 bingkai (+ preview), 8 foto contoh, 60 efek suara, 120 file `.cube`, shader, kode Kotlin, skrip.

## Membuat ulang aset (opsional)
Skrip Python di `tools/` (butuh `numpy`, `opencv-python`, `Pillow`). Jalankan dari root proyek:
`gen_presets.py`, `gen_luts.py`, `gen_stickers.py`, `gen_overlays.py`, `gen_frames_demo.py`.
`fxlib.py` adalah port numpy dari shader family yang dipakai untuk membuat thumbnail.

## Struktur kode
```
engine/   EffectRenderer (GL), GlUtil, ImageLoader, Exporter, StackItem, StackSerializer
effects/  PresetCatalog, MediaCatalog, Library (gabungan seluruh pustaka), EffectCatalog
ui/       HomeScreen, EditorScreen, EditorState (undo/redo), Components, Icons, Theme
data/     Prefs (favorit, terbaru, resep)
```
