// Isi setelah membuat proyek Supabase (lihat docs/PANDUAN-SERVER.md, Bagian 2).
// Kunci "anon" memang publik; keamanan data dijaga oleh aturan RLS di database, bukan oleh kerahasiaan kunci ini.
export const CONFIG = {
  SUPABASE_URL: '',        // contoh: https://abcdxyz.supabase.co
  SUPABASE_ANON_KEY: '',   // Project Settings > API > anon public
  OAUTH_REDIRECT: 'com.nimeku.app://auth',
  ADMIN_URL: '',           // alamat dashboard admin setelah di-hosting (opsional)
};
