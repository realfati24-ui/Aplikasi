import { route, go } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { icon } from '../core/icons.js';
import { t } from '../core/i18n.js';
import { enabled, signIn, signUp, startGoogle, resetPassword } from '../cloud/client.js';
import { topbar, bindBack } from '../ui/topbar.js';
import { toast } from '../core/toast.js';

let mode = 'login';
function view() {
  const reg = mode === 'register';
  mount(`<div class="w">${topbar({ title: t(mode), back: true })}
  ${enabled() ? '' : `<p class="note warn">${icon('alert', 14)} ${t('cloud.off')}</p>`}
  <div class="chips"><button class="chip ${reg ? '' : 'on'}" data-m="login">${t('login')}</button><button class="chip ${reg ? 'on' : ''}" data-m="register">${t('register')}</button></div>
  <div class="form">${reg ? `<input id="un" placeholder="${t('username')}" autocomplete="username" maxlength="24">` : ''}
  <input id="em" type="email" placeholder="${t('email')}" autocomplete="email"><input id="pw" type="password" placeholder="${t('password')}" autocomplete="${reg ? 'new-password' : 'current-password'}">
  <button class="btn big" id="go">${icon('login', 18)} ${t(mode)}</button>
  <button class="btn s big" id="gg">${icon('globe', 18)} ${t('google')}</button>
  ${reg ? '' : `<button class="more" id="fg">Lupa kata sandi?</button>`}</div></div>`);
  bindBack(document);
  document.querySelectorAll('[data-m]').forEach(b => { b.onclick = () => { mode = b.dataset.m; view(); }; });
  $('#go').onclick = async () => {
    const em = $('#em').value.trim(), pw = $('#pw').value;
    if (!em || pw.length < 6) return toast('Email dan kata sandi (min. 6 karakter) wajib diisi');
    const b = $('#go'); b.disabled = true;
    try {
      if (reg) { const r = await signUp(em, pw, $('#un').value.trim()); if (r.confirm) { toast('Cek email Anda untuk konfirmasi, lalu masuk'); mode = 'login'; view(); return; } }
      else await signIn(em, pw);
      go('/me');
    } catch (e) { toast(e.message); b.disabled = false; }
  };
  $('#gg').onclick = () => { if (!enabled()) return toast(t('cloud.off')); startGoogle(); };
  const fg = $('#fg');
  if (fg) fg.onclick = async () => { const em = $('#em').value.trim(); if (!em) return toast('Isi email dulu'); try { await resetPassword(em); toast('Tautan reset dikirim ke email'); } catch (e) { toast(e.message); } };
}
route('/login', view, { tab: 'me' });
