import { store } from './store.js';
const DEF = { theme: 'dark', autoNext: true, autoplay: true, speed: 1, skip: 10 };
export const settings = {
  get() { return { ...DEF, ...store.get('settings', {}) }; },
  set(patch) { store.set('settings', { ...this.get(), ...patch }); },
  applyTheme() { document.documentElement.dataset.theme = this.get().theme; },
};
