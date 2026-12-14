import { plugin } from '../core/native.js';
import { library } from '../core/library.js';
import { gql, title } from '../core/api.js';
import { store } from '../core/store.js';
import { settings } from '../core/settings.js';

const reminders = () => store.get('reminders', []);
export const hasReminder = id => reminders().includes(id);
export async function ensurePermission() {
  const p = plugin('LocalNotifications'); if (!p) return false;
  try { let r = await p.checkPermissions(); if (r.display !== 'granted') r = await p.requestPermissions(); return r.display === 'granted'; } catch { return false; }
}
export async function toggleReminder(id) {
  const l = reminders(), i = l.indexOf(id);
  if (i >= 0) l.splice(i, 1); else { if (!(await ensurePermission())) throw Error('Izin notifikasi ditolak atau tidak tersedia'); l.push(id); }
  store.set('reminders', l);
  await refreshAll();
  return i < 0;
}
// Jadwalkan notifikasi lokal untuk episode berikutnya dari favorit dan anime yang diingatkan.
// Notifikasi terjadwal tetap berbunyi walau aplikasi ditutup; dijadwalkan ulang setiap aplikasi dibuka.
export async function refreshAll() {
  const p = plugin('LocalNotifications'), s = settings.get();
  if (!p) return;
  try {
    const old = store.get('notifIds', []);
    if (old.length) await p.cancel({ notifications: old.map(id => ({ id })) });
    const ids = new Set();
    if (s.notifRemind) reminders().forEach(i => ids.add(i));
    if (s.notifFav) library.list().filter(x => x.fav || x.w === 'now').forEach(x => ids.add(x.id));
    if (!ids.size || !(await ensurePermission())) { store.set('notifIds', []); return; }
    const d = await gql('query($ids:[Int],$n:Int){Page(perPage:50){airingSchedules(mediaId_in:$ids,airingAt_greater:$n,sort:TIME){mediaId episode airingAt media{title{romaji english}}}}}', { ids: [...ids].slice(0, 50), n: Math.floor(Date.now() / 1000) }, 60000);
    const seen = new Set(), list = [];
    for (const x of d.Page.airingSchedules) { if (seen.has(x.mediaId)) continue; seen.add(x.mediaId); list.push({ id: x.mediaId * 1000 + (x.episode % 1000), title: title(x.media), body: `Episode ${x.episode} tayang sekarang`, schedule: { at: new Date(x.airingAt * 1000), allowWhileIdle: true }, extra: { link: `#/anime/${x.mediaId}` } }); }
    if (list.length) await p.schedule({ notifications: list });
    store.set('notifIds', list.map(x => x.id));
  } catch (e) { console.warn('notifikasi:', e.message || e); }
}
export function initNotifTap() {
  const p = plugin('LocalNotifications');
  if (p) p.addListener('localNotificationActionPerformed', e => { const l = e.notification && e.notification.extra && e.notification.extra.link; if (l) location.hash = l; });
}
