import { esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
export const avatar = (p, s = 36) => (p && p.avatar_url
  ? `<img class="av" style="width:${s}px;height:${s}px" src="${esc(p.avatar_url)}" alt="">`
  : `<span class="av" style="width:${s}px;height:${s}px;font-size:${Math.round(s / 2.2)}px">${esc(((p && p.username) || '?')[0].toUpperCase())}</span>`);
export const premiumMark = p => (p && p.premium_until && new Date(p.premium_until) > new Date() ? `<span class="pm">${icon('crown', 12)}</span>` : '');
