import { route } from '../core/router.js';
import { $, mount } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { card } from '../ui/card.js';
import { empty } from '../ui/empty.js';
import { library, STATUS } from '../core/library.js';
import { wp } from '../core/progress.js';
let tab = 'all';
function lib() {
  const all = library.list(), hist = wp.recent();
  const tabs = [['all', 'Semua'], ...Object.entries(STATUS), ['hist', 'Riwayat']];
  let body;
  if (tab === 'hist') body = hist.length ? `<div class="grid">${hist.map(x => card(x, { href: `#/watch/${x.id}/${x.ep}`, badge: 'EP ' + x.ep, progress: x.pct, sub: 'Episode ' + x.ep })).join('')}</div>` : empty('history', 'Belum ada riwayat tontonan.');
  else {
    const l = tab === 'all' ? all : all.filter(x => x.w === tab);
    body = l.length ? `<div class="grid">${l.map(x => card(x)).join('')}</div>` : empty('heart', 'Belum ada anime di daftar ini.<br>Buka sebuah anime lalu tambahkan ke koleksi.');
  }
  mount(`<div class="w"><h1 class="pg-t">${icon('heart', 22)} Koleksi <small>${all.length} anime</small></h1><div class="chips">${tabs.map(([k, v]) => `<button class="chip ${tab === k ? 'on' : ''}" data-t="${k}">${v}</button>`).join('')}</div>${body}</div>`);
  $('.chips').onclick = e => { const b = e.target.closest('.chip'); if (b) { tab = b.dataset.t; lib(); } };
}
route('/library', lib, { tab: 'library' });
