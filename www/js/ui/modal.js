import { icon } from '../core/icons.js';
export function modal(html, { cls = '' } = {}) {
  const el = document.createElement('div');
  el.className = 'modal';
  el.innerHTML = `<div class="modal-box ${cls}"><button class="ib modal-x" aria-label="Tutup">${icon('x', 18)}</button>${html}</div>`;
  const close = () => el.remove();
  el.addEventListener('click', e => { if (e.target === el || e.target.closest('.modal-x')) close(); });
  document.body.appendChild(el);
  return { el, close };
}
