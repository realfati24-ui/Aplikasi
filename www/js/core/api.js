const URL_ = 'https://graphql.anilist.co';
const cache = new Map();
export const M = 'id title{romaji english}coverImage{large extraLarge}bannerImage averageScore episodes format status seasonYear genres';

export async function gql(query, variables = {}, ttl = 300000) {
  const key = query + JSON.stringify(variables);
  const hit = cache.get(key);
  if (hit && Date.now() - hit.t < ttl) return hit.d;
  const r = await fetch(URL_, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify({ query, variables }),
  });
  if (r.status === 429) throw Error('Terlalu banyak permintaan, tunggu sebentar lalu coba lagi');
  const j = await r.json();
  if (j.errors) throw Error(j.errors[0].message);
  cache.set(key, { t: Date.now(), d: j.data });
  return j.data;
}

export const title = m => m.title.english || m.title.romaji;
export const norm = m => ({
  id: m.id, title: title(m), cover: m.coverImage.large,
  score: m.averageScore ? (m.averageScore / 10).toFixed(1) : '-',
  format: m.format || '', eps: m.episodes || 0,
});
// Data lama (v1) memakai kunci t/c/s; ubah ke bentuk baru.
export const fixLegacy = x => (x.title ? x : { id: x.id, title: x.t, cover: x.c, score: x.s, format: '', eps: 0, w: x.w });

export const season = () => {
  const d = new Date();
  return { s: ['WINTER', 'SPRING', 'SUMMER', 'FALL'][Math.floor(d.getMonth() / 3)], y: d.getFullYear() };
};
export const episodeCount = a => Math.max(1, a.episodes || (a.nextAiringEpisode ? a.nextAiringEpisode.episode - 1 : 0) || 12);

const DETAIL = `query($id:Int){Media(id:$id,type:ANIME){${M} description(asHtml:false) duration source popularity favourites
  trailer{id site} studios(isMain:true){nodes{name}} nextAiringEpisode{episode airingAt}
  externalLinks{site url type} streamingEpisodes{title thumbnail url site}
  characters(perPage:12,sort:[ROLE,RELEVANCE]){edges{role node{name{full}image{medium}}voiceActors(language:JAPANESE){name{full}}}}
  relations{edges{relationType node{${M} type}}}
  recommendations(perPage:10,sort:RATING_DESC){nodes{mediaRecommendation{${M}}}}}}`;
export const loadAnime = id => gql(DETAIL, { id }, 600000).then(d => d.Media);

export const clearCache = () => cache.clear();
