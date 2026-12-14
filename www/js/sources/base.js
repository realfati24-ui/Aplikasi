import { slug, pad } from '../core/format.js';
export const guessType = u => (/\.m3u8(\?|#|$)/i.test(u) ? 'hls' : /(youtube\.com|youtu\.be)\//i.test(u) ? 'youtube' : 'video');
export const ytId = u => { const m = String(u).match(/(?:v=|youtu\.be\/|embed\/)([\w-]{11})/); return m ? m[1] : u; };
export function toStream(x, label) {
  if (typeof x === 'string') x = { url: x };
  if (!x || !x.url) return null;
  return { url: x.url, type: x.type || guessType(x.url), sub: x.sub || '', label: x.label || label || 'Auto' };
}
export const fill = (tpl, a, ep) => tpl
  .replace(/\{id\}/g, a.id).replace(/\{ep\}/g, ep).replace(/\{ep2\}/g, pad(ep, 2)).replace(/\{ep3\}/g, pad(ep, 3))
  .replace(/\{slug\}/g, slug(a.title)).replace(/\{title\}/g, encodeURIComponent(a.title));
