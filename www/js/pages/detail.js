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
import { embedUrl } from '../sources/youtube.js';
import { toast } from '../core/toast.js';

async function detail({ params, alive }) {
  const id = +params.id;
  mount('<div class="w"><div class="msg">Memuat...</div></div>');
  try {
    const m = await loadAnime(id);
    if (!alive()) return;
    const n = norm(m), total = episodeCount(m), cur = () => library.get(m.id);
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
      <select id="ws"><option value="">Tambah ke koleksi</option>${Object.entries(STATUS).map(([k, v]) => `<option value="${k}">${v}</option>`).join('')}<option value="-">Hapus dari koleksi</option></select>
      <button class="btn s" id="sh">${icon('share', 16)} Bagikan</button></div>
    ${section('Sinopsis', 'info', `<div class="syn clamp" id="sy">${esc(desc)}</div><button class="more" id="sm">Selengkapnya</button>`)}
    ${section(`Episode (${total})`, 'list', episodesBlock(m.id, total, 0))}
    ${links.length ? section('Platform resmi', 'external', `<div class="act">${links.map(l => `<a class="btn s" target="_blank" rel="noopener" href="${esc(l.url)}">${esc(l.site)}</a>`).join('')}</div>`) : ''}
    ${ch.length ? section('Karakter dan Seiyuu', 'users', `<div class="row">${ch.map(e => `<div class="card chr"><div class="card-im round"><img loading="lazy" src="${esc(e.node.image.medium)}" alt=""></div><b class="card-t">${esc(e.node.name.full)}</b><small class="card-s">${esc(e.voiceActors[0] ? e.voiceActors[0].name.full : '')}</small></div>`).join('')}</div>`) : ''}
    ${rel.length ? section('Terkait', 'link', row(rel.map(x => card(norm(x))))) : ''}
    ${rec.length ? section('Rekomendasi', 'sparkles', row(rec.map(x => card(norm(x))))) : ''}</div>`);
    document.querySelector('[data-back]').onclick = () => (history.length > 1 ? history.back() : (location.hash = '#/'));
    bindEpisodes(document);
    const ws = $('#ws'); ws.value = (cur() || {}).w || '';
    ws.onchange = () => { library.set(n, ws.value && ws.value !== '-' ? ws.value : ''); if (ws.value === '-') ws.value = ''; toast('Koleksi diperbarui'); };
    $('#sm').onclick = e => { $('#sy').classList.toggle('clamp'); e.target.textContent = $('#sy').classList.contains('clamp') ? 'Selengkapnya' : 'Ringkas'; };
    $('#sh').onclick = () => { const u = 'https://anilist.co/anime/' + m.id; if (navigator.share) navigator.share({ title: title(m), url: u }).catch(() => {}); else if (navigator.clipboard) navigator.clipboard.writeText(u).then(() => toast('Tautan disalin')); };
    const tr = $('#tr');
    if (tr) tr.onclick = () => modal(`<div class="yt"><iframe src="${esc(embedUrl(m.trailer.id))}" allow="autoplay; encrypted-media" allowfullscreen></iframe></div>`, { cls: 'wide' });
  } catch (e) { if (alive()) errorView($('#app'), e, () => detail({ params, alive })); }
}
route('/anime/:id', detail);
