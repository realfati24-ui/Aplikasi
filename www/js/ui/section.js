import { icon } from '../core/icons.js';
export const section = (title, ic, body, more) => `<section class="sec"><h2><span>${ic ? icon(ic, 18) : ''}${title}</span>${more ? `<a class="more" href="${more}">Semua ${icon('chevR', 14)}</a>` : ''}</h2>${body}</section>`;
export const row = items => `<div class="row">${items.join('')}</div>`;
