# Panduan Membuat Server NimeKu (dari nol)

Panduan ini mengajarkan cara menyiapkan "server" untuk akun, sinkronisasi, komunitas, premium, dan admin.
Kita memakai **Supabase** (database PostgreSQL + login + penyimpanan file). Paket gratisnya cukup untuk mulai.
Anda tidak perlu menyewa atau mengurus VPS.

## Bagian 0. Konsep singkat
- **Aplikasi** (APK) hanyalah tampilan. Data akun, komentar, dsb. disimpan di **database** di internet.
- **Supabase** menyediakan database dan API otomatis. Aplikasi memanggil API itu.
- **Kunci anon** (`anon public key`) boleh ada di aplikasi, karena publik. Yang melindungi data adalah **RLS (Row Level Security)**, yaitu aturan di database (sudah ada di `backend/schema.sql`), misalnya "pengguna hanya boleh mengubah datanya sendiri".
- **JANGAN PERNAH** memasukkan kunci `service_role` ke aplikasi atau repository. Kunci itu melewati semua aturan keamanan.

## Bagian 1. Buat proyek Supabase
1. Buka https://supabase.com, daftar, lalu **New project**.
2. Isi nama (mis. `nimeku`), buat **Database Password** (simpan), pilih region terdekat (Singapore), klik Create. Tunggu 1-2 menit.

## Bagian 2. Ambil URL dan kunci
1. **Project Settings > API**.
2. Salin **Project URL** dan **anon public key**.
3. Tempel ke dua file:
   - `www/js/config.js` (aplikasi): `SUPABASE_URL` dan `SUPABASE_ANON_KEY`
   - `admin/config.js` (dashboard admin): `URL` dan `KEY`

## Bagian 3. Buat tabel dan aturan keamanan
1. Di Supabase buka **SQL Editor > New query**.
2. Buka `backend/schema.sql`, salin **seluruh isinya**, tempel, klik **Run**.
3. Pastikan muncul "Success". (Boleh dijalankan ulang tanpa merusak data.)
4. Cek **Table Editor**: harus ada `profiles`, `comments`, `streams`, dst.

## Bagian 4. Pengaturan login
1. **Authentication > Providers > Email**: aktif. Saat uji coba, matikan **Confirm email** supaya bisa langsung masuk. Untuk rilis, nyalakan lagi dan atur SMTP (Authentication > SMTP Settings) agar email konfirmasi terkirim andal.
2. **Authentication > URL Configuration > Redirect URLs**: tambahkan `com.nimeku.app://auth` (untuk login Google di aplikasi).

## Bagian 5. Login Google
1. Buka https://console.cloud.google.com, buat project.
2. **APIs & Services > OAuth consent screen**: isi nama aplikasi dan email.
3. **Credentials > Create credentials > OAuth client ID**, tipe **Web application**.
4. **Authorized redirect URIs**: `https://<REF-PROYEK>.supabase.co/auth/v1/callback`  (REF ada di Project URL Anda).
5. Salin **Client ID** dan **Client secret**.
6. Supabase: **Authentication > Providers > Google**: aktifkan, tempel keduanya, Save.
7. Cara kerja di aplikasi: tombol "Masuk dengan Google" membuka browser sistem, lalu kembali ke aplikasi lewat tautan `com.nimeku.app://auth`. Pengaturan Android untuk ini dibuat otomatis oleh `scripts/patch-android.py` saat build.

## Bagian 6. Jadikan diri Anda admin
1. Pasang aplikasi, **daftar** akun memakai email Anda.
2. Di SQL Editor jalankan (ganti emailnya):
```sql
update public.profiles set role = 'admin'
where id = (select id from auth.users where email = 'EMAIL_ANDA@contoh.com');
```
3. Peran: `user` (biasa), `moderator` (hanya Moderasi), `admin` (semua).

## Bagian 7. Pasang Admin Dashboard
`admin/` adalah situs statis (HTML/JS biasa), tinggal di-hosting gratis.
- **Cloudflare Pages** (disarankan): Create project > Direct upload > unggah folder `admin`.
- Alternatif: Netlify Drop (drag folder `admin`), atau GitHub Pages.
- Buka alamatnya, masuk memakai akun admin tadi.
- Isi `ADMIN_URL` di `www/js/config.js` agar menu "Admin Dashboard" muncul di tab Saya untuk staf.

Menu admin:
| Menu | Fungsi |
|---|---|
| Dashboard | Jumlah pengguna, penonton, komentar, laporan |
| Katalog | Atur Pilihan Editor dan sembunyikan anime dari beranda |
| Episode dan Server | Tambah/hapus link streaming per episode, banyak server/kualitas/bahasa, subtitle .vtt, penanda opening/ending |
| Pengguna | Ubah peran, blokir, beri/cabut Premium |
| Moderasi | Tinjau laporan: sembunyikan, hapus, blokir penulis |
| Pengumuman | Tampil di Pusat Notifikasi semua pengguna |
| Iklan dan Premium | Nyalakan iklan, batas unduhan, buat kode Premium |

## Bagian 8. Menyiapkan video (hanya yang Anda miliki atau berhak distribusikan)
NimeKu tidak menyediakan video. Anda menyediakan file di hosting sendiri lalu menautkannya lewat Admin Dashboard.

