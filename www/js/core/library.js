import { store } from './store.js';
import { fixLegacy } from './api.js';
export const STATUS = { plan: 'Watchlist', now: 'Sedang ditonton', done: 'Sudah ditonton', hold: 'Berhenti menonton' };
const legacy = () => { try { return JSON.parse(localStorage.getItem('nk_fav') || '[]'); } catch { return []; } };
const raw = () => store.get('library', legacy()).map(fixLegacy);
export const library = {
  raw,
  replaceRaw: l => store.set('library', l),
  list: () => raw().filter(x => x.w || x.fav || x.rating),
  get: id => raw().find(x => x.id === id) || null,
  // patch: {w, fav, rating}. Disimpan juga entri kosong supaya penghapusan ikut tersinkron.
  update(item, patch) {
    const all = raw(), old = all.find(x => x.id === item.id) || {};
    const next = { ...item, ...old, ...patch, u: Date.now() };
    store.set('library', [next, ...all.filter(x => x.id !== item.id)]);
    dispatchEvent(new Event('nk:dirty'));
    return next;
  },
};
