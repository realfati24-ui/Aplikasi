import { CONFIG } from '../config.js';
import { store } from '../core/store.js';
import { plugin } from '../core/native.js';

const U = (CONFIG.SUPABASE_URL || '').replace(/\/$/, ''), K = CONFIG.SUPABASE_ANON_KEY || '';
export const enabled = () => !!(U && K);
let sess = store.get('session', null);
const subs = new Set();
export const onAuth = f => { subs.add(f); return () => subs.delete(f); };
const setSess = s => { sess = s; if (s) store.set('session', s); else store.del('session'); subs.forEach(f => { try { f(s); } catch { /* abaikan */ } }); };
export const session = () => sess;
export const user = () => (sess && sess.user) || null;
const pack = j => ({ ...j, expires_at: Date.now() + (j.expires_in || 3600) * 1000 - 60000 });
const H = () => ({ apikey: K, 'Content-Type': 'application/json' });

async function jf(path, opt = {}) {
  const r = await fetch(U + path, opt);
  const t = await r.text();
  let j = null; try { j = t ? JSON.parse(t) : null; } catch { /* bukan JSON */ }
  if (!r.ok) throw Error((j && (j.msg || j.message || j.error_description || j.error)) || 'HTTP ' + r.status);
  return j;
}
async function refresh() {
  if (!sess || !sess.refresh_token) return false;
  try { setSess(pack(await jf('/auth/v1/token?grant_type=refresh_token', { method: 'POST', headers: H(), body: JSON.stringify({ refresh_token: sess.refresh_token }) }))); return true; }
  catch { setSess(null); return false; }
}
const token = async () => { if (!sess) return null; if (Date.now() > sess.expires_at) await refresh(); return sess ? sess.access_token : null; };

// ---- Auth ----
export async function signUp(email, password, username) {
  const j = await jf('/auth/v1/signup', { method: 'POST', headers: H(), body: JSON.stringify({ email, password, data: { username } }) });
  if (j.access_token) { setSess(pack(j)); return { ok: true }; }
  return { confirm: true };
}
export async function signIn(email, password) {
  setSess(pack(await jf('/auth/v1/token?grant_type=password', { method: 'POST', headers: H(), body: JSON.stringify({ email, password }) })));
}
export async function signOut() {
  try { const t = await token(); if (t) await fetch(U + '/auth/v1/logout', { method: 'POST', headers: { apikey: K, Authorization: 'Bearer ' + t } }); } catch { /* abaikan */ }
  setSess(null);
}
export const resetPassword = email => jf('/auth/v1/recover', { method: 'POST', headers: H(), body: JSON.stringify({ email }) });
export function startGoogle() {
  const url = `${U}/auth/v1/authorize?provider=google&redirect_to=${encodeURIComponent(CONFIG.OAUTH_REDIRECT)}`;
  const b = plugin('Browser');
  if (b) b.open({ url }); else location.href = url;
}
async function handleDeepLink(url) {
  if (!url || !url.startsWith(CONFIG.OAUTH_REDIRECT)) return;
  const q = new URLSearchParams(url.split('#')[1] || url.split('?')[1] || '');
  const at = q.get('access_token');
  if (!at) return;
  const u = await jf('/auth/v1/user', { headers: { apikey: K, Authorization: 'Bearer ' + at } });
  setSess(pack({ access_token: at, refresh_token: q.get('refresh_token'), expires_in: +q.get('expires_in') || 3600, user: u }));
  const b = plugin('Browser'); if (b) b.close().catch(() => {});
  location.hash = '#/me';
}
export function initDeepLinks() {
  const a = plugin('App');
  if (a) a.addListener('appUrlOpen', e => handleDeepLink(e.url).catch(console.error));
}

// ---- Database (PostgREST) ----
export async function api(path, { method = 'GET', body, prefer, headers = {} } = {}) {
  if (!enabled()) throw Error('Server belum dikonfigurasi');
  const t = await token();
  const r = await fetch(`${U}/rest/v1/${path}`, {
    method,
    headers: { apikey: K, Authorization: 'Bearer ' + (t || K), 'Content-Type': 'application/json', ...(prefer ? { Prefer: prefer } : {}), ...headers },
    body: body != null ? JSON.stringify(body) : undefined,
  });
  const txt = await r.text();
  let j = null; try { j = txt ? JSON.parse(txt) : null; } catch { /* kosong */ }
  if (!r.ok) throw Error((j && (j.message || j.hint)) || 'HTTP ' + r.status);
  return j;
}
export const rpc = (fn, args = {}) => api('rpc/' + fn, { method: 'POST', body: args });

// ---- Storage ----
export async function upload(bucket, path, file) {
  const t = await token();
  const r = await fetch(`${U}/storage/v1/object/${bucket}/${path}`, { method: 'POST', headers: { apikey: K, Authorization: 'Bearer ' + t, 'x-upsert': 'true', 'Content-Type': file.type || 'application/octet-stream' }, body: file });
  if (!r.ok) throw Error('Unggah gagal (' + r.status + ')');
  return `${U}/storage/v1/object/public/${bucket}/${path}?t=${Date.now()}`;
}
