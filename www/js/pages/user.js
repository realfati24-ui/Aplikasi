import { route } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { t } from '../core/i18n.js';
import { enabled, user } from '../cloud/client.js';
import { social } from '../cloud/community.js';
import { calcLevel } from '../cloud/profile.js';
import { avatar } from '../ui/avatar.js';
import { topbar, bindBack } from '../ui/topbar.js';
import { errorView } from '../ui/empty.js';
import { toast } from '../core/toast.js';

async function view({ params, alive }) {
  mount(`<div class="w">${topbar({ title: t('profile'), back: true })}<div id="bd"><div class="msg">Memuat...</div></div></div>`);
  bindBack(document);
  if (!enabled()) { $('#bd').innerHTML = `<p class="note">${t('cloud.off')}</p>`; return; }
  try {
    const id = params.id, [p, c] = await Promise.all([social.profile(id), social.counts(id)]);
    if (!alive()) return;
    if (!p) { $('#bd').innerHTML = '<div class="msg">Pengguna tidak ditemukan.</div>'; return; }
    const u = user(), mine = u && u.id === id, fol = u && !mine ? await social.isFollowing(id) : false, L = calcLevel(p.eps_watched, p.minutes_watched);
    $('#bd').innerHTML = `<div class="pf">${avatar(p, 64)}<div><b>${esc(p.username)}</b><small>${esc(p.bio || '')}</small></div></div>
      <div class="stt"><div><b>${c.followers}</b><small>Pengikut</small></div><div><b>${c.following}</b><small>Mengikuti</small></div>${p.hide_stats ? '' : `<div><b>${p.eps_watched}</b><small>${t('episodes')}</small></div><div><b>${L.lv}</b><small>${t('level')}</small></div>`}</div>
      ${u && !mine ? `<button class="btn ${fol ? 's' : ''} big" id="fo">${fol ? t('unfollow') : t('follow')}</button>` : (!u ? `<a class="btn big" href="#/login">${t('login')}</a>` : '')}`;
    const fo = $('#fo');
    if (fo) fo.onclick = async () => { try { fol ? await social.unfollow(id) : await social.follow(id); view({ params, alive }); } catch (e) { toast(e.message); } };
  } catch (e) { if (alive()) errorView($('#bd'), e, () => view({ params, alive })); }
}
route('/user/:id', view, { tab: 'me' });
