import { ready, me, login, logout, api, rpc, upload, anilistTitles } from './api.js';
const $ = (s, r = document) => r.querySelector(s);
const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const toast = m => { const t = $('#toast'); t.textContent = m; t.classList.add('on'); setTimeout(() => t.classList.remove('on'), 2400); };
const run = f => async (...a) => { try { await f(...a); } catch (e) { toast(e.message); } };
let role = '', tab = 'dash';
const TABS = [['dash', 'Dashboard'], ['catalog', 'Katalog'], ['streams', 'Episode dan Server'], ['users', 'Pengguna'], ['mod', 'Moderasi'], ['ann', 'Pengumuman'], ['money', 'Iklan dan Premium']];

function loginView() {
  $('#root').innerHTML = `<div class="login"><h2>NimeKu <b style="color:#ff6a3d">Admin</b></h2><div class="card">${ready() ? '' : '<p class="bad">Isi admin/config.js dengan URL dan anon key Supabase.</p>'}<input id="e" type="email" placeholder="Email"><input id="p" type="password" placeholder="Kata sandi"><button class="btn" id="g">Masuk</button></div></div>`;
  $('#g').onclick = run(async () => { await login($('#e').value.trim(), $('#p').value); await boot(); });
}
async function boot() {
  if (!ready() || !me()) return loginView();
  const p = (await api(`profiles?id=eq.${me().id}&select=role`))[0];
  role = p ? p.role : '';
  if (!['admin', 'moderator'].includes(role)) { logout(); toast('Akun ini bukan admin/moderator'); return loginView(); }
  shell();
}
function shell() {
  const tabs = TABS.filter(([k]) => role === 'admin' || k === 'mod');
  if (!tabs.find(([k]) => k === tab)) tab = tabs[0][0];
  $('#root').innerHTML = `<div class="shell"><nav><h1>Nime<b>Ku</b> Admin</h1>${tabs.map(([k, l]) => `<button data-t="${k}" class="${k === tab ? 'on' : ''}">${l}</button>`).join('')}<button id="lo" style="margin-top:auto">Keluar (${role})</button></nav><main id="m"></main></div>`;
  document.querySelectorAll('[data-t]').forEach(b => { b.onclick = () => { tab = b.dataset.t; shell(); }; });
  $('#lo').onclick = () => { logout(); loginView(); };
  ({ dash, catalog, streams, users, mod, ann, money })[tab]().catch(e => { $('#m').innerHTML = `<p class="bad">${esc(e.message)}</p>`; });
}

async function dash() {
  const s = await rpc('admin_stats');
  const items = [['users', 'Pengguna'], ['premium', 'Premium aktif'], ['banned', 'Diblokir'], ['views_today', 'Tontonan 24 jam'], ['views_7d', 'Tontonan 7 hari'], ['views_total', 'Total tontonan'], ['comments', 'Komentar'], ['threads', 'Postingan forum'], ['reviews', 'Review'], ['open_reports', 'Laporan terbuka'], ['streams', 'Link streaming']];
  $('#m').innerHTML = `<h2>Dashboard</h2><div class="grid">${items.map(([k, l]) => `<div class="stat"><b>${s[k]}</b><small>${l}</small></div>`).join('')}</div>`;
}

