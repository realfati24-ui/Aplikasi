import { icon } from './core/icons.js';
import { t } from './core/i18n.js';
import { settings } from './core/settings.js';
import { start } from './core/router.js';
import { isPremium } from './cloud/profile.js';
import { initDeepLinks, enabled } from './cloud/client.js';
import { loadConfig } from './cloud/config.js';
import { syncBanner } from './cloud/ads.js';
import { refreshAll, initNotifTap } from './notify/local.js';
import './cloud/sync.js';
import './pages/home.js';
import './pages/list.js';
import './pages/search.js';
import './pages/genres.js';
import './pages/schedule.js';
import './pages/detail.js';
import './pages/watch.js';
import './pages/library.js';
import './pages/settings.js';
import './pages/auth.js';
import './pages/me.js';
import './pages/user.js';
import './pages/forum.js';
import './pages/notifications.js';
import './pages/ranking.js';
import './pages/downloads.js';
import './pages/premium.js';

// Tema Sakura hanya untuk Premium
const s = settings.get();
if (s.theme === 'sakura' && !isPremium()) settings.set({ theme: 'dark' });
settings.applyTheme();

const TABS = [['home', '#/', 'home', 'nav.home'], ['search', '#/search', 'search', 'nav.search'], ['schedule', '#/schedule', 'calendar', 'nav.schedule'], ['community', '#/forum', 'message', 'nav.community'], ['me', '#/me', 'user', 'nav.me']];
document.getElementById('nav').innerHTML = TABS.map(([k, h, i, l]) => `<a href="${h}" data-tab="${k}">${icon(i, 22)}<span>${t(l)}</span></a>`).join('');

initDeepLinks();
initNotifTap();
loadConfig().then(() => syncBanner(location.hash));
addEventListener('hashchange', () => syncBanner(location.hash));
refreshAll();
start();
