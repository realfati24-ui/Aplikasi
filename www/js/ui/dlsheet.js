import { $ } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { settings } from '../core/settings.js';
import { resolveAll } from '../sources/registry.js';
import { pick } from '../sources/pick.js';
import * as dl from '../downloads/manager.js';
import { modal } from './modal.js';

// Unduh beberapa episode sekaligus (hanya sumber MP4)
export function openDownloadSheet(a, total) {
  const m = modal(`<h2>${icon('download', 18)} Unduh episode</h2><div class="form">
    <div class="fl2"><input id="df" type="number" min="1" max="${total}" value="1"><input id="dt" type="number" min="1" max="${total}" value="${Math.min(total, 3)}"></div>
    <select id="dq"><option value="">Kualitas sesuai setelan</option><option value="360">360p</option><option value="480">480p</option><option value="720">720p</option><option value="1080">1080p</option></select>
    <button class="btn big" id="dg">${icon('download', 18)} Mulai unduh</button><div id="dlog" class="note"></div></div>`);
  $('#dg', m.el).onclick = async () => {
    const f = Math.max(1, +$('#df', m.el).value || 1), t = Math.min(total, +$('#dt', m.el).value || f), q = $('#dq', m.el).value;
    const log = $('#dlog', m.el); let ok = 0, fail = [];
    for (let ep = f; ep <= t; ep++) {
      log.textContent = `Memeriksa episode ${ep}...`;
      try {
        const { streams } = await resolveAll(a, ep);
        const r = pick(streams.filter(s => s.type !== 'hls' && s.type !== 'youtube'), { q: q ? +q : null }, settings.get());
        if (!r || !r.stream) throw Error('tidak ada sumber MP4');
        dl.add({ animeId: a.id, ep, title: `${a.title} - Ep ${ep}`, cover: a.cover, url: r.stream.url, quality: r.stream.label });
        ok++;
      } catch (e) { fail.push(`Ep ${ep}: ${e.message}`); if (/Batas|penuh/.test(e.message)) break; }
    }
    log.innerHTML = `${ok} episode masuk antrean.${fail.length ? '<br>' + fail.join('<br>') : ''}`;
  };
}
