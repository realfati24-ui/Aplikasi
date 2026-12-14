import { route } from '../core/router.js';
import { $, $$, mount, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { settings } from '../core/settings.js';
import { wp } from '../core/progress.js';
import { toast } from '../core/toast.js';
import { userSources, saveSources } from '../sources/registry.js';

const sw = (k, on) => `<label class="sw"><input type="checkbox" data-k="${k}" ${on ? 'checked' : ''}><i></i></label>`;
function view() {
  const s = settings.get(), src = userSources();
  mount(`<div class="w"><h1 class="pg-t">${icon('settings', 22)} Setelan</h1>
  <div class="set">
    <div class="set-r"><span>${icon(s.theme === 'light' ? 'sun' : 'moon', 18)} Tema terang</span>${sw('light', s.theme === 'light')}</div>
    <div class="set-r"><span>${icon('play', 18)} Putar otomatis</span>${sw('autoplay', s.autoplay)}</div>
    <div class="set-r"><span>${icon('next', 18)} Lanjut episode berikutnya otomatis</span>${sw('autoNext', s.autoNext)}</div>
    <div class="set-r"><span>${icon('gauge', 18)} Kecepatan awal</span><select data-k="speed">${[0.75, 1, 1.25, 1.5, 2].map(v => `<option ${v === s.speed ? 'selected' : ''} value="${v}">${v}x</option>`).join('')}</select></div>
    <div class="set-r"><span>${icon('fwd', 18)} Lompat maju/mundur</span><select data-k="skip">${[5, 10, 15, 30].map(v => `<option ${v === s.skip ? 'selected' : ''} value="${v}">${v} dtk</option>`).join('')}</select></div>
  </div>
  <h2 class="sub">${icon('tv', 16)} Sumber video</h2>
  <p class="note">${icon('info', 14)} NimeKu tidak membawa sumber video sendiri. Tambahkan server atau berkas video yang Anda miliki/berhak putar. Lihat README untuk format.</p>
  <div class="srcs">${src.length ? src.map((x, i) => `<div class="src"><div><b>${esc(x.name)}</b><small>${x.kind === 'manifest' ? 'Manifest JSON' : 'Pola URL'} | ${esc(x.value)}</small></div>${sw('s' + i, x.enabled !== false)}<button class="ib" data-del="${i}" aria-label="Hapus">${icon('trash', 16)}</button></div>`).join('') : '<p class="note">Belum ada sumber.</p>'}</div>
  <form class="addsrc" id="f" onsubmit="return false"><input id="sn" placeholder="Nama sumber"><select id="sk"><option value="template">Pola URL (m3u8/mp4)</option><option value="manifest">Manifest JSON</option></select><input id="sv" placeholder="https://server-anda.com/{id}/{ep}.m3u8"><button class="btn" id="sa">${icon('plus', 16)} Tambah sumber</button></form>
  <p class="note">Placeholder pola URL: {id} ID AniList, {ep} nomor episode, {ep2} dua digit, {ep3} tiga digit, {slug} judul-slug, {title} judul.</p>
  <h2 class="sub">${icon('history', 16)} Data</h2>
  <div class="act"><button class="btn s" id="ch">${icon('trash', 16)} Hapus riwayat tonton</button></div>
  <p class="note center">NimeKu 2.0 | Data katalog dari AniList</p></div>`);

  $$('input[data-k],select[data-k]').forEach(el => el.onchange = () => {
    const k = el.dataset.k;
    if (k === 'light') settings.set({ theme: el.checked ? 'light' : 'dark' });
    else if (k === 'speed' || k === 'skip') settings.set({ [k]: +el.value });
    else if (k.startsWith('s')) { const l = userSources(); l[+k.slice(1)].enabled = el.checked; saveSources(l); return; }
    else settings.set({ [k]: el.checked });
    settings.applyTheme();
  });
  $$('[data-del]').forEach(b => b.onclick = () => { const l = userSources(); l.splice(+b.dataset.del, 1); saveSources(l); view(); });
  $('#sk').onchange = e => { $('#sv').placeholder = e.target.value === 'manifest' ? 'https://server-anda.com/manifest.json' : 'https://server-anda.com/{id}/{ep}.m3u8'; };
  $('#sa').onclick = () => {
    const name = $('#sn').value.trim(), value = $('#sv').value.trim();
    if (!name || !/^https?:\/\//i.test(value)) return toast('Isi nama dan URL (http/https)');
    const l = userSources(); l.push({ id: 's' + Date.now(), name, kind: $('#sk').value, value, enabled: true });
    saveSources(l); toast('Sumber ditambahkan'); view();
  };
  $('#ch').onclick = () => { wp.clear(); toast('Riwayat dihapus'); };
}
route('/settings', view, { tab: 'settings' });
