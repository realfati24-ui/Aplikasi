import { route } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { ago } from '../core/format.js';
import { enabled, user } from '../cloud/client.js';
import { notif } from '../cloud/community.js';
import { settings } from '../core/settings.js';
import { topbar, bindBack } from '../ui/topbar.js';
import { empty } from '../ui/empty.js';

route('/notifications', async ({ alive }) => {
  mount(`<div class="w">${topbar({ title: 'Notifikasi', back: true })}<div id="ls"><div class="msg">Memuat...</div></div></div>`);
  bindBack(document);
  if (!enabled()) { $('#ls').innerHTML = empty('bell', 'Pusat notifikasi aktif setelah server dikonfigurasi.<br>Pengingat jadwal anime tetap berjalan lokal.'); return; }
  try {
    const [an, nt] = await Promise.all([notif.announcements(), user() ? notif.list() : []]);
    if (!alive()) return;
    const soc = settings.get().notifSocial;
    const all = [...an.map(a => ({ ...a, kind: 'announce' })), ...nt.filter(n => soc || !['reply', 'like'].includes(n.type)).map(n => ({ ...n, kind: n.type }))].sort((a, b) => new Date(b.created_at) - new Date(a.created_at));
    const ic = { announce: 'info', reply: 'reply', like: 'thumbUp', follow: 'users', post: 'message' };
    $('#ls').innerHTML = all.length ? all.map(n => `<a class="nt ${n.read === false ? 'unread' : ''}" href="${esc(n.link || '#/notifications')}">${icon(ic[n.kind] || 'bell', 20)}<div><b>${esc(n.title)}</b>${n.body ? `<small>${esc(n.body)}</small>` : ''}<small>${ago(n.created_at)}</small></div></a>`).join('') : empty('bell', 'Belum ada notifikasi.');
    if (user()) notif.markRead().catch(() => {});
  } catch (e) { if (alive()) $('#ls').innerHTML = empty('alert', esc(e.message)); }
}, { tab: 'me' });
