import { store } from './store.js';
const DEF = {
  theme: 'dark', lang: 'id', autoNext: true, autoplay: true, speed: 1, skip: 10,
  quality: 'auto', audio: 'sub-id', subLang: 'id', subSize: 'md', subBg: true,
  autoSkip: false, pip: true, saver: false, wifiOnly: true, maxStorageMB: 2000,
  notifFav: true, notifRemind: true, notifSocial: true,
};
const CUE = { sm: '14px', md: '18px', lg: '24px' };
export const settings = {
  get() { return { ...DEF, ...store.get('settings', {}) }; },
  set(patch) { store.set('settings', { ...this.get(), ...patch }); },
  applyTheme() {
    const s = this.get(), r = document.documentElement;
    r.dataset.theme = s.theme; r.lang = s.lang;
    r.style.setProperty('--cue-size', CUE[s.subSize] || '18px');
    r.style.setProperty('--cue-bg', s.subBg ? 'rgba(0,0,0,.7)' : 'transparent');
  },
};
