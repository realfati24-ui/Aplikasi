import { route } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { gql, M, title } from '../core/api.js';
import { pad } from '../core/format.js';
import { icon } from '../core/icons.js';
import { empty } from '../ui/empty.js';
let sd = 0;
async function schedule({ alive }) {
  const D = ['Min', 'Sen', 'Sel', 'Rab', 'Kam', 'Jum', 'Sab'];
  const days = [...Array(7)].map((_, i) => { const d = new Date(); d.setHours(0, 0, 0, 0); d.setDate(d.getDate() + i); return d; });
  mount(`<div class="w"><h1 class="pg-t">${icon('calendar', 22)} Jadwal Tayang</h1><div class="chips">${days.map((d, i) => `<button class="chip ${i === sd ? 'on' : ''}" data-i="${i}">${i ? D[d.getDay()] + ' ' + d.getDate() : 'Hari ini'}</button>`).join('')}</div><div id="rs"><div class="msg">Memuat...</div></div></div>`);
  $('.chips').onclick = e => { const b = e.target.closest('.chip'); if (b) { sd = +b.dataset.i; schedule({ alive }); } };
  const a = Math.floor(days[sd] / 1000), z = a + 86400;
  try {
    const d = await gql(`query($a:Int,$z:Int){Page(perPage:50){airingSchedules(airingAt_greater:$a,airingAt_lesser:$z,sort:TIME){airingAt episode media{${M} isAdult countryOfOrigin}}}}`, { a, z });
    if (!alive()) return;
    const l = d.Page.airingSchedules.filter(x => !x.media.isAdult && x.media.countryOfOrigin === 'JP');
    $('#rs').innerHTML = l.length ? l.map(x => { const m = x.media, h = new Date(x.airingAt * 1000); return `<a class="sch" href="#/anime/${m.id}"><img src="${esc(m.coverImage.large)}" alt=""><span><b>${esc(title(m))}</b><small>Episode ${x.episode}</small></span><span class="tm">${pad(h.getHours())}:${pad(h.getMinutes())}</span></a>`; }).join('') : empty('calendar', 'Tidak ada jadwal.');
  } catch { if (alive()) $('#rs').innerHTML = empty('alert', 'Gagal memuat jadwal.'); }
}
route('/schedule', schedule, { tab: 'schedule' });