async function catalog() {
  const rows = await api('catalog?order=sort.asc,created_at.desc&limit=200');
  const t = await anilistTitles(rows.map(r => r.anime_id));
  $('#m').innerHTML = `<h2>Katalog</h2><p class="mu">Katalog dasar berasal dari AniList. Di sini Anda mengatur anime yang tampil sebagai Pilihan Editor atau disembunyikan dari beranda.</p>
  <div class="card"><div class="row"><div><label>ID AniList</label><input id="id" type="number" placeholder="mis. 16498"></div><div><label>Catatan</label><input id="nt"></div><button class="btn sm" id="ad">Tambah</button></div></div>
  <div class="card"><table><tr><th>ID</th><th>Judul</th><th>Pilihan editor</th><th>Sembunyikan</th><th>Urutan</th><th></th></tr>${rows.map(r => `<tr data-id="${r.anime_id}"><td>${r.anime_id}</td><td>${esc(t[r.anime_id] || '-')}<br><small>${esc(r.note || '')}</small></td><td><input type="checkbox" data-f="editor_pick" ${r.editor_pick ? 'checked' : ''}></td><td><input type="checkbox" data-f="hidden" ${r.hidden ? 'checked' : ''}></td><td><input type="number" data-f="sort" value="${r.sort}" style="width:70px"></td><td><button class="btn d" data-del>Hapus</button></td></tr>`).join('')}</table></div>`;
  $('#ad').onclick = run(async () => { const id = +$('#id').value; if (!id) return toast('Isi ID'); await api('catalog?on_conflict=anime_id', { method: 'POST', body: { anime_id: id, note: $('#nt').value, editor_pick: true }, prefer: 'resolution=merge-duplicates,return=minimal' }); catalog(); });
  document.querySelectorAll('[data-f]').forEach(el => { el.onchange = run(async () => { const id = el.closest('tr').dataset.id, f = el.dataset.f; await api(`catalog?anime_id=eq.${id}`, { method: 'PATCH', body: { [f]: f === 'sort' ? +el.value : el.checked } }); toast('Tersimpan'); }); });
  document.querySelectorAll('[data-del]').forEach(b => { b.onclick = run(async () => { if (!confirm('Hapus dari katalog?')) return; await api(`catalog?anime_id=eq.${b.closest('tr').dataset.id}`, { method: 'DELETE' }); catalog(); }); });
}

