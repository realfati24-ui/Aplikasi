import { $, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { ago } from '../core/format.js';
import { enabled, user } from '../cloud/client.js';
import { reviews } from '../cloud/community.js';
import { avatar } from './avatar.js';
import { loginHint } from './comments.js';
import { toast } from '../core/toast.js';

export async function mountReviews(el, { animeId }) {
  if (!enabled()) { el.innerHTML = `<p class="note">${icon('info', 14)} Review aktif setelah server dikonfigurasi.</p>`; return; }
  const u = user();
  const load = async () => {
    let rows = []; try { rows = await reviews.list(animeId); } catch (e) { el.innerHTML = `<p class="note warn">${esc(e.message)}</p>`; return; }
    const avg = rows.length ? (rows.reduce((a, r) => a + r.rating, 0) / rows.length).toFixed(1) : '-';
    const mine = u && rows.find(r => r.user_id === u.id);
    el.innerHTML = `<div class="rv-sum">${icon('star', 20)} <b>${avg}</b><small>/10 dari ${rows.length} review pengguna</small></div>
      ${u ? `<div class="rv-form"><div class="chips">${Array.from({ length: 10 }, (_, i) => `<button class="chip ${mine && mine.rating === i + 1 ? 'on' : ''}" data-r="${i + 1}">${i + 1}</button>`).join('')}</div>
      <textarea id="rvt" maxlength="2000" placeholder="Tulis review (opsional, hindari spoiler)">${mine ? esc(mine.body || '') : ''}</textarea><button class="btn sm" id="rvs">${icon('send', 14)} ${mine ? 'Perbarui' : 'Kirim'} review</button></div>` : loginHint()}
      ${rows.map(r => `<div class="cm">${avatar(r.profiles, 32)}<div class="cm-b"><div class="cm-h"><a href="#/user/${r.user_id}"><b>${esc((r.profiles || {}).username || 'pengguna')}</b></a><span class="rt">${icon('star', 12)} ${r.rating}</span><small>${ago(r.updated_at)}</small></div>${r.body ? `<p>${esc(r.body)}</p>` : ''}</div></div>`).join('')}`;
    let rating = mine ? mine.rating : 0;
    el.querySelectorAll('[data-r]').forEach(b => { b.onclick = () => { rating = +b.dataset.r; el.querySelectorAll('[data-r]').forEach(x => x.classList.toggle('on', x === b)); }; });
    const s = $('#rvs', el);
    if (s) s.onclick = async () => { if (!rating) return toast('Pilih nilai 1-10'); try { await reviews.save(animeId, rating, $('#rvt', el).value.trim()); toast('Review disimpan'); load(); } catch (e) { toast(e.message); } };
  };
  load();
}
