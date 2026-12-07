# Jayden Motion Studio Desktop v0.3.0

Versi fondasi desktop Windows dari Jayden Motion Studio Android v0.3.

## Target
- Windows 10 / 11 64-bit
- Kotlin + Compose Desktop
- Java 17 untuk build
- Paket Windows `.exe` melalui Gradle Compose Desktop

## Cara build EXE
1. Install JDK 17 (64-bit).
2. Install WiX Toolset 3.11+ agar Gradle dapat membuat installer Windows `.exe`.
3. Buka folder `JaydenMotionStudio-Desktop` dengan IntelliJ IDEA, atau jalankan terminal di folder ini.
4. Jalankan:
   `gradle packageExe`
5. Hasil paket ada di:
   `build/compose/binaries/main/exe/`

Jika belum memasang Gradle, gunakan Gradle wrapper yang dibuat oleh IntelliJ/Gradle:
`gradle wrapper`

## Menjalankan tanpa installer
`gradle run`

## Isi yang sudah tersedia
- Aplikasi desktop dengan jendela resizable.
- Navigasi Beranda, Proyek, Efek, Pengaturan.
- Workspace Editor dasar.
- Dialog pemilihan file Windows untuk import media.
- Tema merah gelap, panel, preview placeholder, timeline placeholder.
- Katalog assets Android asli disalin ke `src/main/resources/assets`.
- Proyek Android asli tetap disimpan di folder `JaydenMotionStudio-EffectsEngine` sebagai referensi migrasi.

## Batasan penting
Ini adalah **desktop foundation / tahap migrasi UI**, bukan port penuh engine Android.
Fitur Android yang memakai `android.content.Context`, `Bitmap`, `GLES20`, `GLSurfaceView`,
MediaStore, lifecycle, dan Android Activity tidak dapat berjalan langsung di Windows.
Karena itu preview/timeline/efek di desktop saat ini adalah kerangka UI; import hanya menambahkan
file ke daftar media, belum melakukan decoding/rendering atau ekspor MP4.
Keyframe, graph editor, renderer, audio engine, dan ekspor perlu dipindahkan satu per satu
ke API desktop (Java/Kotlin, Skia/AWT, OpenGL desktop, dan encoder yang sesuai).
