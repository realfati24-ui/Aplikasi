import { store } from '../core/store.js';
import { templateProvider } from './template.js';
import { manifestProvider } from './manifest.js';
export const userSources = () => store.get('sources', []);
export const saveSources = l => store.set('sources', l);
export const providers = () => userSources().filter(s => s.enabled !== false).map(s => (s.kind === 'manifest' ? manifestProvider(s) : templateProvider(s)));
export const resolveAll = (a, ep) => Promise.all(providers().map(p =>
  p.resolve(a, ep).then(streams => ({ name: p.name, streams })).catch(e => ({ name: p.name, streams: [], error: e.message }))));
