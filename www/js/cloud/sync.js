import { api, user, enabled, onAuth } from './client.js';
import { library } from '../core/library.js';
import { wp } from '../core/progress.js';
import { saveProfile } from './profile.js';

let busy = false, tm;
export async function syncAll() {
  if (!enabled() || !user() || busy) return;
  busy = true;
  try {
    const uid = user().id;
    // Koleksi: data dengan cap waktu (u) lebih baru yang menang
    const remote = await api(`library_items?user_id=eq.${uid}&select=*`);
    const map = new Map(library.raw().map(x => [x.id, x]));
    for (const r of remote) {
      const l = map.get(r.anime_id), ru = Number(r.updated_at) || 0;
      if (!l || ru > (l.u || 0)) map.set(r.anime_id, { id: r.anime_id, title: r.title, cover: r.cover, score: r.score, format: r.format, eps: r.eps, w: r.status || '', fav: !!r.fav, rating: r.rating || 0, u: ru });
    }
    const push = [];
    for (const l of map.values()) {
      const r = remote.find(x => x.anime_id === l.id);
      if (!r || (l.u || 0) > Number(r.updated_at)) push.push({ user_id: uid, anime_id: l.id, status: l.w || '', fav: !!l.fav, rating: l.rating || 0, title: l.title || '', cover: l.cover || '', score: String(l.score || ''), format: l.format || '', eps: l.eps || 0, updated_at: l.u || Date.now() });
    }
    library.replaceRaw([...map.values()]);
    if (push.length) await api('library_items?on_conflict=user_id,anime_id', { method: 'POST', body: push, prefer: 'resolution=merge-duplicates' });

    // Riwayat tonton
    const rp = await api(`watch_progress?user_id=eq.${uid}&select=*&order=updated_at.desc&limit=400`);
    const localRows = wp.rows(uid);
    const rmap = new Map(rp.map(x => [`${x.anime_id}:${x.ep}`, Number(x.updated_at)]));
    const pushP = localRows.filter(x => x.t > 3 && x.updated_at > (rmap.get(`${x.anime_id}:${x.ep}`) || 0)).slice(0, 200);
    wp.merge(rp);
    if (pushP.length) await api('watch_progress?on_conflict=user_id,anime_id,ep', { method: 'POST', body: pushP, prefer: 'resolution=merge-duplicates' });

    // Statistik ke profil (untuk level, lencana, halaman profil publik)
    const s = wp.stats();
    await saveProfile({ eps_watched: s.eps, minutes_watched: s.min });
  } catch (e) { console.warn('sync gagal:', e.message); } finally { busy = false; }
}
addEventListener('nk:dirty', () => { clearTimeout(tm); tm = setTimeout(syncAll, 4000); });
onAuth(s => { if (s) syncAll(); });
