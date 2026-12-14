import { route, onLeave } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { bytes } from '../core/format.js';
import { settings } from '../core/settings.js';
import { isNative } from '../core/native.js';
import * as dl from '../downloads/manager.js';
import { topbar, bindBack } from '../ui/topbar.js';
import { empty } from '../ui/empty.js';

const ST = { queued: 'Antre', downloading: 'Mengunduh', paused: 'Dijeda', done: 'Selesai', error: 'Gagal' };
route('/downloads', () => {
  const draw = () => {
    const l = dl.list(), max = settings.get().maxStorageMB * 1048576, u = dl.used();
    mount(`<div class="w">${topbar({ title: 'Unduhan', back: true })}
      ${isNative() ? '' : `<p class="note warn">${icon('alert', 14)} Unduhan offline hanya berfungsi di aplikasi Android.</p>`}
      <div class="xp"><div class="bar"><b style="width:${Math.min(100, (u / max) * 100)}%"></b></div><small>${icon('disk', 13)} ${bytes(u)} dari ${bytes(max)} | ${l.length}/${dl.limit()} episode</small></div>
      ${l.length ? l.map(x => { const pc = x.size ? Math.min(100, Math.round((x.got / x.size) * 100)) : 0; return `<div class="dl"><img src="${esc(x.cover)}" alt=""><div><b>${esc(x.title)}</b><small>Episode ${x.ep} ${x.quality ? '| ' + esc(x.quality) : ''} | ${ST[x.status] || x.status}${x.err ? ': ' + esc(x.err) : ''}</small><div class="bar"><b style="width:${x.status === 'done' ? 100 : pc}%"></b></div><small>${bytes(x.got)}${x.size ? ' / ' + bytes(x.size) : ''}</small></div>
        <div class="dl-a">${x.status === 'done' ? `<a class="ib" href="#/watch/${x.animeId}/${x.ep}" aria-label="Putar">${icon('play', 18)}</a>` : x.status === 'downloading' || x.status === 'queued' ? `<button class="ib" data-p="${x.key}" aria-label="Jeda">${icon('pause', 18)}</button>` : `<button class="ib" data-r="${x.key}" aria-label="Lanjut">${icon('refresh', 18)}</button>`}<button class="ib" data-d="${x.key}" aria-label="Hapus">${icon('trash', 18)}</button></div></div>`; }).join('') : empty('download', 'Belum ada unduhan.<br>Buka halaman tonton lalu ketuk Unduh (sumber MP4).')}</div>`);
    bindBack(document);
    document.querySelectorAll('[data-p]').forEach(b => { b.onclick = () => dl.pause(b.dataset.p); });
    document.querySelectorAll('[data-r]').forEach(b => { b.onclick = () => dl.resume(b.dataset.r); });
    document.querySelectorAll('[data-d]').forEach(b => { b.onclick = () => dl.remove(b.dataset.d); });
  };
  draw();
  let last = 0;
  const off = dl.onChange(() => { if (Date.now() - last > 800) { last = Date.now(); draw(); } });
  onLeave(off);
}, { tab: 'me' });
