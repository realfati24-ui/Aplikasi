import { store } from '../core/store.js';
import { plugin, fileSrc } from '../core/native.js';
import { settings } from '../core/settings.js';
import { isPremium } from '../cloud/profile.js';
import { appConfig } from '../cloud/config.js';

// Unduh video MP4 per potongan 2 MB memakai header Range, sehingga bisa dijeda dan dilanjutkan.
// Memakai CapacitorHttp (native) agar tidak terkena CORS. HLS (.m3u8) tidak didukung untuk diunduh.
const CH = 2 * 1024 * 1024, DIR = 'DATA';
let items = store.get('downloads', []).map(x => (x.status === 'downloading' ? { ...x, status: 'paused' } : x));
let active = null;
const subs = new Set();
const save = () => { store.set('downloads', items); subs.forEach(f => { try { f(); } catch { /* abaikan */ } }); };
export const onChange = f => { subs.add(f); return () => subs.delete(f); };
export const list = () => items;
export const used = () => items.reduce((a, x) => a + (x.got || 0), 0);
export const find = (animeId, ep) => items.find(x => x.animeId === animeId && x.ep === ep);
export const limit = () => (isPremium() ? appConfig().premium_download_limit : appConfig().free_download_limit);
export const playUrl = it => (it.uri ? fileSrc(it.uri) : '');

export function add(o) {
  if (!plugin('Filesystem')) throw Error('Unduhan hanya tersedia di aplikasi Android');
  if (/\.m3u8(\?|#|$)/i.test(o.url)) throw Error('Stream HLS tidak bisa diunduh. Pilih sumber MP4.');
  if (find(o.animeId, o.ep)) throw Error('Episode ini sudah ada di daftar unduhan');
  if (items.length >= limit()) throw Error(`Batas unduhan ${limit()} episode${isPremium() ? '' : ' (Premium: lebih banyak)'}`);
  if (used() >= settings.get().maxStorageMB * 1048576) throw Error('Kapasitas penyimpanan unduhan penuh (atur di Setelan)');
  const key = `${o.animeId}_${o.ep}`;
  items.push({ key, animeId: o.animeId, ep: o.ep, title: o.title, cover: o.cover, url: o.url, quality: o.quality || '', path: `downloads/${key}.mp4`, size: 0, got: 0, status: 'queued' });
  save(); pump();
}
export const pause = key => { const it = items.find(x => x.key === key); if (it && (it.status === 'downloading' || it.status === 'queued')) { it.status = 'paused'; save(); } };
export const resume = key => { const it = items.find(x => x.key === key); if (it && (it.status === 'paused' || it.status === 'error')) { it.status = 'queued'; it.err = ''; save(); pump(); } };
export async function remove(key) {
  const it = items.find(x => x.key === key); if (!it) return;
  it.status = 'removed';
  items = items.filter(x => x !== it); save();
  const fs = plugin('Filesystem'); if (fs) { try { await fs.deleteFile({ path: it.path, directory: DIR }); } catch { /* sudah tidak ada */ } }
}

async function pump() {
  if (active) return;
  const it = items.find(x => x.status === 'queued'); if (!it) return;
  active = it; it.status = 'downloading'; save();
  try { await run(it); } catch (e) { if (it.status === 'downloading') { it.status = 'error'; it.err = e.message; } }
  active = null; save(); pump();
}
async function run(it) {
  const fs = plugin('Filesystem'), http = plugin('CapacitorHttp');
  if (!fs || !http) throw Error('Unduhan hanya tersedia di aplikasi Android');
  if (settings.get().wifiOnly && navigator.connection && navigator.connection.type === 'cellular') throw Error('Hanya Wi-Fi (ubah di Setelan)');
  if (it.got === 0) await fs.writeFile({ path: it.path, data: '', directory: DIR, recursive: true });
  const finish = async () => { const st = await fs.stat({ path: it.path, directory: DIR }); it.got = it.size = st.size; it.uri = st.uri; it.status = 'done'; };
  while (it.status === 'downloading') {
    const r = await http.request({ url: it.url, method: 'GET', headers: { Range: `bytes=${it.got}-${it.got + CH - 1}` }, responseType: 'blob' });
    if (r.status === 416) { await finish(); break; }
    if (r.status !== 200 && r.status !== 206) throw Error('HTTP ' + r.status);
    if (r.status === 200 && it.got > 0) throw Error('Server tidak mendukung lanjut unduhan (Range)');
    const b = r.data, n = b.length * 3 / 4 - (b.endsWith('==') ? 2 : b.endsWith('=') ? 1 : 0);
    await fs.appendFile({ path: it.path, data: b, directory: DIR });
    it.got += n;
    const cr = String((r.headers && (r.headers['Content-Range'] || r.headers['content-range'])) || '').match(/\/(\d+)$/);
    if (cr) it.size = +cr[1];
    if (r.status === 200 || n < CH || (it.size && it.got >= it.size)) { await finish(); break; }
    save();
  }
}
pump();
