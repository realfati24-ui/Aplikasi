import { toStream } from './base.js';
const cache = new Map();
function load(url) {
  if (!cache.has(url)) cache.set(url, fetch(url).then(r => { if (!r.ok) throw Error('HTTP ' + r.status); return r.json(); }));
  return cache.get(url).catch(e => { cache.delete(url); throw e; });
}
// Manifest JSON: { "<anilistId>": { "1": "https://.../ep1.m3u8", "2": {"url":"...","sub":"...vtt"}, "3": [ {...}, {...} ] } }
export const manifestProvider = s => ({
  id: s.id, name: s.name,
  async resolve(a, ep) {
    const d = await load(s.value);
    const e = d[a.id];
    if (!e) return [];
    const v = (e.episodes || e)[ep];
    if (!v) return [];
    return (Array.isArray(v) ? v : [v]).map(x => toStream(x, s.name)).filter(Boolean);
  },
});
