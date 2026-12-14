import { CFG } from './config.js';
let sess = null;
try { sess = JSON.parse(localStorage.getItem('nk_admin') || 'null'); } catch { /* kosong */ }
const H = t => ({ apikey: CFG.KEY, Authorization: 'Bearer ' + (t || CFG.KEY), 'Content-Type': 'application/json' });
export const ready = () => !!(CFG.URL && CFG.KEY);
export const me = () => sess && sess.user;
export async function login(email, password) {
  const r = await fetch(`${CFG.URL}/auth/v1/token?grant_type=password`, { method: 'POST', headers: H(), body: JSON.stringify({ email, password }) });
  const j = await r.json(); if (!r.ok) throw Error(j.msg || j.error_description || 'Login gagal');
  sess = { ...j, exp: Date.now() + j.expires_in * 1000 - 60000 }; localStorage.setItem('nk_admin', JSON.stringify(sess));
}
export const logout = () => { sess = null; localStorage.removeItem('nk_admin'); };
async function tok() {
  if (!sess) return null;
  if (Date.now() > sess.exp) {
    const r = await fetch(`${CFG.URL}/auth/v1/token?grant_type=refresh_token`, { method: 'POST', headers: H(), body: JSON.stringify({ refresh_token: sess.refresh_token }) });
    if (!r.ok) { logout(); location.reload(); return null; }
    const j = await r.json(); sess = { ...j, exp: Date.now() + j.expires_in * 1000 - 60000 }; localStorage.setItem('nk_admin', JSON.stringify(sess));
  }
  return sess.access_token;
}
export async function api(path, { method = 'GET', body, prefer } = {}) {
  const r = await fetch(`${CFG.URL}/rest/v1/${path}`, { method, headers: { ...H(await tok()), ...(prefer ? { Prefer: prefer } : {}) }, body: body != null ? JSON.stringify(body) : undefined });
  const t = await r.text(); let j = null; try { j = t ? JSON.parse(t) : null; } catch { /* kosong */ }
  if (!r.ok) throw Error((j && j.message) || 'HTTP ' + r.status);
  return j;
}
export const rpc = (fn, a = {}) => api('rpc/' + fn, { method: 'POST', body: a });
export async function upload(bucket, path, file) {
  const r = await fetch(`${CFG.URL}/storage/v1/object/${bucket}/${path}`, { method: 'POST', headers: { apikey: CFG.KEY, Authorization: 'Bearer ' + (await tok()), 'x-upsert': 'true', 'Content-Type': file.type || 'text/vtt' }, body: file });
  if (!r.ok) throw Error('Unggah gagal (' + r.status + ')');
  return `${CFG.URL}/storage/v1/object/public/${bucket}/${path}`;
}
export const anilistTitles = async ids => {
  if (!ids.length) return {};
  const r = await fetch('https://graphql.anilist.co', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ query: 'query($ids:[Int]){Page(perPage:50){media(id_in:$ids,type:ANIME){id title{romaji english}}}}', variables: { ids } }) });
  const j = await r.json(); const o = {}; (j.data.Page.media || []).forEach(m => { o[m.id] = m.title.english || m.title.romaji; }); return o;
};