async function streams() {
  $('#m').innerHTML = `<h2>Episode dan Server Streaming</h2>
  <div class="card"><div class="row"><div><label>ID AniList</label><input id="sa" type="number"></div><div><label>Episode</label><input id="se" type="number" value="1"></div><button class="btn s sm" id="ld">Tampilkan</button></div></div>
  <div id="sl"></div>
  <div class="card"><h3 style="margin-top:0">Tambah link</h3>
  <div class="row"><div><label>Server</label><input id="sv" value="Server 1"></div><div><label>Kualitas</label><select id="sq"><option value="">Auto (HLS)</option><option>360p</option><option>480p</option><option>720p</option><option>1080p</option></select></div>
  <div><label>Audio / sub</label><select id="sg"><option value="sub-id">Sub Indonesia</option><option value="sub-en">Sub English</option><option value="dub-ja">Dub Jepang</option><option value="dub-en">Dub English</option></select></div>
  <div><label>Tipe</label><select id="st"><option value="auto">Otomatis</option><option value="hls">HLS (.m3u8)</option><option value="video">MP4</option><option value="youtube">YouTube</option></select></div></div>
  <div class="row"><div><label>URL (boleh pakai {ep} untuk banyak episode sekaligus)</label><input id="su" placeholder="https://cdn-anda.com/anime/{ep}.m3u8"></div></div>
  <div class="row"><div><label>Episode dari</label><input id="e1" type="number"></div><div><label>sampai</label><input id="e2" type="number"></div><div><label>Opening (detik: mulai,akhir)</label><input id="op" placeholder="85,175"></div><div><label>Ending (detik: mulai,akhir)</label><input id="ed" placeholder="1320,1410"></div></div>
  <div class="row"><div><label>Subtitle (JSON)</label><textarea id="sb" placeholder='[{"lang":"id","label":"Indonesia","url":"https://..."}]'></textarea></div></div>
  <div class="row"><div><label>Unggah subtitle .vtt (otomatis menambah ke JSON di atas)</label><input id="sf" type="file" accept=".vtt"></div><div class="sm"><label>Khusus Premium</label><input id="sp" type="checkbox"></div></div>
  <button class="btn" id="sx">Simpan link</button></div>`;
  const load = run(async () => {
    const a = +$('#sa').value, e = +$('#se').value; if (!a || !e) return;
    const r = await api(`streams?anime_id=eq.${a}&ep=eq.${e}&order=server.asc,quality.desc`);
    $('#sl').innerHTML = `<div class="card"><table><tr><th>Server</th><th>Kualitas</th><th>Audio</th><th>URL</th><th></th></tr>${r.map(x => `<tr><td>${esc(x.server)}${x.premium_only ? ' (Premium)' : ''}</td><td>${esc(x.quality)}</td><td>${esc(x.lang)}</td><td style="word-break:break-all">${esc(x.url)}</td><td><button class="btn d" data-x="${x.id}">Hapus</button></td></tr>`).join('') || '<tr><td colspan="5" class="mu">Belum ada link.</td></tr>'}</table></div>`;
    document.querySelectorAll('[data-x]').forEach(b => { b.onclick = run(async () => { await api(`streams?id=eq.${b.dataset.x}`, { method: 'DELETE' }); load(); }); });
  });
  $('#ld').onclick = load;
  $('#sf').onchange = run(async () => {
    const f = $('#sf').files[0]; if (!f) return;
    const a = +$('#sa').value || 0, e = +$('#se').value || 0, lang = prompt('Kode bahasa subtitle (id/en):', 'id') || 'id';
    const url = await upload('subtitles', `${a}/${e}-${lang}-${Date.now()}.vtt`, f);
    let arr = []; try { arr = JSON.parse($('#sb').value || '[]'); } catch { /* kosong */ }
    arr.push({ lang, label: lang === 'id' ? 'Indonesia' : lang === 'en' ? 'English' : lang, url }); $('#sb').value = JSON.stringify(arr); toast('Subtitle diunggah');
  });
  $('#sx').onclick = run(async () => {
    const a = +$('#sa').value, url = $('#su').value.trim(); if (!a || !url) return toast('Isi ID anime dan URL');
    const e1 = +$('#e1').value || +$('#se').value, e2 = +$('#e2').value || e1;
    const pair = s => { const p = s.split(',').map(Number); return p.length === 2 && p.every(n => !isNaN(n)) ? p : null; };
    const skip = {}; const op = pair($('#op').value), ed = pair($('#ed').value); if (op) skip.op = op; if (ed) skip.ed = ed;
    let subs = []; try { subs = JSON.parse($('#sb').value || '[]'); } catch { return toast('JSON subtitle tidak valid'); }
    const rows = []; for (let ep = e1; ep <= e2; ep++) rows.push({ anime_id: a, ep, server: $('#sv').value || 'Server 1', quality: $('#sq').value, url: url.replace(/\{ep\}/g, ep).replace(/\{ep2\}/g, String(ep).padStart(2, '0')), type: $('#st').value, lang: $('#sg').value, subs, skip, premium_only: $('#sp').checked });
    await api('streams', { method: 'POST', body: rows, prefer: 'return=minimal' }); toast(rows.length + ' link tersimpan'); $('#sa').value = a; $('#se').value = e1; load();
  });
}

async function users() {
  $('#m').innerHTML = `<h2>Pengguna</h2><div class="card"><div class="row"><div><input id="q" placeholder="Cari nama pengguna"></div><button class="btn sm" id="go">Cari</button></div></div><div id="ul"></div>`;
  const load = run(async () => {
    const q = $('#q').value.trim();
    const r = await api(`profiles?order=created_at.desc&limit=50${q ? `&username=ilike.*${encodeURIComponent(q)}*` : ''}&select=id,username,role,banned,premium_until,eps_watched,created_at`);
    $('#ul').innerHTML = `<div class="card"><table><tr><th>Pengguna</th><th>Peran</th><th>Premium</th><th>Status</th><th></th></tr>${r.map(u => `<tr data-id="${u.id}"><td>${esc(u.username)}<br><small>${u.eps_watched} ep</small></td><td><select data-role style="width:120px">${['user', 'moderator', 'admin'].map(x => `<option ${x === u.role ? 'selected' : ''}>${x}</option>`).join('')}</select></td><td>${u.premium_until && new Date(u.premium_until) > new Date() ? `<span class="ok">${new Date(u.premium_until).toLocaleDateString('id-ID')}</span>` : '-'}<br><button class="btn s" data-p="30">+30 hari</button><button class="btn s" data-p="0">Cabut</button></td><td>${u.banned ? '<span class="bad">Diblokir</span>' : 'Aktif'}</td><td><button class="btn ${u.banned ? 's' : 'd'}" data-ban="${u.banned ? 0 : 1}">${u.banned ? 'Buka blokir' : 'Blokir'}</button></td></tr>`).join('')}</table></div>`;
    document.querySelectorAll('[data-role]').forEach(s => { s.onchange = run(async () => { await api(`profiles?id=eq.${s.closest('tr').dataset.id}`, { method: 'PATCH', body: { role: s.value } }); toast('Peran diubah'); }); });
    document.querySelectorAll('[data-ban]').forEach(b => { b.onclick = run(async () => { await api(`profiles?id=eq.${b.closest('tr').dataset.id}`, { method: 'PATCH', body: { banned: b.dataset.ban === '1' } }); load(); }); });
    document.querySelectorAll('[data-p]').forEach(b => { b.onclick = run(async () => { const id = b.closest('tr').dataset.id, d = +b.dataset.p; const u = r.find(x => x.id === id); const base = u.premium_until && new Date(u.premium_until) > new Date() ? new Date(u.premium_until) : new Date(); await api(`profiles?id=eq.${id}`, { method: 'PATCH', body: { premium_until: d ? new Date(base.getTime() + d * 864e5).toISOString() : null } }); load(); }); });
  });
  $('#go').onclick = load; load();
}

