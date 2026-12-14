import { store } from './store.js';
// Riwayat tonton: posisi per episode + daftar "terakhir ditonton".
const MAX = 400;
export const wp = {
  save(a, ep, t, d) {
    const p = store.get('progress', {});
    p[`${a.id}:${ep}`] = { t: Math.floor(t), d: Math.floor(d), at: Date.now() };
    const keys = Object.keys(p);
    if (keys.length > MAX) keys.sort((x, y) => p[x].at - p[y].at).slice(0, keys.length - MAX).forEach(k => delete p[k]);
    store.set('progress', p);
    const r = store.get('recent', []).filter(x => x.id !== a.id);
    r.unshift({ id: a.id, title: a.title, cover: a.cover, score: a.score, ep, pct: d ? Math.min(100, Math.round((t / d) * 100)) : 0, at: Date.now() });
    store.set('recent', r.slice(0, 40));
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
  clear() { store.del('progress'); store.del('recent'); },
};
