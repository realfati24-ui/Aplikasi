import { api, user, onAuth, rpc } from './client.js';
import { store } from '../core/store.js';
let prof = store.get('profile', null);
export const profile = () => prof;
export const isPremium = () => !!(prof && prof.premium_until && new Date(prof.premium_until) > new Date());
export const isStaff = () => !!(prof && (prof.role === 'admin' || prof.role === 'moderator'));
export async function loadProfile() {
  if (!user()) return null;
  const r = await api(`profiles?id=eq.${user().id}&select=*`);
  prof = r[0] || null; store.set('profile', prof);
  return prof;
}
export async function saveProfile(patch) {
  const r = await api(`profiles?id=eq.${user().id}`, { method: 'PATCH', body: patch, prefer: 'return=representation' });
  prof = r[0]; store.set('profile', prof);
  return prof;
}
export const redeem = code => rpc('redeem_code', { p_code: code.trim() }).then(async x => { await loadProfile(); return x; });
onAuth(s => { if (s) loadProfile().catch(() => {}); else { prof = null; store.del('profile'); } });

// Level & lencana dihitung di aplikasi dari statistik tontonan
export const calcLevel = (eps, min) => {
  const xp = eps * 10 + Math.floor(min / 6);
  const lv = Math.floor(Math.sqrt(xp / 40)) + 1, cur = (lv - 1) ** 2 * 40, nxt = lv ** 2 * 40;
  return { xp, lv, nxt, pct: Math.round(((xp - cur) / (nxt - cur)) * 100) };
};
export const BADGES = [
  ['first', 'Penonton Baru', 'play', p => p.eps >= 1],
  ['e10', '10 Episode', 'film', p => p.eps >= 10],
  ['e100', '100 Episode', 'trophy', p => p.eps >= 100],
  ['h24', '24 Jam Menonton', 'clock', p => p.min >= 1440],
  ['lib', 'Kolektor (20 koleksi)', 'heart', p => p.lib >= 20],
  ['lv5', 'Level 5', 'award', p => p.lv >= 5],
  ['prem', 'Premium', 'crown', p => p.premium],
];
