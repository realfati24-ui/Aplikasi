import { icon } from './core/icons.js';
import { settings } from './core/settings.js';
import { start } from './core/router.js';
import './pages/home.js';
import './pages/list.js';
import './pages/search.js';
import './pages/genres.js';
import './pages/schedule.js';
import './pages/detail.js';
import './pages/watch.js';
import './pages/library.js';
import './pages/settings.js';

settings.applyTheme();
const TABS = [['home', '#/', 'home', 'Beranda'], ['search', '#/search', 'search', 'Cari'], ['schedule', '#/schedule', 'calendar', 'Jadwal'], ['library', '#/library', 'heart', 'Koleksi'], ['settings', '#/settings', 'settings', 'Setelan']];
document.getElementById('nav').innerHTML = TABS.map(([k, h, i, l]) => `<a href="${h}" data-tab="${k}">${icon(i, 22)}<span>${l}</span></a>`).join('');
start();
