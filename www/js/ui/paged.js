import { sk } from './skeleton.js';
import { card } from './card.js';
import { norm } from '../core/api.js';
import { icon } from '../core/icons.js';
// Grid dengan paginasi: fetchPage(page) -> {pageInfo{hasNextPage}, media[]}
export function pagedGrid(el, fetchPage, alive) {
  let p = 1;
  const go = async () => {
    try {
      const pg = await fetchPage(p);
      if (!alive()) return;
      el.querySelector('.ld')?.remove();
      if (p === 1) el.innerHTML = '';
      if (p === 1 && !pg.media.length) { el.innerHTML = `<div class="msg wide">${icon('search', 38)}<p>Anime tidak ditemukan.</p></div>`; return; }
      el.insertAdjacentHTML('beforeend', pg.media.map(m => card(norm(m))).join('') + (pg.pageInfo.hasNextPage ? '<button class="btn s ld wide">Muat lebih banyak</button>' : ''));
      const b = el.querySelector('.ld');
      if (b) b.onclick = () => { b.textContent = 'Memuat...'; p++; go(); };
    } catch (e) {
      if (!alive()) return;
      if (p === 1) el.innerHTML = '<div class="msg wide">Gagal memuat. Periksa koneksi.</div>';
      else { const b = el.querySelector('.ld'); b.textContent = 'Gagal, ketuk untuk ulangi'; p--; }
    }
  };
  el.innerHTML = sk(9);
  go();
}
