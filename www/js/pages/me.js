import { route, go } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { t } from '../core/i18n.js';
import { CONFIG } from '../config.js';
import { enabled, user, signOut, upload } from '../cloud/client.js';
import { profile, loadProfile, saveProfile, isPremium, isStaff, calcLevel, BADGES } from '../cloud/profile.js';
import { notif } from '../cloud/community.js';
import { wp } from '../core/progress.js';
import { library } from '../core/library.js';
import { avatar } from '../ui/avatar.js';
import { modal } from '../ui/modal.js';
import { toast } from '../core/toast.js';

async function me({ alive }) {
  const u = user(), st = wp.stats(), lib = library.list().length;
  if (u && !profile()) await loadProfile().catch(() => {});
  if (!alive()) return;
  const p = profile(), prem = isPremium(), L = calcLevel(st.eps, st.min);
  const unread = u && enabled() ? await notif.unread().catch(() => 0) : 0;
  const bp = { eps: st.eps, min: st.min, lib, lv: L.lv, premium: prem };
  const link = (h, i, l, extra = '') => `<a class="mi" href="${h}">${icon(i, 20)}<span>${l}</span>${extra}${icon('chevR', 16)}</a>`;
  mount(`<div class="w"><h1 class="pg-t">${icon('user', 22)} ${t('nav.me')}</h1>
  ${u && p ? `<div class="pf">${avatar(p, 64)}<div><b>${esc(p.username)}${prem ? ` <span class="pm">${icon('crown', 13)} Premium</span>` : ''}</b><small>${esc(p.bio || u.email || '')}</small></div><button class="ib" id="ed" aria-label="${t('edit')}">${icon('edit', 18)}</button></div>`
    : `<div class="pf"><span class="av" style="width:64px;height:64px">${icon('user', 28)}</span><div><b>Tamu</b><small>Masuk untuk sinkronisasi dan komunitas</small></div><a class="btn sm" href="#/login">${t('login')}</a></div>`}
  <div class="stt"><div><b>${st.eps}</b><small>${t('episodes')}</small></div><div><b>${(st.min / 60).toFixed(1)}</b><small>${t('hours')}</small></div><div><b>${L.lv}</b><small>${t('level')}</small></div><div><b>${lib}</b><small>${t('library')}</small></div></div>
  <div class="xp"><div class="bar"><b style="width:${L.pct}%"></b></div><small>${L.xp} XP | level berikutnya ${L.nxt} XP</small></div>
  <h2 class="sub">${icon('award', 16)} ${t('badges')}</h2><div class="bdg">${BADGES.map(([k, n, i, f]) => `<div class="${f(bp) ? 'on' : ''}">${icon(i, 22)}<small>${n}</small></div>`).join('')}</div>
  <div class="menu">${link('#/library', 'heart', t('library'))}${link('#/downloads', 'download', t('downloads'))}${link('#/notifications', 'bell', t('notifications'), unread ? `<i class="dot">${unread}</i>` : '')}${link('#/premium', 'crown', t('premium'))}${link('#/ranking', 'trophy', t('ranking'))}${link('#/settings', 'settings', t('settings'))}
  ${isStaff() && CONFIG.ADMIN_URL ? `<a class="mi" target="_blank" href="${esc(CONFIG.ADMIN_URL)}">${icon('shield', 20)}<span>Admin Dashboard</span>${icon('external', 16)}</a>` : ''}</div>
  ${u ? `<button class="btn s big" id="lo" style="margin-top:14px">${icon('logout', 18)} ${t('logout')}</button>` : ''}</div>`);
  const lo = $('#lo'); if (lo) lo.onclick = async () => { await signOut(); me({ alive }); };
  const ed = $('#ed');
  if (ed) ed.onclick = () => {
    const m = modal(`<h2>${t('edit')} ${t('profile')}</h2><div class="form"><input id="pu" value="${esc(p.username)}" maxlength="24" placeholder="${t('username')}"><textarea id="pb" maxlength="160" placeholder="${t('bio')}">${esc(p.bio || '')}</textarea>
      <label class="btn s">${icon('camera', 16)} Foto profil<input type="file" id="pa" accept="image/*" hidden></label>
      <label class="set-r"><span>${t('hide.stats')}</span><span class="sw"><input type="checkbox" id="ph" ${p.hide_stats ? 'checked' : ''}><i></i></span></label>
      <button class="btn big" id="psv">${t('save')}</button></div>`);
    let file = null;
    $('#pa', m.el).onchange = e => { file = e.target.files[0]; if (file && file.size > 2e6) { toast('Maksimal 2 MB'); file = null; } else if (file) toast('Foto dipilih'); };
    $('#psv', m.el).onclick = async () => {
      try {
        const patch = { username: $('#pu', m.el).value.trim(), bio: $('#pb', m.el).value.trim(), hide_stats: $('#ph', m.el).checked };
        if (file) patch.avatar_url = await upload('avatars', `${u.id}/avatar`, file);
        await saveProfile(patch); toast('Profil disimpan'); m.close(); me({ alive });
      } catch (e) { toast(/duplicate|unique/i.test(e.message) ? 'Nama pengguna sudah dipakai' : e.message); }
    };
  };
}
route('/me', me, { tab: 'me' });
