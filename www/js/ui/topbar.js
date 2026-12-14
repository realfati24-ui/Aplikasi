import { icon } from '../core/icons.js';
export const topbar = ({ title = '', logo = false, back = false, right = '' } = {}) => `<header class="top">
  ${back ? `<button class="ib" data-back aria-label="Kembali">${icon('back', 20)}</button>` : ''}
  ${logo ? '<span class="logo">Nime<b>Ku</b></span>' : `<h1 class="top-t">${title}</h1>`}
  <span class="top-r">${right}</span></header>`;
export const bindBack = root => root.querySelectorAll('[data-back]').forEach(b => { b.onclick = () => (history.length > 1 ? history.back() : (location.hash = '#/')); });
