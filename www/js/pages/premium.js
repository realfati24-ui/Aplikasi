import { route } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { user, enabled } from '../cloud/client.js';
import { profile, isPremium, redeem, loadProfile } from '../cloud/profile.js';
import { appConfig } from '../cloud/config.js';
import { topbar, bindBack } from '../ui/topbar.js';
import { toast } from '../core/toast.js';

const PERKS = [['shield', 'Tanpa iklan'], ['download', 'Batas unduhan lebih banyak'], ['film', 'Kualitas 1080p atau lebih (jika sumber mendukung)'], ['sparkles', 'Tema eksklusif'], ['crown', 'Lencana Premium'], ['cloud', 'Sinkronisasi lintas perangkat'], ['users', 'Dukungan prioritas']];
async function view({ alive }) {
  if (user() && !profile()) await loadProfile().catch(() => {});
  if (!alive()) return;
  const p = profile(), on = isPremium(), c = appConfig();
  mount(`<div class="w">${topbar({ title: 'Premium', back: true })}
  <div class="prem ${on ? 'on' : ''}">${icon('crown', 34)}<b>${on ? 'Premium aktif' : 'Tingkatkan ke Premium'}</b><small>${on ? 'Berlaku sampai ' + new Date(p.premium_until).toLocaleDateString('id-ID') : 'Dukung NimeKu dan buka semua fitur'}</small></div>
  <div class="menu">${PERKS.map(([i, t]) => `<div class="mi">${icon(i, 20)}<span>${t}</span></div>`).join('')}</div>
  ${!enabled() ? `<p class="note warn">${icon('alert', 14)} Server belum dikonfigurasi.</p>` : !user() ? `<a class="btn big" href="#/login">Masuk untuk memakai kode</a>` : `<h2 class="sub">${icon('award', 16)} Punya kode Premium?</h2><div class="form"><input id="cd" placeholder="Masukkan kode" autocapitalize="characters"><button class="btn big" id="rd">Tukar kode</button></div>`}
  ${c.premium_url ? `<a class="btn s big" style="margin-top:10px" target="_blank" rel="noopener" href="${esc(c.premium_url)}">${icon('external', 18)} Beli kode Premium</a>` : ''}</div>`);
  bindBack(document);
  const rd = $('#rd');
  if (rd) rd.onclick = async () => { try { await redeem($('#cd').value); toast('Premium aktif'); view({ alive }); } catch (e) { toast(e.message); } };
}
route('/premium', view, { tab: 'me' });
