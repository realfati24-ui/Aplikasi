import { route } from '../core/router.js';
import { $, mount } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { GENRES, gkey } from '../data/genres.js';
import { topbar, bindBack } from '../ui/topbar.js';
import { store } from '../core/store.js';
route('/genre', () => {
  mount(`<div class="w">${topbar({ title: 'Genre', back: true })}<div class="gt">${GENRES.map(([k, l, i, ty], n) => `<a href="#/search" data-g="${gkey([k, l, i, ty])}" style="background:linear-gradient(135deg,hsl(${n * 23} 78% 52%),hsl(${n * 23 + 40} 70% 34%))">${icon(i, 26)}<span>${l}</span></a>`).join('')}</div></div>`);
  bindBack(document);
  $('.gt').onclick = e => { const a = e.target.closest('a'); if (a) store.set('searchGenre', a.dataset.g); };
}, { tab: 'search' });
