import { route, onLeave } from '../core/router.js';
import { $, $$, mount, esc } from '../core/dom.js';
import { gql, M, norm, title, season } from '../core/api.js';
import { LISTS } from '../data/lists.js';
import { GENRES, gkey } from '../data/genres.js';
import { icon } from '../core/icons.js';
import { card } from '../ui/card.js';
import { section, row } from '../ui/section.js';
import { skeletonRow } from '../ui/skeleton.js';
import { topbar } from '../ui/topbar.js';
import { errorView } from '../ui/empty.js';
import { wp, tasteGenres } from '../core/progress.js';
import { enabled } from '../cloud/client.js';
import { stats } from '../cloud/community.js';

const QUICK = [['sparkles', 'Terbaru', '#/list/airing'], ['flame', 'Populer', '#/list/trending'], ['trophy', 'Ranking', '#/ranking'], ['grid', 'Genre', '#/genre'], ['calendar', 'Jadwal', '#/schedule']];
const bar = () => topbar({ logo: true, right: `<a class="ib" href="#/notifications" aria-label="Notifikasi">${icon('bell', 20)}</a><a class="ib" href="#/search" aria-label="Cari">${icon('search', 20)}</a>` });
const byIds = ids => (ids.length ? gql(`query($ids:[Int]){Page(perPage:20){media(id_in:$ids,type:ANIME){${M}}}}`, { ids }).then(d => ids.map(i => d.Page.media.find(m => m.id === i)).filter(Boolean)) : Promise.resolve([]));

async function extras(alive, vis) {
  const host = $('#ex'); if (!host) return;
  const add = html => { if (alive() && html) host.insertAdjacentHTML('beforeend', html); };
  const jobs = [];
  // Pilihan editor (dikelola admin; tanpa server -> skor tertinggi musim ini)
  jobs.push((async () => {
    let list = [];
    if (enabled()) { try { list = await byIds((await stats.editorPicks()).map(x => x.anime_id)); } catch { /* lanjut */ } }
    if (!list.length) list = (await gql(`query($s:MediaSeason,$y:Int){Page(perPage:12){media(type:ANIME,isAdult:false,season:$s,seasonYear:$y,sort:SCORE_DESC){${M}}}}`, season())).Page.media;
    return section('Pilihan Editor', 'award', row(list.filter(vis).map(m => card(norm(m)))));
  })());
  // Rekomendasi berdasarkan riwayat tonton
  const tg = tasteGenres(3), seen = new Set(wp.recent().map(x => x.id));
  if (tg.length) jobs.push(gql(`query($g:[String]){Page(perPage:20){media(type:ANIME,isAdult:false,genre_in:$g,sort:POPULARITY_DESC){${M}}}}`, { g: tg }).then(d => section('Rekomendasi untuk Anda', 'sparkles', row(d.Page.media.filter(m => !seen.has(m.id) && vis(m)).slice(0, 12).map(m => card(norm(m)))))));
  // Paling banyak ditonton (data penonton aplikasi ini)
  if (enabled()) jobs.push(stats.topWatched(7, 12).then(r => byIds(r.map(x => x.anime_id))).then(l => (l.length ? section('Paling Banyak Ditonton', 'eye', row(l.filter(vis).map(m => card(norm(m)))), '#/ranking') : '')).catch(() => ''));
  // Berdasarkan genre (acak dua genre)
  [...GENRES].sort(() => Math.random() - 0.5).slice(0, 2).forEach(gn => jobs.push(
    gql(`query($g:String,$t:String){Page(perPage:12){media(type:ANIME,isAdult:false,genre:$g,tag:$t,sort:POPULARITY_DESC){${M}}}}`, { g: gn[3] === 'g' ? gn[0] : null, t: gn[3] === 't' ? gn[0] : null })
      .then(d => section(gn[1], gn[2], row(d.Page.media.filter(vis).map(m => card(norm(m)))), '#/genre'))));
  for (const j of jobs) { try { add(await j); } catch { /* lewati bagian yang gagal */ } }
}

async function home({ alive }) {
  mount(`<div class="w">${bar()}<div class="sl-skel"></div>${skeletonRow(5)}</div>`);
  try {
    const ks = Object.keys(LISTS), now = Math.floor(Date.now() / 1000);
    const q = `query($s:MediaSeason,$y:Int,$n:Int,$m:Int){recent:Page(perPage:30){airingSchedules(airingAt_lesser:$n,airingAt_greater:$m,sort:TIME_DESC){episode media{${M} isAdult countryOfOrigin}}}${ks.map(k => `${k}:Page(perPage:12){media(type:ANIME,isAdult:false,${LISTS[k].args}){${M}}}`).join('')}}`;
    const hid = enabled() ? stats.hidden().then(r => new Set(r.map(x => x.anime_id))).catch(() => new Set()) : Promise.resolve(new Set());
    const [d, hs] = await Promise.all([gql(q, { ...season(), n: now, m: now - 172800 }), hid]);
    if (!alive()) return;
    const vis = m => !hs.has(m.id);
    const S = d.trending.media.filter(m => m.bannerImage && vis(m)).slice(0, 5);
    const seen = {};
    const U = d.recent.airingSchedules.filter(x => !x.media.isAdult && x.media.countryOfOrigin === 'JP' && vis(x.media) && !seen[x.media.id] && (seen[x.media.id] = 1)).slice(0, 14);
    const H = wp.recent().slice(0, 12);
    mount(`<div class="w">${bar()}
      <div class="sl">${S.map(h => `<a class="hs" href="#/anime/${h.id}" style="background-image:url('${esc(h.bannerImage)}')"><div><small>${icon('flame', 13)} Tren | ${icon('star', 12)} ${h.averageScore ? (h.averageScore / 10).toFixed(1) : '-'}</small><b>${esc(title(h))}</b><small>${esc((h.genres || []).slice(0, 3).join(' | '))}</small><span class="btn sm">${icon('play', 14)} Lihat</span></div></a>`).join('')}</div>
      <div class="dd">${S.map((_, i) => `<i class="${i ? '' : 'on'}"></i>`).join('')}</div>
      <div class="qk">${QUICK.map(([i, l, h]) => `<a href="${h}"><i>${icon(i, 22)}</i>${l}</a>`).join('')}</div>
      ${H.length ? section('Lanjutkan Menonton', 'history', row(H.map(x => card(x, { href: `#/watch/${x.id}/${x.ep}`, badge: 'EP ' + x.ep, progress: x.pct, sub: 'Episode ' + x.ep }))), '#/library') : ''}
      ${U.length ? section('Episode Terbaru', 'sparkles', row(U.map(x => card(norm(x.media), { badge: 'EP ' + x.episode }))), '#/list/airing') : ''}
      ${ks.map(k => section(LISTS[k].title, LISTS[k].icon, row(d[k].media.filter(vis).map(m => card(norm(m)))), '#/list/' + k)).join('')}
      <div id="ex"></div></div>`);
    const sl = $('.sl'), dots = $$('.dd i');
    let n = 0;
    sl.onscroll = () => { n = Math.round(sl.scrollLeft / sl.clientWidth); dots.forEach((x, k) => x.classList.toggle('on', k === n)); };
    const iv = setInterval(() => sl.scrollTo({ left: sl.clientWidth * ((n + 1) % S.length), behavior: 'smooth' }), 4500);
    onLeave(() => clearInterval(iv));
    extras(alive, vis);
  } catch (e) { if (alive()) { mount(`<div class="w">${bar()}<div id="er"></div></div>`); errorView($('#er'), e, () => home({ alive })); } }
}
route('/', home, { tab: 'home' });
