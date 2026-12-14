import { route } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { gql, M, norm, season } from '../core/api.js';
import { icon } from '../core/icons.js';
import { enabled } from '../cloud/client.js';
import { stats } from '../cloud/community.js';
import { topbar, bindBack } from '../ui/topbar.js';
import { empty } from '../ui/empty.js';

const TABS = [['week', 'Mingguan'], ['month', 'Bulanan'], ['all', 'Sepanjang masa'], ['viewed', 'Paling ditonton'], ['users', 'Rating pengguna']];
let tab = 'week';
const byIds = async ids => {
  if (!ids.length) return [];
  const d = await gql(`query($ids:[Int]){Page(perPage:50){media(id_in:$ids,type:ANIME){${M}}}}`, { ids });
  return ids.map(i => d.Page.media.find(m => m.id === i)).filter(Boolean);
};
async function fetchTab() {
  const base = 'type:ANIME,isAdult:false';
  const page = (args, v = '') => gql(`query(${v}){Page(perPage:50){media(${base},${args}){${M}}}}`, season()).then(d => d.Page.media);
  if (tab === 'week') return { items: await page('sort:TRENDING_DESC') };
  if (tab === 'month') return { items: await page('season:$s,seasonYear:$y,sort:POPULARITY_DESC', '$s:MediaSeason,$y:Int') };
  if (tab === 'all') return { items: await page('sort:SCORE_DESC,popularity_greater:60000') };
  if (!enabled()) return { off: true };
  if (tab === 'viewed') { const r = await stats.topWatched(30, 30); return { items: await byIds(r.map(x => x.anime_id)), extra: Object.fromEntries(r.map(x => [x.anime_id, x.views + ' tontonan'])) }; }
  const r = await stats.topRated(30);
  return { items: await byIds(r.map(x => x.anime_id)), extra: Object.fromEntries(r.map(x => [x.anime_id, x.avg_rating + '/10 (' + x.votes + ' review)'])) };
}
async function view({ alive }) {
  mount(`<div class="w">${topbar({ title: 'Ranking', back: true })}<div class="chips">${TABS.map(([k, v]) => `<button class="chip ${k === tab ? 'on' : ''}" data-t="${k}">${v}</button>`).join('')}</div><div id="ls"><div class="msg">Memuat...</div></div></div>`);
  bindBack(document);
  document.querySelector('.chips').onclick = e => { const b = e.target.closest('.chip'); if (b) { tab = b.dataset.t; view({ alive }); } };
  try {
    const r = await fetchTab();
    if (!alive()) return;
    if (r.off) { $('#ls').innerHTML = empty('info', 'Ranking komunitas aktif setelah server dikonfigurasi.'); return; }
    $('#ls').innerHTML = r.items.length ? r.items.map((m, i) => { const n = norm(m); return `<a class="rk" href="#/anime/${n.id}"><i class="${i < 3 ? 'top' : ''}">${i + 1}</i><img src="${esc(n.cover)}" alt=""><div><b>${esc(n.title)}</b><small>${esc(n.format)}${n.eps ? ' | ' + n.eps + ' eps' : ''}</small></div><span class="sc">${r.extra && r.extra[n.id] ? esc(r.extra[n.id]) : icon('star', 12) + ' ' + n.score}</span></a>`; }).join('') : empty('trophy', 'Belum ada data.');
  } catch (e) { if (alive()) $('#ls').innerHTML = empty('alert', esc(e.message)); }
}
route('/ranking', view, { tab: 'home' });
