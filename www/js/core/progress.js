import { store } from './store.js';
const MAX = 400;
const emit = () => dispatchEvent(new Event('nk:dirty'));
export const wp = {
  save(a, ep, t, d) {
    const p = store.get('progress', {});
    p[`${a.id}:${ep}`] = { t: Math.floor(t), d: Math.floor(d), at: Date.now() };
    const keys = Object.keys(p);
    if (keys.length > MAX) keys.sort((x, y) => p[x].at - p[y].at).slice(0, keys.length - MAX).forEach(k => delete p[k]);
    store.set('progress', p);
    const r = store.get('recent', []).filter(x => x.id !== a.id);
    r.unshift({ id: a.id, title: a.title, cover: a.cover, score: a.score, genres: a.genres || [], ep, pct: d ? Math.min(100, Math.round((t / d) * 100)) : 0, at: Date.now() });
    store.set('recent', r.slice(0, 40));
    emit();
  },
  get: (id, ep) => store.get('progress', {})[`${id}:${ep}`] || null,
  recent: () => store.get('recent', []),
  watched(id) {
    const p = store.get('progress', {}), s = new Set();
    for (const k in p) { const [i, e] = k.split(':'); if (+i === id && p[k].d && p[k].t / p[k].d > 0.9) s.add(+e); }
    return s;
  },
  resumeEp(id, total) {
    const r = store.get('recent', []).find(x => x.id === id);
    if (!r) return 1;
    return r.pct >= 90 && r.ep < total ? r.ep + 1 : r.ep;
  },
  // Statistik: episode selesai (>90%) dan total menit.
  stats() {
    const p = store.get('progress', {}); let eps = 0, sec = 0;
    for (const k in p) { sec += p[k].t || 0; if (p[k].d && p[k].t / p[k].d > 0.9) eps++; }
    return { eps, min: Math.round(sec / 60) };
  },
  // Untuk sinkronisasi
  rows(uid) {
    const p = store.get('progress', {}), r = store.get('recent', []);
    return Object.entries(p).map(([k, v]) => { const [a, e] = k.split(':'); const m = r.find(x => x.id === +a) || {}; return { user_id: uid, anime_id: +a, ep: +e, t: v.t, d: v.d, updated_at: v.at, title: m.title || '', cover: m.cover || '', score: String(m.score || '') }; });
  },
  merge(rows) {
    const p = store.get('progress', {}), r = store.get('recent', []);
    for (const x of rows) {
      const k = `${x.anime_id}:${x.ep}`, at = Number(x.updated_at) || 0;
      if (!p[k] || at > p[k].at) p[k] = { t: x.t, d: x.d, at };
      const cur = r.find(y => y.id === x.anime_id);
      if (!cur || at > cur.at) {
        const n = { id: x.anime_id, title: x.title, cover: x.cover, score: x.score, genres: (cur && cur.genres) || [], ep: x.ep, pct: x.d ? Math.min(100, Math.round((x.t / x.d) * 100)) : 0, at };
        if (cur) Object.assign(cur, n); else r.push(n);
      }
    }
    r.sort((a, b) => b.at - a.at);
    store.set('progress', p); store.set('recent', r.slice(0, 40));
  },
  clear() { store.del('progress'); store.del('recent'); emit(); },
};
// Genre favorit dari riwayat tonton (untuk rekomendasi)
export const tasteGenres = (n = 3) => {
  const c = {};
  store.get('recent', []).forEach(x => (x.genres || []).forEach(g => { c[g] = (c[g] || 0) + 1; }));
  return Object.entries(c).sort((a, b) => b[1] - a[1]).slice(0, n).map(x => x[0]);
};
