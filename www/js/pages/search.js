import { route } from '../core/router.js';
import { $, mount, esc, debounce } from '../core/dom.js';
import { gql, M, norm, title } from '../core/api.js';
import { icon } from '../core/icons.js';
import { GENRES, parseGenre, gkey } from '../data/genres.js';
import { pagedGrid } from '../ui/paged.js';
import { card } from '../ui/card.js';
import { row } from '../ui/section.js';
import { store } from '../core/store.js';

let sq = '', sf = '', sy = '', so = 'pop', ss = '', mode = 'title';
const SORT = { pop: ['POPULARITY_DESC'], score: ['SCORE_DESC'], new: ['START_DATE_DESC'] };
const MODES = [['title', 'Judul'], ['char', 'Karakter'], ['studio', 'Studio']];

route('/search', ({ alive }) => {
  let g = store.get('searchGenre', ''); if (g) store.del('searchGenre');
  const Y = new Date().getFullYear() + 1;
  const opts = (arr, cur) => arr.map(([v, l]) => `<option value="${v}" ${String(cur) === String(v) ? 'selected' : ''}>${l}</option>`).join('');
  mount(`<div class="w"><div class="sbox">${icon('search', 18)}<input id="q" placeholder="Cari anime, karakter, studio..." value="${esc(sq)}" autocomplete="off"></div><div id="sg" class="sg hide"></div>
    <div class="chips">${MODES.map(([k, l]) => `<button class="chip ${mode === k ? 'on' : ''}" data-md="${k}">${l}</button>`).join('')}</div>
    <div id="flt" class="${mode === 'title' ? '' : 'hide'}"><div class="chips">${[['', 'Semua'], ...GENRES.map(x => [gkey(x), x[1]])].map(([v, l]) => `<button class="chip ${v === g ? 'on' : ''}" data-g="${v}">${l}</button>`).join('')}</div>
    <div class="fl"><select id="sf">${opts([['', 'Semua format'], ['TV', 'TV'], ['MOVIE', 'Film'], ['OVA', 'OVA'], ['ONA', 'ONA']], sf)}</select>
    <select id="ss">${opts([['', 'Semua status'], ['RELEASING', 'Ongoing'], ['FINISHED', 'Completed']], ss)}</select>
    <select id="sy">${opts([['', 'Semua tahun'], ...Array.from({ length: Y - 1989 }, (_, i) => [Y - i, Y - i])], sy)}</select>
    <select id="so">${opts([['pop', 'Terpopuler'], ['score', 'Skor tertinggi'], ['new', 'Terbaru']], so)}</select></div></div>
    <div class="grid" id="rs"></div></div>`);
  const rs = $('#rs');
  const run = async () => {
    const q = sq.trim();
    $('#flt').classList.toggle('hide', mode !== 'title');
    if (mode === 'char') {
      if (!q) { rs.className = ''; rs.innerHTML = '<div class="msg">Ketik nama karakter.</div>'; return; }
      rs.className = ''; rs.innerHTML = '<div class="msg">Mencari...</div>';
      try {
        const d = await gql(`query($q:String){Page(perPage:20){characters(search:$q){id name{full} image{medium} media(perPage:4,sort:POPULARITY_DESC){nodes{${M}}}}}}`, { q });
        if (!alive()) return;
        rs.innerHTML = d.Page.characters.length ? d.Page.characters.map(c => `<div class="sec"><div class="chrh"><img src="${esc(c.image.medium)}" alt=""><b>${esc(c.name.full)}</b></div>${row(c.media.nodes.map(m => card(norm(m))))}</div>`).join('') : '<div class="msg">Karakter tidak ditemukan.</div>';
      } catch { if (alive()) rs.innerHTML = '<div class="msg">Gagal memuat.</div>'; }
      return;
    }
    if (mode === 'studio') {
      if (!q) { rs.className = ''; rs.innerHTML = '<div class="msg">Ketik nama studio.</div>'; return; }
      rs.className = ''; rs.innerHTML = '<div class="msg">Mencari...</div>';
      try {
        const d = await gql(`query($q:String){Page(perPage:8){studios(search:$q){id name media(sort:POPULARITY_DESC,perPage:10,isMain:true){nodes{${M} isAdult}}}}}`, { q });
        if (!alive()) return;
        rs.innerHTML = d.Page.studios.length ? d.Page.studios.map(s => `<div class="sec"><h2><span>${icon('film', 18)}${esc(s.name)}</span></h2>${row(s.media.nodes.filter(m => !m.isAdult).map(m => card(norm(m))))}</div>`).join('') : '<div class="msg">Studio tidak ditemukan.</div>';
      } catch { if (alive()) rs.innerHTML = '<div class="msg">Gagal memuat.</div>'; }
      return;
    }
    rs.className = 'grid';
    const { g: gg, tg } = parseGenre(g);
    pagedGrid(rs, async p => (await gql(`query($p:Int,$q:String,$g:String,$tg:String,$f:MediaFormat,$st:MediaStatus,$y:Int,$o:[MediaSort]){Page(page:$p,perPage:24){pageInfo{hasNextPage}media(type:ANIME,isAdult:false,search:$q,genre:$g,tag:$tg,format:$f,status:$st,seasonYear:$y,sort:$o){${M}}}}`,
      { p, q: q || null, g: gg, tg, f: sf || null, st: ss || null, y: sy ? +sy : null, o: q && so === 'pop' ? ['SEARCH_MATCH'] : SORT[so] })).Page, alive);
  };
  // Saran otomatis saat mengetik (mode judul)
  const sug = debounce(async () => {
    const box = $('#sg'), q = sq.trim();
    if (mode !== 'title' || q.length < 2) { box.classList.add('hide'); return; }
    try {
      const d = await gql(`query($q:String){Page(perPage:5){media(type:ANIME,isAdult:false,search:$q,sort:SEARCH_MATCH){id title{romaji english} coverImage{medium} format seasonYear}}}`, { q });
      if (!alive()) return;
      box.innerHTML = d.Page.media.map(m => `<a href="#/anime/${m.id}"><img src="${esc(m.coverImage.medium)}" alt=""><span><b>${esc(title(m))}</b><small>${esc(m.format || '')} ${m.seasonYear || ''}</small></span></a>`).join('');
      box.classList.toggle('hide', !d.Page.media.length);
    } catch { /* abaikan */ }
  }, 300);
  const d = debounce(run, 450);
  $('#q').oninput = e => { sq = e.target.value; d(); sug(); };
  $('#q').onblur = () => setTimeout(() => $('#sg') && $('#sg').classList.add('hide'), 250);
  document.querySelectorAll('[data-md]').forEach(b => { b.onclick = () => { mode = b.dataset.md; document.querySelectorAll('[data-md]').forEach(x => x.classList.toggle('on', x === b)); run(); }; });
  document.querySelectorAll('[data-g]').forEach(b => { b.onclick = () => { g = b.dataset.g; document.querySelectorAll('[data-g]').forEach(c => c.classList.toggle('on', c === b)); run(); }; });
  $('#sf').onchange = e => { sf = e.target.value; run(); };
  $('#ss').onchange = e => { ss = e.target.value; run(); };
  $('#sy').onchange = e => { sy = e.target.value; run(); };
  $('#so').onchange = e => { so = e.target.value; run(); };
  run();
}, { tab: 'search' });
