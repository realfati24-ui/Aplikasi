// Server kecil untuk login TikTok. Node 18+ (fetch bawaan). Tanpa dependency.
//   TIKTOK_CLIENT_KEY=... TIKTOK_CLIENT_SECRET=... node server.js
// Endpoint:
//   POST /exchange                    : dipanggil app. Body JSON {code, code_verifier, redirect_uri} -> {id, name, token}
//   GET  /auth/tiktok                 : halaman cadangan jika App Link tidak membuka app otomatis
//   GET  /.well-known/assetlinks.json : verifikasi Android App Link (sudah berisi SHA-256 keystore dev)
// Server HARUS diakses lewat HTTPS di domain yang sama dengan TIKTOK_REDIRECT_URI.
const http = require('http');

const PORT = process.env.PORT || 8787;
const KEY = process.env.TIKTOK_CLIENT_KEY;
const SECRET = process.env.TIKTOK_CLIENT_SECRET;
const PACKAGE = 'com.jayden.motionstudio';
// SHA-256 sertifikat penanda tangan. Ganti jika kamu memakai keystore sendiri.
const SHA256 = process.env.APP_SHA256 || '77:C7:B1:6F:AB:13:ED:B4:96:0D:AA:3D:4D:23:AF:64:E7:D7:D6:0B:C4:BA:2F:0E:DC:4C:78:79:4E:FB:9D:5B';

function send(res, code, body, type = 'application/json; charset=utf-8') {
  res.writeHead(code, { 'Content-Type': type, 'Cache-Control': 'no-store' });
  res.end(typeof body === 'string' ? body : JSON.stringify(body));
}
function readJson(req) {
  return new Promise((resolve, reject) => {
    let data = '';
    req.on('data', c => { data += c; if (data.length > 20000) { reject(new Error('body terlalu besar')); req.destroy(); } });
    req.on('end', () => { try { resolve(JSON.parse(data || '{}')); } catch (e) { reject(e); } });
    req.on('error', reject);
  });
}

async function exchange(body) {
  if (!KEY || !SECRET) throw new Error('Server belum diatur: TIKTOK_CLIENT_KEY / TIKTOK_CLIENT_SECRET kosong');
  const { code, code_verifier, redirect_uri } = body;
  if (!code || !code_verifier || !redirect_uri) throw new Error('code, code_verifier, redirect_uri wajib diisi');
  const tokenRes = await fetch('https://open.tiktokapis.com/v2/oauth/token/', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({
      client_key: KEY, client_secret: SECRET, code, grant_type: 'authorization_code',
      redirect_uri, code_verifier
    })
  });
  const tok = await tokenRes.json();
  if (!tokenRes.ok || !tok.access_token) throw new Error('TikTok menolak: ' + (tok.error_description || tok.error || tokenRes.status));
  let name = null;
  try {
    const u = await fetch('https://open.tiktokapis.com/v2/user/info/?fields=open_id,display_name', {
      headers: { Authorization: 'Bearer ' + tok.access_token }
    });
    const uj = await u.json();
    name = uj && uj.data && uj.data.user ? uj.data.user.display_name : null;
  } catch (_) { /* nama opsional */ }
  return { id: tok.open_id, name, token: tok.access_token };
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://localhost');
  try {
    if (url.pathname === '/.well-known/assetlinks.json') {
      return send(res, 200, [{
        relation: ['delegate_permission/common.handle_all_urls'],
        target: { namespace: 'android_app', package_name: PACKAGE, sha256_cert_fingerprints: [SHA256] }
      }]);
    }
    if (url.pathname === '/auth/tiktok' && req.method === 'GET') {
      const host = req.headers.host;
      const intent = 'intent://' + host + '/auth/tiktok' + url.search + '#Intent;scheme=https;package=' + PACKAGE + ';end';
      return send(res, 200,
        '<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1"><title>Jayden Motion Studio</title>' +
        '<body style="font-family:sans-serif;background:#080B12;color:#F5F8FF;text-align:center;padding:48px">' +
        '<h2>Login TikTok berhasil</h2><p>Kembali ke aplikasi untuk melanjutkan.</p>' +
        '<p><a style="color:#4DEBFF" href="' + intent.replace(/"/g, '&quot;') + '">Buka Jayden Motion Studio</a></p></body>',
        'text/html; charset=utf-8');
    }
    if (url.pathname === '/exchange' && req.method === 'POST') {
      return send(res, 200, await exchange(await readJson(req)));
    }
    send(res, 404, { error: 'tidak ditemukan' });
  } catch (e) {
    send(res, 400, { error: String(e.message || e) });
  }
});
server.listen(PORT, () => console.log('Jayden TikTok exchange berjalan di port ' + PORT));
