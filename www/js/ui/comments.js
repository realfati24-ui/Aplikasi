import { $, esc, on } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { ago } from '../core/format.js';
import { enabled, user } from '../cloud/client.js';
import { isStaff } from '../cloud/profile.js';
import { comments, report } from '../cloud/community.js';
import { avatar, premiumMark } from './avatar.js';
import { modal } from './modal.js';
import { toast } from '../core/toast.js';

export const loginHint = () => `<p class="note">${icon('info', 14)} <span><a class="lnk" href="#/login">Masuk</a> untuk menggunakan fitur ini.</span></p>`;

// Komentar per anime (ep=0) atau per episode (ep>0). Balasan dibuat dua tingkat.
export async function mountComments(el, { animeId, ep = 0 }) {
  if (!enabled()) { el.innerHTML = `<p class="note">${icon('info', 14)} Komentar aktif setelah server dikonfigurasi.</p>`; return; }
  const u = user();
  el.innerHTML = `${u ? `<div class="cm-new"><textarea id="cmt" maxlength="1000" placeholder="Tulis komentar..."></textarea><button class="btn sm" id="cms">${icon('send', 14)} Kirim</button></div>` : loginHint()}<div id="cml" class="cml"><div class="msg">Memuat...</div></div>`;
  const load = async () => {
    let rows;
    try { rows = await comments.list(animeId, ep); } catch (e) { $('#cml', el).innerHTML = `<p class="note warn">${esc(e.message)}</p>`; return; }
    const top = rows.filter(r => !r.parent_id), kids = {};
    rows.filter(r => r.parent_id).forEach(r => (kids[r.parent_id] = kids[r.parent_id] || []).push(r));
    const item = (r, sub) => {
      const v = r.comment_votes || [], up = v.filter(x => x.value === 1).length, dn = v.filter(x => x.value === -1).length;
      const mine = (v.find(x => u && x.user_id === u.id) || {}).value || 0;
      const own = u && r.user_id === u.id;
      return `<div class="cm ${sub ? 'sub' : ''}" data-id="${r.id}">${avatar(r.profiles, 32)}<div class="cm-b">
        <div class="cm-h"><a href="#/user/${r.user_id}"><b>${esc((r.profiles || {}).username || 'pengguna')}</b></a>${premiumMark(r.profiles)}<small>${ago(r.created_at)}</small></div>
        <p>${esc(r.body)}</p>
        <div class="cm-a"><button data-act="up" class="${mine === 1 ? 'on' : ''}" data-m="${mine}">${icon('thumbUp', 14)} ${up}</button><button data-act="dn" class="${mine === -1 ? 'on' : ''}" data-m="${mine}">${icon('thumbDown', 14)} ${dn}</button>
        ${u && !sub ? `<button data-act="re">${icon('reply', 14)} Balas</button>` : ''}${u && !own ? `<button data-act="rp">${icon('flag', 14)}</button>` : ''}${own || isStaff() ? `<button data-act="del">${icon('trash', 14)}</button>` : ''}</div>
        <div class="cm-re"></div></div></div>`;
    };
    $('#cml', el).innerHTML = top.length ? top.slice().reverse().map(r => item(r, false) + (kids[r.id] || []).map(k => item(k, true)).join('')).join('') : '<p class="note">Belum ada komentar. Jadilah yang pertama.</p>';
  };
  const send = async (body, parent) => {
    if (!body.trim()) return;
    try { await comments.add(animeId, ep, body.trim(), parent); await load(); } catch (e) { toast(e.message); }
  };
  if (u) $('#cms', el).onclick = async () => { const t = $('#cmt', el); await send(t.value, null); t.value = ''; };
  on(el, 'click', '[data-act]', async (e, b) => {
    const box = b.closest('.cm'), id = +box.dataset.id, act = b.dataset.act;
    try {
      if (act === 'up' || act === 'dn') { await comments.vote(id, act === 'up' ? 1 : -1, +b.dataset.m); await load(); }
      else if (act === 'del') { await comments.del(id); await load(); }
      else if (act === 're') {
        const slot = $('.cm-re', box);
        if (slot.innerHTML) { slot.innerHTML = ''; return; }
        const parent = box.classList.contains('sub') ? null : id;
        slot.innerHTML = `<div class="cm-new"><textarea maxlength="1000" placeholder="Balas..."></textarea><button class="btn sm">${icon('send', 14)}</button></div>`;
        $('button', slot).onclick = () => send($('textarea', slot).value, parent || id);
      } else if (act === 'rp') {
        const m = modal(`<h2>Laporkan komentar</h2><select id="rr"><option>Spam</option><option>Spoiler tanpa peringatan</option><option>Kasar atau pelecehan</option><option>Lainnya</option></select><button class="btn big" id="rs" style="margin-top:12px">Kirim laporan</button>`);
        $('#rs', m.el).onclick = async () => { try { await report('comment', id, $('#rr', m.el).value); toast('Laporan terkirim'); } catch (x) { toast(x.message); } m.close(); };
      }
    } catch (x) { toast(x.message); }
  });
  load();
}
