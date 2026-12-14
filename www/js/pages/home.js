import { route, onLeave } from '../core/router.js';
import { $, $$, mount, esc } from '../core/dom.js';
import { gql, M, norm, title, season } from '../core/api.js';
import { LISTS } from '../data/lists.js';
import { icon } from '../core/icons.js';
import { card } from '../ui/card.js';
import { section, row } from '../ui/section.js';
import { skeletonRow } from '../ui/skeleton.js';
import { topbar } from '../ui/topbar.js';
import { errorView } from '../ui/empty.js';
import { wp } from '../core/progress.js';

const QUICK = [['sparkles', 'Terbaru', '#/list/airing'], ['flame', 'Populer', '#/list/trending'], ['film', 'Film', '#/list/movie'], ['grid', 'Genre', '#/genre'], ['calendar', 'Jadwal', '#/schedule']];
const bar = () => topbar({ logo: true, right: `<a class="ib" href="#/search" aria-label="Cari">${icon('search', 20)}</a>` });

async function home({ alive }) {
  mount(`<div class="w">${bar()}<div class="sl-skel"></div>${skeletonRow(5)}</div>`);
  try {
    const ks = Object.keys(LISTS), now = Math.floor(Date.now() / 1000);
    const q = `query($s:MediaSeason,$y:Int,$n:Int,$m:Int){recent:Page(perPage:30){airingSchedules(airingAt_lesser:$n,airingAt_greater:$m,sort:TIME_DESC){episode media{${M} isAdult countryOfOrigin}}}${ks.map(k => `${k}:Page(perPage:12){media(type:ANIME,isAdult:false,${LISTS[k].args}){${M}}}`).join('')}}`;
    const d = await gql(q, { ...season(), n: now, m: now - 172800 });
    if (!alive()) return;
    const S = d.trending.media.filter(m => m.bannerImage).slice(0, 5);
    const seen = {};
    const U = d.recent.airingSchedules.filter(x => !x.media.isAdult && x.media.countryOfOrigin === 'JP' && !seen[x.media.id] && (seen[x.media.id] = 1)).slice(0, 14);
    const H = wp.recent().slice(0, 12);
    mount(`<div class="w">${bar()}
      <div class="sl">${S.map(h => `<a class="hs" href="#/anime/${h.id}" style="background-image:url('${esc(h.bannerImage)}')"><div><small>${icon('flame', 13)} Tren | ${icon('star', 12)} ${h.averageScore ? (h.averageScore / 10).toFixed(1) : '-'}</small><b>${esc(title(h))}</b><small>${esc((h.genres || []).slice(0, 3).join(' | '))}</small><span class="btn sm">${icon('play', 14)} Lihat</span></div></a>`).join('')}</div>
      <div class="dd">${S.map((_, i) => `<i class="${i ? '' : 'on'}"></i>`).join('')}</div>
      <div class="qk">${QUICK.map(([i, l, h]) => `<a href="${h}"><i>${icon(i, 22)}</i>${l}</a>`).join('')}</div>
      ${H.length ? section('Lanjutkan Menonton', 'history', row(H.map(x => card(x, { href: `#/watch/${x.id}/${x.ep}`, badge: 'EP ' + x.ep, progress: x.pct, sub: 'Episode ' + x.ep }))), '#/library') : ''}
      ${U.length ? section('Episode Terbaru', 'sparkles', row(U.map(x => card(norm(x.media), { badge: 'EP ' + x.episode }))), '#/list/airing') : ''}
      ${ks.map(k => section(LISTS[k].title, LISTS[k].icon, row(d[k].media.map(m => card(norm(m)))), '#/list/' + k)).join('')}</div>`);
    const sl = $('.sl'), dots = $$('.dd i');
    let n = 0;
    sl.onscroll = () => { n = Math.round(sl.scrollLeft / sl.clientWidth); dots.forEach((x, k) => x.classList.toggle('on', k === n)); };
    const iv = setInterval(() => sl.scrollTo({ left: sl.clientWidth * ((n + 1) % S.length), behavior: 'smooth' }), 4500);
    onLeave(() => clearInterval(iv));
  } catch (e) { if (alive()) { mount(`<div class="w">${bar()}<div id="er"></div></div>`); errorView($('#er'), e, () => home({ alive })); } }
}
route('/', home, { tab: 'home' });
