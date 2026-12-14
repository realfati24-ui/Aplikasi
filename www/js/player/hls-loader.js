let p;
const load = src => new Promise((res, rej) => { const s = document.createElement('script'); s.src = src; s.onload = () => res(window.Hls); s.onerror = () => rej(Error('hls.js gagal dimuat')); document.head.appendChild(s); });
// Coba salinan lokal (vendor/hls.min.js, bekerja offline) lalu CDN.
export function loadHls() {
  if (window.Hls) return Promise.resolve(window.Hls);
  return p || (p = load('vendor/hls.min.js').catch(() => load('https://cdn.jsdelivr.net/npm/hls.js@1.5.17/dist/hls.min.js')).catch(e => { p = null; throw e; }));
}
