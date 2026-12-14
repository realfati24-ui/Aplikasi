import { route } from '../core/router.js';
import { $, $$, mount, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { t } from '../core/i18n.js';
import { settings } from '../core/settings.js';
import { wp } from '../core/progress.js';
import { clearCache } from '../core/api.js';
import { toast } from '../core/toast.js';
import { userSources, saveSources } from '../sources/registry.js';
import { isPremium, saveProfile, profile } from '../cloud/profile.js';
import { user } from '../cloud/client.js';
import { refreshAll, ensurePermission } from '../notify/local.js';

const sw = (k, on) => `<label class="sw"><input type="checkbox" data-k="${k}" ${on ? 'checked' : ''}><i></i></label>`;
const sel = (k, cur, o) => `<select data-k="${k}">${o.map(([v, l]) => `<option value="${v}" ${String(v) === String(cur) ? 'selected' : ''}>${l}</option>`).join('')}</select>`;
const row = (ic, label, ctl) => `<div class="set-r"><span>${icon(ic, 18)} ${label}</span>${ctl}</div>`;

function view() {
  const s = settings.get(), src = userSources(), prem = isPremium(), p = profile();
  mount(`<div class="w"><h1 class="pg-t">${icon('settings', 22)} ${t('settings')}</h1>
  <h2 class="sub">${icon('sun', 16)} Tampilan</h2><div class="set">
    ${row('sun', t('theme'), sel('theme', s.theme, [['dark', 'Gelap'], ['light', 'Terang'], ['sakura', prem ? 'Sakura (Premium)' : 'Sakura (khusus Premium)']]))}
    ${row('globe', t('language'), sel('lang', s.lang, [['id', 'Bahasa Indonesia'], ['en', 'English']]))}</div>
  <h2 class="sub">${icon('play', 16)} Pemutar</h2><div class="set">
    ${row('gauge', 'Kualitas video', sel('quality', s.quality, [['auto', 'Otomatis'], ['360', '360p'], ['480', '480p'], ['720', '720p'], ['1080', '1080p (Premium)']]))}
    ${row('captions', 'Audio dan subtitle utama', sel('audio', s.audio, [['sub-id', 'Sub Indonesia'], ['sub-en', 'Sub English'], ['dub-ja', 'Dub Jepang'], ['dub-en', 'Dub English']]))}
    ${row('captions', 'Bahasa subtitle', sel('subLang', s.subLang, [['id', 'Indonesia'], ['en', 'English'], ['off', 'Mati']]))}
    ${row('captions', 'Ukuran subtitle', sel('subSize', s.subSize, [['sm', 'Kecil'], ['md', 'Sedang'], ['lg', 'Besar']]))}
    ${row('captions', 'Latar subtitle', sw('subBg', s.subBg))}
    ${row('play', 'Putar otomatis', sw('autoplay', s.autoplay))}
    ${row('next', 'Episode berikutnya otomatis', sw('autoNext', s.autoNext))}
    ${row('skip', 'Lewati opening/ending otomatis', sw('autoSkip', s.autoSkip))}
    ${row('pip', 'PiP saat keluar aplikasi', sw('pip', s.pip))}
    ${row('gauge', 'Kecepatan awal', sel('speed', s.speed, [0.75, 1, 1.25, 1.5, 2].map(v => [v, v + 'x'])))}
    ${row('fwd', 'Lompat maju/mundur', sel('skip', s.skip, [5, 10, 15, 30].map(v => [v, v + ' dtk'])))}</div>
  <h2 class="sub">${icon('wifi', 16)} Data dan penyimpanan</h2><div class="set">
    ${row('bolt', t('saver') + ' (maks. 480p)', sw('saver', s.saver))}
    ${row('wifi', t('wifi'), sw('wifiOnly', s.wifiOnly))}
    ${row('disk', 'Batas penyimpanan unduhan', sel('maxStorageMB', s.maxStorageMB, [[500, '500 MB'], [1000, '1 GB'], [2000, '2 GB'], [5000, '5 GB'], [10000, '10 GB']]))}</div>
  <div class="act"><button class="btn s" id="cc">${icon('trash', 16)} ${t('clear')}</button><button class="btn s" id="ch">${icon('history', 16)} Hapus riwayat tonton</button></div>
  <h2 class="sub">${icon('bell', 16)} ${t('notifications')}</h2><div class="set">
    ${row('heart', 'Episode baru anime favorit/ditonton', sw('notifFav', s.notifFav))}
    ${row('calendar', 'Pengingat jadwal anime', sw('notifRemind', s.notifRemind))}
    ${row('message', 'Komentar dan balasan (pusat notifikasi)', sw('notifSocial', s.notifSocial))}</div>
  <h2 class="sub">${icon('shield', 16)} ${t('privacy')}</h2><div class="set">
    ${row('eye', t('hide.stats'), user() ? sw('hideStats', !!(p && p.hide_stats)) : '<small>Masuk dulu</small>')}</div>
  <h2 class="sub">${icon('tv', 16)} Sumber video pribadi</h2>
  <p class="note">${icon('info', 14)} Server dari admin tampil otomatis. Di sini Anda bisa menambah sumber milik sendiri.</p>
  <div class="srcs">${src.length ? src.map((x, i) => `<div class="src"><div><b>${esc(x.name)}</b><small>${x.kind === 'manifest' ? 'Manifest JSON' : 'Pola URL'} | ${esc(x.value)}</small></div>${sw('s' + i, x.enabled !== false)}<button class="ib" data-del="${i}" aria-label="Hapus">${icon('trash', 16)}</button></div>`).join('') : '<p class="note">Belum ada sumber pribadi.</p>'}</div>
  <form class="addsrc" onsubmit="return false"><input id="sn" placeholder="Nama sumber"><select id="sk"><option value="template">Pola URL (m3u8/mp4)</option><option value="manifest">Manifest JSON</option></select><input id="sv" placeholder="https://server-anda.com/{id}/{ep}.m3u8"><button class="btn" id="sa">${icon('plus', 16)} Tambah sumber</button></form>
  <p class="note">Placeholder: {id} ID AniList, {ep}, {ep2}, {ep3}, {slug}, {title}.</p>
  <p class="note center">NimeKu 3.0 | Data katalog dari AniList</p></div>`);

  $$('input[data-k],select[data-k]').forEach(el => el.onchange = async () => {
    const k = el.dataset.k, v = el.type === 'checkbox' ? el.checked : el.value;
    if (k.length > 1 && k[0] === 's' && /^s\d+$/.test(k)) { const l = userSources(); l[+k.slice(1)].enabled = v; saveSources(l); return; }
    if (k === 'hideStats') { try { await saveProfile({ hide_stats: v }); } catch (e) { toast(e.message); } return; }
    if (k === 'theme' && v === 'sakura' && !prem) { el.value = s.theme; toast('Tema Sakura khusus Premium'); return; }
    if (k === 'quality' && v === '1080' && !prem) { toast('1080p khusus Premium; sumber gratis maksimal 720p'); }
    const num = ['speed', 'skip', 'maxStorageMB'].includes(k);
    settings.set({ [k]: num ? +v : v });
    settings.applyTheme();
    if (['lang'].includes(k)) view();
    if (['notifFav', 'notifRemind'].includes(k) && v) { if (!(await ensurePermission())) toast('Izin notifikasi tidak diberikan'); }
    if (['notifFav', 'notifRemind'].includes(k)) refreshAll();
  });
  $$('[data-del]').forEach(b => { b.onclick = () => { const l = userSources(); l.splice(+b.dataset.del, 1); saveSources(l); view(); }; });
  $('#sk').onchange = e => { $('#sv').placeholder = e.target.value === 'manifest' ? 'https://server-anda.com/manifest.json' : 'https://server-anda.com/{id}/{ep}.m3u8'; };
  $('#sa').onclick = () => {
    const name = $('#sn').value.trim(), value = $('#sv').value.trim();
    if (!name || !/^https?:\/\//i.test(value)) return toast('Isi nama dan URL (http/https)');
    const l = userSources(); l.push({ id: 's' + Date.now(), name, kind: $('#sk').value, value, enabled: true });
    saveSources(l); toast('Sumber ditambahkan'); view();
  };
  $('#ch').onclick = () => { wp.clear(); toast('Riwayat dihapus'); };
  $('#cc').onclick = async () => {
    clearCache();
    try { if (window.caches) for (const k of await caches.keys()) await caches.delete(k); } catch { /* abaikan */ }
    toast('Cache dihapus');
  };
}
route('/settings', view, { tab: 'me' });