async function mod() {
  const r = await api('reports?status=eq.open&order=created_at.desc&limit=50');
  const tbl = { comment: 'comments', thread: 'threads', post: 'posts' };
  const targets = await Promise.all(r.map(x => api(`${tbl[x.target_type]}?id=eq.${x.target_id}&select=*`).then(a => a[0]).catch(() => null)));
  $('#m').innerHTML = `<h2>Moderasi</h2>${r.length ? r.map((x, i) => { const t = targets[i]; return `<div class="card" data-id="${x.id}" data-tt="${tbl[x.target_type]}" data-ti="${x.target_id}" data-au="${t ? t.user_id : ''}"><b>${x.target_type}</b> #${x.target_id} <small>alasan: ${esc(x.reason)}</small><p>${t ? esc(t.body || t.title) : '<i class="mu">Konten sudah dihapus</i>'}</p><button class="btn s" data-a="hide">Sembunyikan</button><button class="btn d" data-a="del">Hapus</button><button class="btn d" data-a="ban">Blokir penulis</button><button class="btn s" data-a="dismiss">Abaikan laporan</button></div>`; }).join('') : '<p class="mu">Tidak ada laporan terbuka.</p>'}`;
  document.querySelectorAll('[data-a]').forEach(b => { b.onclick = run(async () => {
    const c = b.closest('.card'), a = b.dataset.a;
    if (a === 'hide') await api(`${c.dataset.tt}?id=eq.${c.dataset.ti}`, { method: 'PATCH', body: { hidden: true } });
    if (a === 'del') await api(`${c.dataset.tt}?id=eq.${c.dataset.ti}`, { method: 'DELETE' });
    if (a === 'ban' && c.dataset.au) await api(`profiles?id=eq.${c.dataset.au}`, { method: 'PATCH', body: { banned: true } });
    await api(`reports?id=eq.${c.dataset.id}`, { method: 'PATCH', body: { status: a === 'dismiss' ? 'dismissed' : 'done' } });
    mod();
  }); });
}

async function ann() {
  const r = await api('announcements?order=created_at.desc&limit=30');
  $('#m').innerHTML = `<h2>Pengumuman</h2><p class="mu">Tampil di Pusat Notifikasi semua pengguna.</p><div class="card"><div class="row"><div><label>Judul</label><input id="t"></div><div><label>Tautan (opsional, mis. #/anime/16498)</label><input id="l"></div></div><div class="row"><div><label>Isi</label><textarea id="b"></textarea></div></div><button class="btn" id="s">Kirim pengumuman</button></div>
  <div class="card"><table>${r.map(x => `<tr data-id="${x.id}"><td><b>${esc(x.title)}</b><br><small>${esc(x.body || '')}</small></td><td><button class="btn s" data-tg="${x.active ? 0 : 1}">${x.active ? 'Nonaktifkan' : 'Aktifkan'}</button><button class="btn d" data-del>Hapus</button></td></tr>`).join('')}</table></div>`;
  $('#s').onclick = run(async () => { if (!$('#t').value.trim()) return toast('Isi judul'); await api('announcements', { method: 'POST', body: { title: $('#t').value.trim(), body: $('#b').value, link: $('#l').value || null }, prefer: 'return=minimal' }); ann(); });
  document.querySelectorAll('[data-tg]').forEach(b => { b.onclick = run(async () => { await api(`announcements?id=eq.${b.closest('tr').dataset.id}`, { method: 'PATCH', body: { active: b.dataset.tg === '1' } }); ann(); }); });
  document.querySelectorAll('[data-del]').forEach(b => { b.onclick = run(async () => { await api(`announcements?id=eq.${b.closest('tr').dataset.id}`, { method: 'DELETE' }); ann(); }); });
}