**Format yang disarankan: HLS** (`.m3u8`), karena mendukung pindah kualitas otomatis.
1. Pasang ffmpeg, lalu: `./scripts/make-hls.sh episode1.mp4 hasil/ep1` (menghasilkan 360p, 480p, 720p, 1080p dan `master.m3u8`). Skrip ini belum saya uji di mesin Anda; jika gagal, periksa pesan error ffmpeg.
2. Unggah folder hasil ke hosting file, misalnya **Cloudflare R2** (domain publik), **Bunny Storage/CDN**, atau server Nginx sendiri.
3. **Wajib atur CORS** pada hosting agar aplikasi boleh mengambil file:
   `Access-Control-Allow-Origin: *` (untuk R2: Settings > CORS policy, izinkan GET, HEAD dan header Range).
4. Untuk MP4 biasa (dibutuhkan fitur Unduh): pastikan server mendukung header `Range`.

**Menambah episode di Admin Dashboard** (Episode dan Server):
1. Isi ID AniList (angka di URL anilist.co/anime/**16498**).
2. Isi URL, boleh memakai `{ep}` dan rentang episode, misal `https://cdn.anda.com/aot/{ep}/master.m3u8`, episode 1 sampai 25.
3. Server/kualitas/bahasa: pilih sesuai file. Banyak baris untuk episode yang sama = muncul sebagai pilihan server/kualitas/audio di pemutar.
4. Opening/ending: isi detik mulai,akhir (mis. `85,175`) agar tombol Lewati muncul.
5. Subtitle: unggah `.vtt`, atau tempel JSON subtitle.
6. Centang **Khusus Premium** untuk link 1080p yang hanya boleh dilihat Premium (dijaga di database, bukan hanya di aplikasi).

## Bagian 9. Premium
Cara kerja sekarang: **kode Premium**.
1. Admin Dashboard > Iklan dan Premium > Buat kode (mis. 30 hari).
2. Pengguna membayar lewat jalur Anda (Saweria, Trakteer, transfer, WhatsApp), lalu Anda kirim kodenya. Isi tautan pembayaran di pengaturan agar tombol "Beli kode Premium" muncul.
3. Pengguna menukar kode di Saya > Premium. Database memperpanjang masa aktif.
4. Efek Premium: tanpa iklan, batas unduhan lebih besar, kualitas di atas 720p, tema Sakura, lencana, link khusus Premium.

**Belum ada: pembayaran otomatis lewat Google Play Billing.** Itu butuh akun Google Play Console, produk langganan, plugin billing, dan verifikasi pembelian di server (misalnya Supabase Edge Function atau layanan seperti RevenueCat). Itu langkah terpisah setelah aplikasi diterbitkan.

## Bagian 10. Iklan (AdMob)
1. Daftar di https://admob.google.com, buat aplikasi Android dan unit **Banner**.
2. Saat ini aplikasi memakai **ID uji Google** (aman, tidak menghasilkan uang). Untuk produksi:
   - Ganti nilai `com.google.android.gms.ads.APPLICATION_ID` di `scripts/patch-android.py` dengan App ID asli Anda.
   - Di Admin Dashboard isi **ID unit banner**, ubah **Mode uji** ke Produksi, dan nyalakan **Iklan aktif**.
3. Iklan tidak tampil di halaman tonton dan tidak tampil untuk pengguna Premium.
4. Aplikasi yang diterbitkan wajib punya kebijakan privasi dan mengikuti aturan AdMob/Play Store.

## Bagian 11. Notifikasi
- **Sudah ada (lokal)**: pengingat episode baru untuk anime favorit/sedang ditonton dan anime yang Anda "Ingatkan". Dijadwalkan di HP dan tetap berbunyi walau aplikasi ditutup, dijadwalkan ulang setiap aplikasi dibuka.
- **Sudah ada (dalam aplikasi)**: pengumuman admin, balasan komentar, suka, follow, balasan forum, di Pusat Notifikasi.
- **Belum ada**: notifikasi push saat aplikasi tertutup untuk balasan/pengumuman. Itu butuh Firebase Cloud Messaging dan Edge Function. Notifikasi "anime baru rilis" juga belum ada.

## Bagian 12. Biaya, batas, dan keamanan
- Paket gratis Supabase memiliki batas (ukuran database, penyimpanan file, pengguna aktif bulanan). Proyek gratis dijeda bila lama tidak dipakai. Cek halaman harga Supabase untuk angka terbaru.
- Video jangan disimpan di Supabase Storage (cepat penuh dan mahal). Pakai R2/Bunny/CDN.
- Aktifkan backup (paket berbayar) atau ekspor berkala sebelum aplikasi ramai.
- Jangan membagikan password database atau kunci `service_role`.
- Komentar dan forum perlu moderasi. Pastikan ada yang rutin membuka menu Moderasi.

## Bagian 13. Pemecahan masalah
| Gejala | Penyebab umum |
|---|---|
| "Server belum dikonfigurasi" | `www/js/config.js` belum diisi, lalu build ulang APK |
| Daftar berhasil tapi tidak bisa masuk | Email belum dikonfirmasi (lihat Bagian 4) |
| Komentar gagal dikirim | Akun diblokir, atau `schema.sql` belum dijalankan penuh |
| Video tidak mau putar | CORS belum diatur, URL salah, atau format MKV; gunakan HLS/MP4 |
| Unduh gagal "Range" | Server video tidak mendukung header Range |
| Login Google kembali ke halaman kosong | Redirect URL `com.nimeku.app://auth` belum ditambahkan (Bagian 4) |
| Admin Dashboard "bukan admin" | Perintah SQL Bagian 6 belum dijalankan |
