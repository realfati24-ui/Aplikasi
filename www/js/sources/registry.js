import { store } from '../core/store.js';
import { templateProvider } from './template.js';
import { manifestProvider } from './manifest.js';
import { cloudProvider } from './cloud.js';
export const userSources = () => store.get('sources', []);
export const saveSources = l => store.set('sources', l);
export const providers = () => [cloudProvider, ...userSources().filter(s => s.enabled !== false).map(s => (s.kind === 'manifest' ? manifestProvider(s) : templateProvider(s)))];
// Hasil: daftar stream datar; setiap stream punya server, lang, q (tinggi video), subs, skip.
export async function resolveAll(a, ep) {
  const out = [], errors = [];
  await Promise.all(providers().map(p => p.resolve(a, ep).then(list => list.forEach(s => out.push({ server: p.name, lang: '', q: 0, subs: [], skip: {}, ...s, server: s.server || p.name }))).catch(e => { if (p.id !== 'cloud') errors.push({ name: p.name, error: e.message }); })));
  return { streams: out, errors };
}