async function money() {
  const cfg = {}; (await api('app_config?select=key,value')).forEach(x => { cfg[x.key] = x.value; });
  const codes = await api('redeem_codes?order=created_at.desc&limit=30');
  $('#m').innerHTML = `<h2>Iklan dan Premium</h2><div class="card"><h3 style="margin-top:0">Pengaturan aplikasi</h3>
  <div class="row"><div><label>Iklan aktif</label><select id="ae"><option value="true" ${cfg.ads_enabled ? 'selected' : ''}>Ya</option><option value="false" ${!cfg.ads_enabled ? 'selected' : ''}>Tidak</option></select></div><div><label>Mode uji iklan</label><select id="at"><option value="true" ${cfg.admob_testing !== false ? 'selected' : ''}>Uji (aman)</option><option value="false" ${cfg.admob_testing === false ? 'selected' : ''}>Produksi</option></select></div></div>
  <div class="row"><div><label>ID unit banner AdMob</label><input id="ab" value="${esc(cfg.admob_banner || '')}"></div></div>
  <div class="row"><div><label>Batas unduhan gratis</label><input id="fd" type="number" value="${cfg.free_download_limit ?? 3}"></div><div><label>Batas unduhan Premium</label><input id="pd" type="number" value="${cfg.premium_download_limit ?? 30}"></div></div>
  <div class="row"><div><label>Tautan pembelian Premium (Saweria/Trakteer/WhatsApp)</label><input id="pu" value="${esc(cfg.premium_url || '')}"></div></div><button class="btn" id="sv">Simpan</button></div>
  <div class="card"><h3 style="margin-top:0">Buat kode Premium</h3><div class="row"><div><label>Jumlah kode</label><input id="n" type="number" value="5"></div><div><label>Masa aktif (hari)</label><input id="d" type="number" value="30"></div><button class="btn sm" id="gn">Buat</button></div>
  <table><tr><th>Kode</th><th>Hari</th><th>Status</th></tr>${codes.map(c => `<tr><td><code>${c.code}</code></td><td>${c.days}</td><td>${c.used_by ? '<span class="bad">terpakai</span>' : '<span class="ok">tersedia</span>'}</td></tr>`).join('')}</table></div>`;
  $('#sv').onclick = run(async () => {
    const rows = [['ads_enabled', $('#ae').value === 'true'], ['admob_testing', $('#at').value === 'true'], ['admob_banner', $('#ab').value.trim()], ['free_download_limit', +$('#fd').value], ['premium_download_limit', +$('#pd').value], ['premium_url', $('#pu').value.trim()]].map(([key, value]) => ({ key, value }));
    await api('app_config?on_conflict=key', { method: 'POST', body: rows, prefer: 'resolution=merge-duplicates,return=minimal' }); toast('Tersimpan');
  });
  $('#gn').onclick = run(async () => {
    const A = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789', rnd = n => Array.from(crypto.getRandomValues(new Uint8Array(n)), x => A[x % A.length]).join('');
    const rows = Array.from({ length: +$('#n').value || 1 }, () => ({ code: `NK-${rnd(4)}-${rnd(4)}`, days: +$('#d').value || 30 }));
    await api('redeem_codes', { method: 'POST', body: rows, prefer: 'return=minimal' }); money();
  });
}
boot();
