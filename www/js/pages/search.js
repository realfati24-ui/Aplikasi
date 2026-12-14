import { route } from '../core/router.js';
import { $, mount, esc, debounce } from '../core/dom.js';
import { gql, M } from '../core/api.js';
import { icon } from '../core/icons.js';
import { GENRES } from '../data/genres.js';
import { pagedGrid } from '../ui/paged.js';
import { store } from '../core/store.js';

let sq = '', sf = '', sy = '', so = 'pop';
const SORT = { pop: ['POPULARITY_DESC'], score: ['SCORE_DESC'], new: ['START_DATE_DESC'] };

route('/search', ({ alive }) => {
  const sg = store.get('searchGenre', '');   // diisi dari halaman Genre
  let g = sg; if (sg) store.del('searchGenre');
  const Y = new Date().getFullYear() + 1;
  const opts = (arr, cur) => arr.map(([v, l]) => `<option value="${v}" ${String(cur) === String(v) ? 'selected' : ''}>${l}</option>`).join('');
  mount(`<div class="w"><div class="sbox">${icon('search', 18)}<input id="q" placeholder="Cari anime..." value="${esc(sq)}" autocomplete="off"></div>
    <div class="chips">${[['', 'Semua'], ...GENRES.map(x => [x[0], x[1]])].map(([v, l]) => `<button class="chip ${v === g ? 'on' : ''}" data-g="${v}">${l}</button>`).join('')}</div>
    <div class="fl"><select id="sf">${opts([['', 'Semua format'], ['TV', 'TV'], ['MOVIE', 'Film'], ['OVA', 'OVA'], ['ONA', 'ONA'], ['SPECIAL', 'Spesial']], sf)}</select>
    <select id="sy">${opts([['', 'Semua tahun'], ...Array.from({ length: Y - 1989 }, (_, i) => [Y - i, Y - i])], sy)}</select>
    <select id="so">${opts([['pop', 'Terpopuler'], ['score', 'Skor tertinggi'], ['new', 'Terbaru']], so)}</select></div>
    <div class="grid" id="rs"></div></div>`);
  const run = () => {
    const q = sq.trim();
    pagedGrid($('#rs'), async p => (await gql(`query($p:Int,$q:String,$g:String,$f:MediaFormat,$y:Int,$o:[MediaSort]){Page(page:$p,perPage:24){pageInfo{hasNextPage}media(type:ANIME,isAdult:false,search:$q,genre:$g,format:$f,seasonYear:$y,sort:$o){${M}}}}`,
      { p, q: q || null, g: g || null, f: sf || null, y: sy ? +sy : null, o: q && so === 'pop' ? ['SEARCH_MATCH'] : SORT[so] })).Page, alive);
  };
  const d = debounce(run, 450);
  $('#q').oninput = e => { sq = e.target.value; d(); };
  $('.chips').onclick = e => { const b = e.target.closest('.chip'); if (!b) return; g = b.dataset.g; document.querySelectorAll('.chip').forEach(c => c.classList.toggle('on', c === b)); run(); };
  $('#sf').onchange = e => { sf = e.target.value; run(); };
  $('#sy').onchange = e => { sy = e.target.value; run(); };
  $('#so').onchange = e => { so = e.target.value; run(); };
  run();
}, { tab: 'search' });
