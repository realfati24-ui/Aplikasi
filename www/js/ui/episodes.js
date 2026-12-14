import { icon } from '../core/icons.js';
import { wp } from '../core/progress.js';
const SIZE = 50;
// Grid nomor episode. Bila >50 episode, dibagi per rentang.
export function episodesBlock(id, total, current = 0) {
  const done = wp.watched(id);
  const groups = Math.ceil(total / SIZE);
  const active = current ? Math.floor((current - 1) / SIZE) : 0;
  const chips = groups > 1 ? `<div class="chips">${Array.from({ length: groups }, (_, g) => `<button class="chip ${g === active ? 'on' : ''}" data-g="${g}">${g * SIZE + 1}-${Math.min(total, (g + 1) * SIZE)}</button>`).join('')}</div>` : '';
  const grids = Array.from({ length: groups }, (_, g) => {
    const cells = [];
    for (let e = g * SIZE + 1; e <= Math.min(total, (g + 1) * SIZE); e++)
      cells.push(`<a class="epn ${e === current ? 'cur' : ''} ${done.has(e) ? 'done' : ''}" href="#/watch/${id}/${e}">${done.has(e) ? icon('check', 12) : ''}${e}</a>`);
    return `<div class="epgrid ${g === active ? '' : 'hide'}" data-g="${g}">${cells.join('')}</div>`;
  }).join('');
  return `<div class="epblock">${chips}${grids}</div>`;
}
export function bindEpisodes(root) {
  root.querySelectorAll('.epblock .chip').forEach(c => c.addEventListener('click', () => {
    root.querySelectorAll('.epblock .chip').forEach(x => x.classList.toggle('on', x === c));
    root.querySelectorAll('.epgrid').forEach(g => g.classList.toggle('hide', g.dataset.g !== c.dataset.g));
  }));
}
