import { esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
export const card = (m, o = {}) => `<a class="card" href="${o.href || '#/anime/' + m.id}">
  <div class="card-im"><img loading="lazy" src="${esc(m.cover)}" alt="">
    ${o.badge ? `<span class="badge-ep">${esc(o.badge)}</span>` : ''}
    <span class="badge-sc">${icon('star', 11)}${esc(m.score)}</span>
    ${o.progress != null ? `<i class="card-pg"><b style="width:${o.progress}%"></b></i>` : ''}
  </div>
  <b class="card-t">${esc(m.title)}</b>
  <small class="card-s">${esc(o.sub != null ? o.sub : (m.format || '') + (m.eps ? ' | ' + m.eps + ' eps' : ''))}</small></a>`;
