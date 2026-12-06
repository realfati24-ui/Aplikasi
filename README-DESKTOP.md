# Jayden Motion Studio — Android + Windows Desktop

Proyek Android asli tetap berada di `app/`. Modul baru `desktop/` menambahkan aplikasi Windows berbasis Kotlin/JVM tanpa mengubah source Android.

## Build Windows melalui GitHub Actions
1. Upload seluruh isi repository ini ke GitHub.
2. Buka tab **Actions**.
3. Pilih workflow **Build Jayden Motion Studio Desktop (Windows)**.
4. Klik **Run workflow**.
5. Setelah selesai, buka hasil workflow dan unduh artifact `Jayden-Motion-Studio-Windows-Installer`.
6. Di dalam ZIP artifact terdapat installer `.exe`.

Workflow juga berjalan otomatis ketika file desktop, workflow, atau aset berubah di branch `main`/`master`.

## Status porting desktop
Build desktop awal menyediakan jendela Windows, pemilihan gambar, preview, dan penyimpanan salinan PNG. Data aset Android disertakan sebagai resources desktop. Renderer efek Android saat ini menggunakan `GLES20`/`GLSurfaceView`, sehingga belum dapat dijalankan langsung di Windows; port renderer shader ke backend desktop adalah pekerjaan lanjutan. Karena itu build awal ini belum mengaplikasikan 42 efek, 500 preset, LUT, atau overlay pada gambar. Aplikasi Android tetap utuh dan tidak dihapus.
