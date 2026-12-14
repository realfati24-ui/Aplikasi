import { $, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { fmtTime } from '../core/format.js';
import { settings } from '../core/settings.js';
import { toast } from '../core/toast.js';
import { loadHls } from './hls-loader.js';
import { lockLandscape, unlock } from './orientation.js';
import { embedUrl } from '../sources/youtube.js';

const SPEEDS = [0.75, 1, 1.25, 1.5, 2];
const FREE_H = 720;

// o: {stream, title, startAt, hasNext, premium, onProgress(t,d), onEnded(), onNext()}
// stream: {url,type,subs:[{url,label,lang}],skip:{op:[s,e],ed:[s,e]}}
export function createPlayer(host, o) {
  if (o.stream.type === 'youtube') {
    host.innerHTML = `<div class="pl"><iframe src="${esc(embedUrl(o.stream.url))}" allow="autoplay; encrypted-media; picture-in-picture" allowfullscreen></iframe></div>`;
    return { destroy() { host.innerHTML = ''; }, time: () => 0 };
  }
  const st = settings.get();
  host.innerHTML = `<div class="pl ui" tabindex="0">
    <video playsinline webkit-playsinline preload="auto"></video>
    <div class="pl-spin"></div><div class="pl-err hide"></div>
    <button class="pl-skip hide" data-a="skip"></button>
    <div class="pl-ov">
      <div class="pl-top"><button class="pl-b" data-a="exit" aria-label="Keluar layar penuh">${icon('back', 22)}</button><span class="pl-title">${esc(o.title || '')}</span>
        <button class="pl-b hide" data-a="cc" aria-label="Subtitle">${icon('captions', 22)}</button><button class="pl-b" data-a="pip" aria-label="Picture in Picture">${icon('pip', 22)}</button>
        <button class="pl-b txt hide" data-a="quality" aria-label="Kualitas">Auto</button><button class="pl-b txt" data-a="speed" aria-label="Kecepatan">1x</button></div>
      <div class="pl-mid"><button class="pl-b big" data-a="rew" aria-label="Mundur">${icon('rew', 36)}</button><button class="pl-b huge" data-a="toggle" aria-label="Putar atau jeda">${icon('play', 42)}</button><button class="pl-b big" data-a="fwd" aria-label="Maju">${icon('fwd', 36)}</button></div>
      <div class="pl-bot"><span class="pl-t cur">0:00</span><input class="pl-seek" type="range" min="0" max="1000" value="0" aria-label="Posisi"><span class="pl-t dur">0:00</span>
        ${o.hasNext ? `<button class="pl-b" data-a="next" aria-label="Episode berikutnya">${icon('next', 22)}</button>` : ''}<button class="pl-b" data-a="full" aria-label="Layar penuh">${icon('expand', 22)}</button></div>
    </div></div>`;
  const root = $('.pl', host), v = $('video', root), seek = $('.pl-seek', root), skipBtn = $('.pl-skip', root);
  let hls = null, hideT, lastTap = 0, lastSave = 0, dead = false, full = false, seeking = false, ci = -1, qi = 0, qList = ['auto'];
  let si = SPEEDS.indexOf(st.speed); if (si < 0) si = 1;
  let skipTo = 0; const auto = {};
  const skipCfg = o.stream.skip || {};

  const show = () => { root.classList.add('ui'); clearTimeout(hideT); if (!v.paused) hideT = setTimeout(() => root.classList.remove('ui'), 3000); };
  const playIcon = () => { $('[data-a=toggle]', root).innerHTML = icon(v.paused ? 'play' : 'pause', 42); window.__nkPip = !!(st.pip && !v.paused && !dead); };
  const fail = msg => { $('.pl-spin', root).classList.add('hide'); const e = $('.pl-err', root); e.innerHTML = `${icon('alert', 28)}<p>${esc(msg)}</p><small>Coba server/kualitas lain, atau periksa tautan dan CORS.</small>`; e.classList.remove('hide'); };
  const jump = d => { v.currentTime = Math.max(0, Math.min(v.duration || 1e9, v.currentTime + d)); show(); };
  const qLabel = () => (qList[qi] === 'auto' ? 'Auto' : qList[qi] + 'p');

  async function attach() {
    const s = o.stream;
    try {
      if (s.type === 'hls') {
        let Hls = null; try { Hls = await loadHls(); } catch { /* pakai native */ }
        if (dead) return;
        if (Hls && Hls.isSupported()) {
          hls = new Hls({ maxBufferLength: 30 });
          hls.loadSource(s.url); hls.attachMedia(v);
          hls.on(Hls.Events.MANIFEST_PARSED, () => {
            const capH = st.saver ? 480 : o.premium ? Infinity : FREE_H;
            const hs = [...new Set(hls.levels.map(l => l.height).filter(h => h && h <= (o.premium ? Infinity : FREE_H)))].sort((a, b) => a - b);
            qList = ['auto', ...hs];
            let cap = -1; hls.levels.forEach((l, i) => { if (l.height && l.height <= capH) cap = i; });
            if (cap >= 0 && cap < hls.levels.length - 1) hls.autoLevelCapping = cap;
            if (hs.length > 1) { const b = $('[data-a=quality]', root); b.textContent = qLabel(); b.classList.remove('hide'); }
          });
          let retried = false;
          hls.on(Hls.Events.ERROR, (_, d) => {
            if (!d.fatal) return;
            if (d.type === Hls.ErrorTypes.NETWORK_ERROR && !retried) { retried = true; hls.startLoad(); return; }
            fail('Stream HLS gagal diputar (' + d.details + ')');
          });
        } else v.src = s.url;
      } else v.src = s.url;
    } catch (e) { fail(e.message); }
    const subs = (s.subs && s.subs.length ? s.subs : s.sub ? [{ url: s.sub, label: 'Subtitle', lang: 'id' }] : []);
    subs.forEach(x => { const t = document.createElement('track'); t.kind = 'subtitles'; t.label = x.label || x.lang || 'Subtitle'; t.srclang = x.lang || 'id'; t.src = x.url; v.appendChild(t); });
    if (subs.length) {
      $('[data-a=cc]', root).classList.remove('hide');
      ci = st.subLang === 'off' ? -1 : Math.max(0, subs.findIndex(x => x.lang === st.subLang));
      v.addEventListener('loadedmetadata', applyCc, { once: true }); applyCc();
    }
    o._subs = subs;
  }
  function applyCc() { [...v.textTracks].forEach((t, i) => { t.mode = i === ci ? 'showing' : 'disabled'; }); $('[data-a=cc]', root).classList.toggle('off', ci < 0); }

  v.addEventListener('loadedmetadata', () => {
    $('.dur', root).textContent = fmtTime(v.duration);
    v.playbackRate = SPEEDS[si]; $('[data-a=speed]', root).textContent = SPEEDS[si] + 'x';
    if (o.startAt && o.startAt > 5 && o.startAt < v.duration - 15) v.currentTime = o.startAt;
    if (st.autoplay) v.play().catch(() => {});
  });
  v.addEventListener('timeupdate', () => {
    const t = v.currentTime;
    if (!seeking && v.duration) seek.value = Math.round((t / v.duration) * 1000);
    $('.cur', root).textContent = fmtTime(t);
    if (o.onProgress && Date.now() - lastSave > 5000 && t > 3) { lastSave = Date.now(); o.onProgress(t, v.duration || 0); }
    let seg = null;
    if (skipCfg.op && t >= skipCfg.op[0] && t < skipCfg.op[1]) seg = { r: skipCfg.op, k: 'op', l: 'Lewati Opening' };
    else if (skipCfg.ed && t >= skipCfg.ed[0] && t < skipCfg.ed[1]) seg = { r: skipCfg.ed, k: 'ed', l: 'Lewati Ending' };
    skipBtn.classList.toggle('hide', !seg);
    if (seg) { skipBtn.innerHTML = `${icon('skip', 16)} ${seg.l}`; skipTo = seg.r[1]; if (st.autoSkip && !auto[seg.k]) { auto[seg.k] = 1; v.currentTime = skipTo; } }
  });
  v.addEventListener('waiting', () => $('.pl-spin', root).classList.remove('hide'));
  ['playing', 'canplay'].forEach(e => v.addEventListener(e, () => $('.pl-spin', root).classList.add('hide')));
  v.addEventListener('play', () => { playIcon(); show(); });
  v.addEventListener('pause', () => { playIcon(); root.classList.add('ui'); if (o.onProgress && v.currentTime > 3) o.onProgress(v.currentTime, v.duration || 0); });
  v.addEventListener('ended', () => { if (o.onProgress) o.onProgress(v.duration, v.duration); if (o.onEnded) o.onEnded(); });
  v.addEventListener('error', () => fail('Video tidak dapat diputar (format/URL tidak didukung)'));
  seek.addEventListener('input', () => { seeking = true; if (v.duration) v.currentTime = (seek.value / 1000) * v.duration; show(); });
  seek.addEventListener('change', () => { seeking = false; });

  async function setFull(on) {
    full = on; root.classList.toggle('full', on); document.body.classList.toggle('pl-full', on);
    $('[data-a=full]', root).innerHTML = icon(on ? 'shrink' : 'expand', 22);
    if (on) await lockLandscape(); else await unlock();
  }
  root.addEventListener('click', e => {
    const b = e.target.closest('button');
    if (b) {
      const a = b.dataset.a;
      if (a === 'toggle') { if (v.paused) v.play(); else v.pause(); }
      else if (a === 'rew') jump(-st.skip);
      else if (a === 'fwd') jump(st.skip);
      else if (a === 'speed') { si = (si + 1) % SPEEDS.length; v.playbackRate = SPEEDS[si]; b.textContent = SPEEDS[si] + 'x'; }
      else if (a === 'quality' && hls) { qi = (qi + 1) % qList.length; hls.currentLevel = qList[qi] === 'auto' ? -1 : hls.levels.findIndex(l => l.height === qList[qi]); b.textContent = qLabel(); }
      else if (a === 'full') setFull(!full);
      else if (a === 'exit') setFull(false);
      else if (a === 'next' && o.onNext) o.onNext();
      else if (a === 'skip') v.currentTime = skipTo;
      else if (a === 'cc') { const n = (o._subs || []).length; ci = ci + 1 >= n ? -1 : ci + 1; applyCc(); toast(ci < 0 ? 'Subtitle mati' : 'Subtitle: ' + o._subs[ci].label); }
      else if (a === 'pip') {
        if (document.pictureInPictureEnabled && v.requestPictureInPicture) { (document.pictureInPictureElement ? document.exitPictureInPicture() : v.requestPictureInPicture()).catch(() => toast('PiP tidak tersedia')); }
        else toast(st.pip ? 'Tekan tombol Home saat video diputar untuk PiP' : 'Aktifkan PiP di Setelan');
      }
      show(); return;
    }
    if (e.target.closest('input')) return;
    const now = Date.now(), r = root.getBoundingClientRect(), x = (e.clientX - r.left) / r.width;
    if (now - lastTap < 300 && (x < 0.33 || x > 0.66)) { jump(x < 0.33 ? -st.skip : st.skip); lastTap = 0; return; }
    lastTap = now;
    setTimeout(() => { if (lastTap === now) { if (root.classList.contains('ui') && !v.paused) root.classList.remove('ui'); else show(); } }, 300);
  });
  attach();
  return {
    time: () => v.currentTime || 0,
    destroy() {
      dead = true; clearTimeout(hideT); window.__nkPip = false;
      if (o.onProgress && v.currentTime > 3) o.onProgress(v.currentTime, v.duration || 0);
      if (hls) hls.destroy();
      v.pause(); v.removeAttribute('src'); v.load();
      if (full) setFull(false);
      document.body.classList.remove('pl-full');
      host.innerHTML = '';
    },
  };
}
