import { api, enabled } from './client.js';
import { store } from '../core/store.js';
const DEF = { ads_enabled: false, admob_banner: 'ca-app-pub-3940256099942544/6300978111', admob_testing: true, free_download_limit: 3, premium_download_limit: 30, premium_url: '', announcement: '' };
let cfg = { ...DEF, ...store.get('appcfg', {}) };
export const appConfig = () => cfg;
export async function loadConfig() {
  if (!enabled()) return cfg;
  try {
    const rows = await api('app_config?select=key,value');
    const o = {}; rows.forEach(r => { o[r.key] = r.value; });
    cfg = { ...DEF, ...o }; store.set('appcfg', o);
  } catch { /* pakai cache */ }
  return cfg;
}
