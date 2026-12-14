import { api, enabled } from '../cloud/client.js';
import { toStream } from './base.js';
// Server streaming yang dikelola admin lewat dashboard (tabel "streams").
export const cloudProvider = {
  id: 'cloud', name: 'Server',
  async resolve(a, ep) {
    if (!enabled()) return [];
    const rows = await api(`streams?anime_id=eq.${a.id}&ep=eq.${ep}&order=server.asc,quality.desc`);
    return rows.map(r => {
      const s = toStream(r.url, r.quality || 'Auto');
      if (!s) return null;
      if (r.type && r.type !== 'auto') s.type = r.type;
      return { ...s, server: r.server || 'Server 1', lang: r.lang || 'sub-id', q: parseInt(r.quality, 10) || 0, label: r.quality || 'Auto', subs: r.subs || [], skip: r.skip || {}, premium: !!r.premium_only };
    }).filter(Boolean);
  },
};
