import { route, go, onLeave } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { loadAnime, norm, title, episodeCount } from '../core/api.js';
import { icon } from '../core/icons.js';
import { settings } from '../core/settings.js';
import { wp } from '../core/progress.js';
import { toast } from '../core/toast.js';
import { episodesBlock, bindEpisodes } from '../ui/episodes.js';
import { errorView } from '../ui/empty.js';
import { createPlayer } from '../player/player.js';
import { resolveAll } from '../sources/registry.js';
import { local } from '../sources/local.js';

async function watch({ params, alive }) {
  const id = +params.id, ep = +params.ep;
  mount(`<div class="watch"><div class="pl-slot" id="pl"><div class="pl-ph"><div class="pl-spin"></div></div></div><div class="w" id="wb"><div class="msg">Memuat...</div></div></div>`);
  let m;
  try { m = await loadAnime(id); } catch (e) { if (alive()) errorView($('#wb'), e, () => watch({ params, alive })); return; }
  if (!alive()) return;
  const a = norm(m), total = episodeCount(m);
  if (!(ep >= 1 && ep <= total)) { go(`/watch/${id}/1`); return; }
  let player = null, streams = [], idx = 0;
  onLeave(() => { if (player) player.destroy(); document.removeEventListener('click', onClick); });
  const key = () => `Episode ${ep}`;

  const play = (s, startAt) => {
    if (player) player.destroy();
    const saved = wp.get(id, ep);
    player = createPlayer($('#pl'), {
      stream: s, title: `${a.title} - ${key()}`, hasNext: ep < total,
      startAt: startAt != null ? startAt : saved && saved.d && saved.t / saved.d < 0.95 ? saved.t : 0,
      onProgress: (t, d) => wp.save(a, ep, t, d),
      onNext: () => go(`/watch/${id}/${ep + 1}`),
      onEnded: () => { if (settings.get().autoNext && ep < total) go(`/watch/${id}/${ep + 1}`); else toast('Episode selesai'); },
    });
  };
  const nothing = () => {
    $('#pl').innerHTML = `<div class="pl-ph col">${icon('tv', 40)}<b>Belum ada sumber video</b><small>Tambahkan sumber video milik Anda di Setelan, atau putar file dari perangkat.</small></div>`;
  };
  const renderChips = () => {
    $('#src').innerHTML = streams.map((s, i) => `<button class="chip ${i === idx ? 'on' : ''}" data-i="${i}">${esc(s.label === s.name ? s.name : s.name + ' ' + s.label)}</button>`).join('') +
      `<button class="chip" id="lf">${icon('folder', 14)} File perangkat</button>`;
  };

  mount(`<div class="watch"><div class="pl-slot" id="pl"></div><div class="w">
    <div class="wt"><button class="ib" data-back aria-label="Kembali">${icon('back', 20)}</button><div><b>${esc(a.title)}</b><small>${key()} dari ${total}</small></div><a class="ib" href="#/anime/${id}" aria-label="Detail">${icon('info', 20)}</a></div>
    <div class="act"><a class="btn s ${ep > 1 ? '' : 'dis'}" href="#/watch/${id}/${Math.max(1, ep - 1)}">${icon('back', 16)} Sebelumnya</a><a class="btn ${ep < total ? '' : 'dis'}" href="#/watch/${id}/${Math.min(total, ep + 1)}">Berikutnya ${icon('chevR', 16)}</a></div>
    <h2 class="sub">${icon('tv', 16)} Sumber</h2><div class="chips wrap" id="src"><span class="note">Mencari sumber...</span></div><div id="srcerr"></div>
    <h2 class="sub">${icon('list', 16)} Episode</h2>${episodesBlock(id, total, ep)}</div></div>`);
  document.querySelector('[data-back]').onclick = () => (history.length > 1 ? history.back() : go('/anime/' + id));
  bindEpisodes(document);
  $('#pl').innerHTML = '<div class="pl-ph"><div class="pl-spin"></div></div>';

  const res = await resolveAll(a, ep).catch(() => []);
  if (!alive()) return;
  const lf = local.get(id, ep);
  streams = res.flatMap(r => r.streams.map(s => ({ ...s, name: r.name })));
  if (lf) streams.unshift({ ...lf, name: 'Perangkat' });
  const errs = res.filter(r => r.error);
  if (errs.length) $('#srcerr').innerHTML = errs.map(r => `<p class="note warn">${icon('alert', 14)} ${esc(r.name)}: ${esc(r.error)}</p>`).join('');
  renderChips();
  if (streams.length) play(streams[0]); else nothing();

  document.addEventListener('click', onClick);
  async function onClick(e) {
    if (!alive()) return;
    const c = e.target.closest('#src .chip');
    if (!c) return;
    if (c.id === 'lf') {
      const s = await local.pick(id, ep);
      if (!s) return;
      streams.unshift({ ...s, name: 'Perangkat' }); idx = 0; renderChips(); play(streams[0], 0);
      return;
    }
    const i = +c.dataset.i;
    if (i === idx && player) return;
    const t = player ? player.time() : 0;
    idx = i; renderChips(); play(streams[i], t);
  }
}
route('/watch/:id/:ep', watch, { chrome: false });
