import { icon } from '../core/icons.js';
import { esc, $ } from '../core/dom.js';
export const empty = (ic, text, extra = '') => `<div class="msg">${icon(ic, 38)}<p>${text}</p>${extra}</div>`;
export function errorView(root, e, retry) {
  root.innerHTML = `<div class="msg">${icon('alert', 38)}<p>Gagal memuat data.<br><small>${esc(navigator.onLine ? e.message : 'Tidak ada koneksi internet')}</small></p><button class="btn" id="rt">${icon('refresh', 16)} Coba lagi</button></div>`;
  const b = $('#rt', root); if (b) b.onclick = retry;
}
