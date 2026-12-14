import { $$ } from './dom.js';
const routes = [];
let leaves = [], tok = 0;
export const route = (p, h, o = {}) => routes.push({ re: new RegExp('^' + p.replace(/:(\w+)/g, '(?<$1>[^/]+)') + '$'), h, o });
export const onLeave = f => leaves.push(f);
export const go = p => { location.hash = '#' + p; };
export const back = () => (history.length > 1 ? history.back() : go('/'));
function dispatch() {
  leaves.forEach(f => { try { f(); } catch { /* abaikan */ } });
  leaves = [];
  const my = ++tok;
  const path = (location.hash.slice(1) || '/').split('?')[0];
  for (const r of routes) {
    const m = path.match(r.re);
    if (!m) continue;
    const { tab = '', chrome = true } = r.o;
    document.body.classList.toggle('nonav', !chrome);
    $$('#nav a').forEach(a => a.classList.toggle('on', a.dataset.tab === tab));
    scrollTo(0, 0);
    Promise.resolve(r.h({ params: m.groups || {}, alive: () => my === tok })).catch(e => console.error(e));
    return;
  }
  go('/');
}
export const start = () => { addEventListener('hashchange', dispatch); dispatch(); };
