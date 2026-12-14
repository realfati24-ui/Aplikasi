import { settings } from './settings.js';
const D = {
  id: {
    'nav.home': 'Beranda', 'nav.search': 'Cari', 'nav.schedule': 'Jadwal', 'nav.community': 'Komunitas', 'nav.me': 'Saya',
    'login': 'Masuk', 'register': 'Daftar', 'logout': 'Keluar', 'email': 'Email', 'password': 'Kata sandi', 'username': 'Nama pengguna',
    'google': 'Masuk dengan Google', 'save': 'Simpan', 'cancel': 'Batal', 'send': 'Kirim', 'delete': 'Hapus',
    'settings': 'Setelan', 'theme': 'Tema', 'language': 'Bahasa', 'premium': 'Premium', 'downloads': 'Unduhan', 'library': 'Koleksi',
    'notifications': 'Notifikasi', 'profile': 'Profil', 'stats': 'Statistik', 'episodes': 'Episode', 'hours': 'Jam', 'level': 'Level',
    'badges': 'Lencana', 'bio': 'Bio', 'edit': 'Ubah', 'follow': 'Ikuti', 'unfollow': 'Berhenti ikuti', 'comments': 'Komentar',
    'reply': 'Balas', 'report': 'Laporkan', 'write': 'Tulis...', 'need.login': 'Masuk untuk menggunakan fitur ini.',
    'cloud.off': 'Server belum dikonfigurasi. Lihat panduan server.', 'saver': 'Penghemat data', 'wifi': 'Unduh hanya lewat Wi-Fi',
    'clear': 'Hapus cache', 'privacy': 'Privasi', 'hide.stats': 'Sembunyikan statistik profil', 'forum': 'Forum', 'ranking': 'Ranking',
  },
  en: {
    'nav.home': 'Home', 'nav.search': 'Search', 'nav.schedule': 'Schedule', 'nav.community': 'Community', 'nav.me': 'Me',
    'login': 'Log in', 'register': 'Sign up', 'logout': 'Log out', 'email': 'Email', 'password': 'Password', 'username': 'Username',
    'google': 'Continue with Google', 'save': 'Save', 'cancel': 'Cancel', 'send': 'Send', 'delete': 'Delete',
    'settings': 'Settings', 'theme': 'Theme', 'language': 'Language', 'premium': 'Premium', 'downloads': 'Downloads', 'library': 'Library',
    'notifications': 'Notifications', 'profile': 'Profile', 'stats': 'Statistics', 'episodes': 'Episodes', 'hours': 'Hours', 'level': 'Level',
    'badges': 'Badges', 'bio': 'Bio', 'edit': 'Edit', 'follow': 'Follow', 'unfollow': 'Unfollow', 'comments': 'Comments',
    'reply': 'Reply', 'report': 'Report', 'write': 'Write...', 'need.login': 'Log in to use this feature.',
    'cloud.off': 'Server is not configured. See the server guide.', 'saver': 'Data saver', 'wifi': 'Download on Wi-Fi only',
    'clear': 'Clear cache', 'privacy': 'Privacy', 'hide.stats': 'Hide profile statistics', 'forum': 'Forum', 'ranking': 'Ranking',
  },
};
export const t = k => (D[settings.get().lang] || D.id)[k] || D.id[k] || k;
