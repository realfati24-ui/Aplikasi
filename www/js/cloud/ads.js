import { plugin } from '../core/native.js';
import { appConfig } from './config.js';
import { isPremium } from './profile.js';
let shown = false, inited = false;
// Banner AdMob (hanya di aplikasi Android, hanya bila diaktifkan admin dan pengguna bukan Premium)
export async function syncBanner(route) {
  const p = plugin('AdMob'), c = appConfig();
  if (!p) return;
  const want = c.ads_enabled && !isPremium() && !String(route || '').startsWith('#/watch');
  try {
    if (!want) { if (shown) { await p.removeBanner(); shown = false; } return; }
    if (!inited) { await p.initialize(); inited = true; }
    if (!shown) { await p.showBanner({ adId: c.admob_banner, adSize: 'ADAPTIVE_BANNER', position: 'BOTTOM_CENTER', margin: 62, isTesting: c.admob_testing !== false }); shown = true; }
  } catch (e) { console.warn('iklan:', e.message || e); }
}
