import { route, go } from '../core/router.js';
import { $, mount, esc, debounce } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { ago } from '../core/format.js';
import { enabled, user } from '../cloud/client.js';
import { isStaff } from '../cloud/profile.js';
import { forum, report } from '../cloud/community.js';
import { avatar } from '../ui/avatar.js';
import { loginHint } from '../ui/comments.js';
import { topbar, bindBack } from '../ui/topbar.js';
import { modal } from '../ui/modal.js';
import { errorView, empty } from '../ui/empty.js';
import { toast } from '../core/toast.js';

let q = '', cat = '';
const query = () => new URLSearchParams(location.hash.split('?')[1] || '');
const CATS = { diskusi: 'Diskusi', rekomendasi: 'Rekomendasi' };

async function list({ alive }) {
  mount(`<div class="w"><h1 class="pg-t">${icon('message', 22)} Komunitas</h1>
  <div class="sbox">${icon('search', 18)}<input id="q" placeholder="Cari diskusi..." value="${esc(q)}"></div>
  <div class="chips"><button class="chip ${cat ? '' : 'on'}" data-c="">Semua</button>${Object.entries(CATS).map(([k, v]) => `<button class="chip ${cat === k ? 'on' : ''}" data-c="${k}">${v}</button>`).join('')}</div>
  <div id="ls"><div class="msg">Memuat...</div></div><a class="fab" href="#/forum/new" aria-label="Buat postingan">${icon('plus', 24)}</a></div>`);
  const run = async () => {
    if (!enabled()) { $('#ls').innerHTML = `<p class="note">${icon('info', 14)} Forum aktif setelah server dikonfigurasi.</p>`; return; }
    try {
      const r = await forum.threads(q.trim(), cat);
      if (!alive()) return;
      $('#ls').innerHTML = r.length ? r.map(x => `<a class="th" href="#/forum/${x.id}">${avatar(x.profiles, 38)}<div><b>${esc(x.title)}</b><small>${esc((x.profiles || {}).username || '')} | ${ago(x.created_at)} | ${CATS[x.category] || x.category}</small></div><span class="cnt">${icon('message', 13)} ${(x.posts && x.posts[0] && x.posts[0].count) || 0}</span></a>`).join('') : empty('message', 'Belum ada postingan.');
    } catch (e) { if (alive()) errorView($('#ls'), e, run); }
  };
  const d = debounce(run, 400);
  $('#q').oninput = e => { q = e.target.value; d(); };
  document.querySelector('.chips').onclick = e => { const b = e.target.closest('.chip'); if (!b) return; cat = b.dataset.c; document.querySelectorAll('.chip').forEach(c => c.classList.toggle('on', c === b)); run(); };
  run();
}
function create() {
  const pre = query();
  mount(`<div class="w">${topbar({ title: 'Buat Postingan', back: true })}${user() ? `<div class="form"><select id="ct"><option value="diskusi">Diskusi</option><option value="rekomendasi" ${pre.get('anime') ? 'selected' : ''}>Rekomendasi anime</option></select>
  <input id="ti" maxlength="120" placeholder="Judul" value="${esc(pre.get('title') || '')}"><input id="an" inputmode="numeric" placeholder="ID anime AniList (opsional)" value="${esc(pre.get('anime') || '')}">
  <textarea id="bd" maxlength="4000" placeholder="Isi postingan"></textarea><button class="btn big" id="ok">${icon('send', 18)} Kirim</button></div>` : loginHint()}</div>`);
  bindBack(document);
  const ok = $('#ok');
  if (ok) ok.onclick = async () => {
    const title = $('#ti').value.trim(), body = $('#bd').value.trim();
    if (title.length < 3 || !body) return toast('Judul dan isi wajib diisi');
    try { const r = await forum.create({ title, body, category: $('#ct').value, anime_id: +$('#an').value || null }); go('/forum/' + r.id); } catch (e) { toast(e.message); }
  };
}
async function thread({ params, alive }) {
  mount(`<div class="w">${topbar({ title: 'Diskusi', back: true })}<div id="bd"><div class="msg">Memuat...</div></div></div>`);
  bindBack(document);
  const id = +params.id, u = user();
  const load = async () => {
    try {
      const [t, ps] = await Promise.all([forum.thread(id), forum.posts(id)]);
      if (!alive()) return;
      if (!t) { $('#bd').innerHTML = empty('message', 'Postingan tidak ditemukan.'); return; }
      const acts = (kind, x) => `${u && u.id !== x.user_id ? `<button data-rp="${kind}:${x.id}" aria-label="Laporkan">${icon('flag', 14)}</button>` : ''}${(u && u.id === x.user_id) || isStaff() ? `<button data-del="${kind}:${x.id}" aria-label="Hapus">${icon('trash', 14)}</button>` : ''}`;
      $('#bd').innerHTML = `<h1>${esc(t.title)}</h1><div class="cm">${avatar(t.profiles, 34)}<div class="cm-b"><div class="cm-h"><a href="#/user/${t.user_id}"><b>${esc((t.profiles || {}).username || '')}</b></a><small>${ago(t.created_at)}</small></div><p>${esc(t.body)}</p>${t.anime_id ? `<a class="btn sm s" href="#/anime/${t.anime_id}">${icon('film', 14)} Lihat anime</a>` : ''}<div class="cm-a">${acts('threads', t)}</div></div></div>
      <h2 class="sub">${icon('message', 16)} ${ps.length} balasan</h2>${ps.map(p => `<div class="cm">${avatar(p.profiles, 30)}<div class="cm-b"><div class="cm-h"><a href="#/user/${p.user_id}"><b>${esc((p.profiles || {}).username || '')}</b></a><small>${ago(p.created_at)}</small></div><p>${esc(p.body)}</p><div class="cm-a">${acts('posts', p)}</div></div></div>`).join('')}
      ${u ? `<div class="cm-new"><textarea id="rb" maxlength="2000" placeholder="Tulis balasan..."></textarea><button class="btn sm" id="rs">${icon('send', 14)}</button></div>` : loginHint()}`;
      const rs = $('#rs');
      if (rs) rs.onclick = async () => { const b = $('#rb').value.trim(); if (!b) return; try { await forum.reply(id, b); load(); } catch (e) { toast(e.message); } };
      document.querySelectorAll('[data-del]').forEach(b => { b.onclick = async () => { const [k, i] = b.dataset.del.split(':'); try { await forum.del(k, +i); if (k === 'threads') go('/forum'); else load(); } catch (e) { toast(e.message); } }; });
      document.querySelectorAll('[data-rp]').forEach(b => { b.onclick = () => { const [k, i] = b.dataset.rp.split(':'); const m = modal(`<h2>Laporkan</h2><select id="rr"><option>Spam</option><option>Spoiler tanpa peringatan</option><option>Kasar atau pelecehan</option><option>Lainnya</option></select><button class="btn big" id="rg" style="margin-top:12px">Kirim laporan</button>`); $('#rg', m.el).onclick = async () => { try { await report(k === 'threads' ? 'thread' : 'post', +i, $('#rr', m.el).value); toast('Laporan terkirim'); } catch (e) { toast(e.message); } m.close(); }; }; });
    } catch (e) { if (alive()) errorView($('#bd'), e, load); }
  };
  load();
}
route('/forum', list, { tab: 'community' });
route('/forum/new', create, { tab: 'community' });
route('/forum/:id', thread, { tab: 'community' });
