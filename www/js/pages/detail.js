import { route } from '../core/router.js';
import { $, mount, esc } from '../core/dom.js';
import { loadAnime, norm, title, episodeCount } from '../core/api.js';
import { icon } from '../core/icons.js';
import { num } from '../core/format.js';
import { library, STATUS } from '../core/library.js';
import { wp } from '../core/progress.js';
import { card } from '../ui/card.js';
import { section, row } from '../ui/section.js';
import { episodesBlock, bindEpisodes } from '../ui/episodes.js';
import { modal } from '../ui/modal.js';
import { errorView } from '../ui/empty.js';
import { mountComments } from '../ui/comments.js';
import { mountReviews } from '../ui/reviews.js';
import { openDownloadSheet } from '../ui/dlsheet.js';
import { embedUrl } from '../sources/youtube.js';
import { hasReminder, toggleReminder } from '../notify/local.js';
import { toast } from '../core/toast.js';

async function detail({ params, alive }) {
  const id = +params.id;
  mount('<div class="w"><div class="msg">Memuat...</div></div>');
  try {
    const m = await loadAnime(id);
    if (!alive()) return;
    const n = norm(m), total = episodeCount(m), cur = () => library.get(m.id) || {};
    const desc = (m.description || 'Belum ada sinopsis.').replace(/<br\s*\/?>/gi, '\n').replace(/<[^>]+>/g, '');
    const st = { FINISHED: 'Selesai', RELEASING: 'Sedang tayang', NOT_YET_RELEASED: 'Belum rilis', CANCELLED: 'Dibatalkan', HIATUS: 'Hiatus' }[m.status] || m.status;
    const links = (m.externalLinks || []).filter(l => l.type === 'STREAMING'), na = m.nextAiringEpisode;
    const rec = m.recommendations.nodes.map(x => x.mediaRecommendation).filter(Boolean);
    const rel = m.relations.edges.filter(e => e.node.type === 'ANIME').map(e => e.node);
    const ch = m.characters.edges, resume = wp.resumeEp(m.id, total), hasHist = wp.recent().some(x => x.id === m.id);
    mount(`<div class="dh" style="background-image:url('${esc(m.bannerImage || m.coverImage.extraLarge)}')"><button class="bk" data-back aria-label="Kembali">${icon('back', 20)}</button></div>
    <div class="w"><div class="dt"><div class="im"><img src="${esc(m.coverImage.extraLarge || m.coverImage.large)}" alt=""></div>
      <div><h1>${esc(title(m))}</h1><div class="meta"><span>${icon('star', 13)} ${n.score}</span><span>${esc(m.format || '')}</span><span>${m.episodes ? m.episodes + ' episode' : 'Episode ?'}</span>${m.duration ? `<span>${m.duration} mnt</span>` : ''}<span>${esc(st)}${m.seasonYear ? ' ' + m.seasonYear : ''}</span>${m.studios.nodes[0] ? `<span>${esc(m.studios.nodes[0].name)}</span>` : ''}</div>
      <div class="meta"><span>${icon('heart', 13)} ${num(m.favourites)}</span><span>${icon('users', 13)} ${num(m.popularity)}</span></div></div></div>
    ${na ? `<p class="note">${icon('clock', 14)} Episode ${na.episode} tayang ${esc(new Date(na.airingAt * 1000).toLocaleString('id-ID', { weekday: 'long', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }))}</p>` : ''}
    <div class="tg">${(m.genres || []).map(g => `<span>${esc(g)}</span>`).join('')}</div>
    <div class="act"><a class="btn big" href="#/watch/${m.id}/${resume}">${icon('play', 18)} ${hasHist ? 'Lanjut Episode ' + resume : 'Tonton Episode 1'}</a></div>
    <div class="act">${m.trailer && m.trailer.site === 'youtube' ? `<button class="btn s" id="tr">${icon('film', 16)} Trailer</button>` : ''}
      <button class="btn s" id="fv"></button><button class="btn s" id="bl"></button><button class="btn s" id="dlb">${icon('download', 16)} Unduh</button><button class="btn s" id="sh">${icon('share', 16)} Bagikan</button></div>
    <div class="fl2"><select id="ws"><option value="">Status koleksi</option>${Object.entries(STATUS).map(([k, v]) => `<option value="${k}">${v}</option>`).join('')}</select>
      <select id="rt"><option value="0">Rating Anda</option>${Array.from({ length: 10 }, (_, i) => `<option value="${i + 1}">${i + 1} / 10</option>`).join('')}</select></div>
    ${section('Sinopsis', 'info', `<div class="syn clamp" id="sy">${esc(desc)}</div><button class="more" id="sm">Selengkapnya</button>`)}
    ${section(`Episode (${total})`, 'list', episodesBlock(m.id, total, 0))}
    ${links.length ? section('Platform resmi', 'external', `<div class="act">${links.map(l => `<a class="btn s" target="_blank" rel="noopener" href="${esc(l.url)}">${esc(l.site)}</a>`).join('')}</div>`) : ''}
    ${ch.length ? section('Karakter dan Seiyuu', 'users', `<div class="row">${ch.map(e => `<div class="card chr"><div class="card-im round"><img loading="lazy" src="${esc(e.node.image.medium)}" alt=""></div><b class="card-t">${esc(e.node.name.full)}</b><small class="card-s">${esc(e.voiceActors[0] ? e.voiceActors[0].name.full : '')}</small></div>`).join('')}</div>`) : ''}
    ${rel.length ? section('Terkait', 'link', row(rel.map(x => card(norm(x))))) : ''}
    ${rec.length ? section('Rekomendasi', 'sparkles', row(rec.map(x => card(norm(x))))) : ''}
    ${section('Rating dan Review', 'star', '<div id="rvw"></div>')}
    ${section('Komentar', 'message', '<div id="cmw"></div>')}
    <div class="act"><a class="btn s big" href="#/forum/new?anime=${m.id}&title=${encodeURIComponent('Rekomendasi: ' + title(m))}">${icon('send', 16)} Bagikan rekomendasi ke forum</a></div></div>`);
    document.querySelector('[data-back]').onclick = () => (history.length > 1 ? history.back() : (location.hash = '#/'));
    bindEpisodes(document);
    const paint = () => {
      $('#fv').innerHTML = `${icon('heart', 16)} ${cur().fav ? 'Favorit' : 'Tambah favorit'}`; $('#fv').classList.toggle('on', !!cur().fav);
      $('#bl').innerHTML = `${icon('bell', 16)} ${hasReminder(m.id) ? 'Diingatkan' : 'Ingatkan'}`; $('#bl').classList.toggle('on', hasReminder(m.id));
    };
    paint();
    $('#ws').value = cur().w || ''; $('#rt').value = String(cur().rating || 0);
    $('#fv').onclick = () => { library.update(n, { fav: !cur().fav }); paint(); toast('Koleksi diperbarui'); };
    $('#ws').onchange = e => { library.update(n, { w: e.target.value }); toast('Koleksi diperbarui'); };
    $('#rt').onchange = e => { library.update(n, { rating: +e.target.value }); toast('Rating disimpan'); };
    $('#bl').onclick = async () => { try { const on = await toggleReminder(m.id); toast(on ? 'Pengingat tayang diaktifkan' : 'Pengingat dimatikan'); } catch (e) { toast(e.message); } paint(); };
    $('#dlb').onclick = () => openDownloadSheet(n, total);
    $('#sm').onclick = e => { $('#sy').classList.toggle('clamp'); e.target.textContent = $('#sy').classList.contains('clamp') ? 'Selengkapnya' : 'Ringkas'; };
    $('#sh').onclick = () => { const u = 'https://anilist.co/anime/' + m.id; if (navigator.share) navigator.share({ title: title(m), url: u }).catch(() => {}); else if (navigator.clipboard) navigator.clipboard.writeText(u).then(() => toast('Tautan disalin')); };
    const tr = $('#tr');
    if (tr) tr.onclick = () => modal(`<div class="yt"><iframe src="${esc(embedUrl(m.trailer.id))}" allow="autoplay; encrypted-media" allowfullscreen></iframe></div>`, { cls: 'wide' });
    mountReviews($('#rvw'), { animeId: m.id }); mountComments($('#cmw'), { animeId: m.id, ep: 0 });
  } catch (e) { if (alive()) errorView($('#app'), e, () => detail({ params, alive })); }
}
route('/anime/:id', detail);
