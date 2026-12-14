import { route, go, onLeave } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { loadAnime, norm, episodeCount } from '../core/api.js';
import { icon } from '../core/icons.js';
import { settings } from '../core/settings.js';
import { wp } from '../core/progress.js';
import { toast } from '../core/toast.js';
import { episodesBlock, bindEpisodes } from '../ui/episodes.js';
import { errorView } from '../ui/empty.js';
import { mountComments } from '../ui/comments.js';
import { createPlayer } from '../player/player.js';
import { resolveAll } from '../sources/registry.js';
import { pick, LANG } from '../sources/pick.js';
import { local } from '../sources/local.js';
import { isPremium } from '../cloud/profile.js';
import { stats } from '../cloud/community.js';
import * as dl from '../downloads/manager.js';

async function watch({ params, alive }) {
  const id = +params.id, ep = +params.ep;
  mount(`<div class="watch"><div class="pl-slot" id="pl"><div class="pl-ph"><div class="pl-spin"></div></div></div><div class="w" id="wb"><div class="msg">Memuat...</div></div></div>`);
  let m;
  try { m = await loadAnime(id); } catch (e) { if (alive()) errorView($('#wb'), e, () => watch({ params, alive })); return; }
  if (!alive()) return;
  const a = { ...norm(m), genres: m.genres || [] }, total = episodeCount(m);
  if (!(ep >= 1 && ep <= total)) { go(`/watch/${id}/1`); return; }
  let player = null, streams = [], sel = { server: null, lang: null, q: null }, current = null, logged = false;
  onLeave(() => { if (player) player.destroy(); });

  mount(`<div class="watch"><div class="pl-slot" id="pl"></div><div class="w">
    <div class="wt"><button class="ib" data-back aria-label="Kembali">${icon('back', 20)}</button><div><b>${esc(a.title)}</b><small>Episode ${ep} dari ${total}</small></div><a class="ib" href="#/anime/${id}" aria-label="Detail">${icon('info', 20)}</a></div>
    <div class="act"><a class="btn s ${ep > 1 ? '' : 'dis'}" href="#/watch/${id}/${Math.max(1, ep - 1)}">${icon('back', 16)} Sebelumnya</a><a class="btn ${ep < total ? '' : 'dis'}" href="#/watch/${id}/${Math.min(total, ep + 1)}">Berikutnya ${icon('chevR', 16)}</a></div>
    <div id="opts"><span class="note">Mencari sumber...</span></div><div id="srcerr"></div>
    <h2 class="sub">${icon('list', 16)} Episode</h2>${episodesBlock(id, total, ep)}
    <h2 class="sub">${icon('message', 16)} Komentar Episode ${ep}</h2><div id="cmw"></div></div></div>`);
  document.querySelector('[data-back]').onclick = () => (history.length > 1 ? history.back() : go('/anime/' + id));
  bindEpisodes(document);
  $('#pl').innerHTML = '<div class="pl-ph"><div class="pl-spin"></div></div>';
  mountComments($('#cmw'), { animeId: id, ep });

  const start = (r, startAt) => {
    if (!r || !r.stream) { $('#pl').innerHTML = `<div class="pl-ph col">${icon('tv', 40)}<b>Belum ada sumber video</b><small>Tambahkan sumber di Setelan, atau putar file dari perangkat.</small></div>`; return; }
    if (player) player.destroy();
    current = r;
    const saved = wp.get(id, ep), s = r.stream;
    player = createPlayer($('#pl'), {
      stream: s, title: `${a.title} - Episode ${ep}`, hasNext: ep < total, premium: isPremium(),
      startAt: startAt != null ? startAt : saved && saved.d && saved.t / saved.d < 0.95 ? saved.t : 0,
      onProgress: (t, d) => wp.save(a, ep, t, d),
      onNext: () => go(`/watch/${id}/${ep + 1}`),
      onEnded: () => { if (settings.get().autoNext && ep < total) go(`/watch/${id}/${ep + 1}`); else toast('Episode selesai'); },
    });
    if (!logged) { logged = true; stats.logView(id, ep); }
  };
  const chips = (k, items, cur) => items.map(([v, l, lock]) => `<button class="chip ${String(v) === String(cur) ? 'on' : ''}" data-k="${k}" data-v="${esc(v)}">${esc(l)}</button>`).join('');
  const render = () => {
    const r = pick(streams, sel, settings.get());
    let h = '';
    if (r) {
      if (r.servers.length > 1) h += `<h2 class="sub">${icon('tv', 16)} Server</h2><div class="chips wrap">${chips('server', r.servers.map(s => [s, s]), r.server)}</div>`;
      if (r.langs.length > 1) h += `<h2 class="sub">${icon('captions', 16)} Audio dan subtitle</h2><div class="chips wrap">${chips('lang', r.langs.map(l => [l, LANG[l] || l]), r.lang)}</div>`;
      const qs = [...new Set(r.qs.map(s => s.q))];
      if (qs.length > 1) h += `<h2 class="sub">${icon('gauge', 16)} Kualitas</h2><div class="chips wrap">${chips('q', qs.map(q => [q, q ? q + 'p' : 'Auto']), r.stream.q)}</div>`;
    }
    const dlable = r && r.stream && !['hls', 'youtube'].includes(r.stream.type) && r.server !== 'Unduhan';
    h += `<div class="act" style="margin-top:12px"><button class="btn s" id="lf">${icon('folder', 16)} File perangkat</button>${dlable ? `<button class="btn s" id="dlb">${icon('download', 16)} Unduh episode</button>` : ''}</div>`;
    if (!r) h = `<p class="note">${icon('info', 14)} Belum ada sumber. Admin dapat menambahkan server lewat dashboard, atau tambahkan sumber sendiri di Setelan.</p>` + h;
    $('#opts').innerHTML = h;
    return r;
  };
  const res = await resolveAll(a, ep).catch(() => ({ streams: [], errors: [] }));
  if (!alive()) return;
  streams = res.streams;
  const d = dl.find(id, ep);
  if (d && d.status === 'done') streams.unshift({ url: dl.playUrl(d), type: 'video', server: 'Unduhan', lang: '', q: 0, label: 'Offline', subs: [], skip: {} });
  const lf = local.get(id, ep); if (lf) streams.unshift({ ...lf, server: 'Perangkat', lang: '', q: 0, subs: [], skip: {} });
  if (res.errors.length) $('#srcerr').innerHTML = res.errors.map(r => `<p class="note warn">${icon('alert', 14)} ${esc(r.name)}: ${esc(r.error)}</p>`).join('');
  start(render());

  const onClick = async e => {
    if (!alive()) return;
    const c = e.target.closest('#opts [data-k]');
    if (c) {
      const k = c.dataset.k; sel[k] = k === 'q' ? +c.dataset.v : c.dataset.v;
      if (k === 'server') { sel.lang = null; sel.q = null; } else if (k === 'lang') sel.q = null;
      const t = player ? player.time() : 0, r = render(); start(r, t); return;
    }
    if (e.target.closest('#lf')) {
      const s = await local.pick(id, ep); if (!s) return;
      streams.unshift({ ...s, server: 'Perangkat', lang: '', q: 0, subs: [], skip: {} }); sel = { server: 'Perangkat', lang: null, q: null }; start(render(), 0); return;
    }
    if (e.target.closest('#dlb') && current) {
      try { dl.add({ animeId: id, ep, title: `${a.title} - Ep ${ep}`, cover: a.cover, url: current.stream.url, quality: current.stream.label }); toast('Masuk antrean unduhan'); } catch (x) { toast(x.message); }
    }
  };
  document.addEventListener('click', onClick);
  onLeave(() => document.removeEventListener('click', onClick));
}
route('/watch/:id/:ep', watch, { chrome: false });
