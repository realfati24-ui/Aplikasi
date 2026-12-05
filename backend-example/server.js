// Server contoh (Node 18+, tanpa dependensi). BELUM DIUJI — sesuaikan & deploy di HTTPS milik Anda.
//   TIKTOK_CLIENT_KEY=... TIKTOK_CLIENT_SECRET=... REDIRECT_URI=https://domainanda.com/tiktok/callback node server.js
// Daftarkan REDIRECT_URI di TikTok Developer Portal, lalu isi AuthConfig.kt (TIKTOK_REDIRECT_URI, TIKTOK_BACKEND_URL=https://domainanda.com/tiktok/token).
const http = require('http');
const { URL } = require('url');
const KEY = process.env.TIKTOK_CLIENT_KEY, SECRET = process.env.TIKTOK_CLIENT_SECRET, REDIRECT = process.env.REDIRECT_URI;

http.createServer(async (req, res) => {
  const u = new URL(req.url, 'http://x');
  // 1) TikTok mengarahkan browser ke sini -> teruskan ke aplikasi lewat deep link
  if (req.method === 'GET' && u.pathname === '/tiktok/callback') {
    res.writeHead(302, { Location: 'jaydenedit://auth/tiktok?' + u.searchParams.toString() }); return res.end();
  }
  // 2) Aplikasi mengirim {code, redirect_uri} -> tukar token & ambil profil
  if (req.method === 'POST' && u.pathname === '/tiktok/token') {
    try {
      let body = ''; for await (const c of req) body += c;
      const { code } = JSON.parse(body);
      const tok = await (await fetch('https://open.tiktokapis.com/v2/oauth/token/', {
        method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ client_key: KEY, client_secret: SECRET, code, grant_type: 'authorization_code', redirect_uri: REDIRECT })
      })).json();
      if (!tok.access_token) { res.writeHead(400); return res.end(JSON.stringify(tok)); }
      const info = await (await fetch('https://open.tiktokapis.com/v2/user/info/?fields=open_id,display_name,avatar_url',
        { headers: { Authorization: 'Bearer ' + tok.access_token } })).json();
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify(info.data && info.data.user ? info.data.user : {}));
    } catch (e) { res.writeHead(500); return res.end(String(e)); }
  }
  res.writeHead(404); res.end();
}).listen(process.env.PORT || 3000);
