import { store } from './store.js';
import { fixLegacy } from './api.js';
export const STATUS = { plan: 'Ingin ditonton', now: 'Sedang ditonton', done: 'Selesai' };
const legacy = () => { try { return JSON.parse(localStorage.getItem('nk_fav') || '[]'); } catch { return []; } };
export const library = {
  list: () => store.get('library', legacy()).map(fixLegacy),
  get(id) { return this.list().find(x => x.id === id) || null; },
  set(item, w) {
    const l = this.list().filter(x => x.id !== item.id);
    if (w) l.unshift({ ...item, w });
    store.set('library', l);
  },
};
