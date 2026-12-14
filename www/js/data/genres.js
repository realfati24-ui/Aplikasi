// [nilai, label, ikon, tipe]  tipe: g = genre AniList, t = tag AniList
export const GENRES = [
  ['Action', 'Aksi', 'bolt', 'g'], ['Adventure', 'Petualangan', 'compass', 'g'], ['Comedy', 'Komedi', 'smile', 'g'],
  ['Drama', 'Drama', 'mask', 'g'], ['Fantasy', 'Fantasi', 'wand', 'g'], ['Romance', 'Romantis', 'heart', 'g'],
  ['Isekai', 'Isekai', 'sparkles', 't'], ['School', 'Sekolah', 'users', 't'], ['Sci-Fi', 'Sci-Fi', 'rocket', 'g'],
  ['Slice of Life', 'Slice of Life', 'coffee', 'g'], ['Horror', 'Horor', 'ghost', 'g'], ['Sports', 'Olahraga', 'trophy', 'g'],
  ['Supernatural', 'Supernatural', 'eye', 'g'], ['Mystery', 'Misteri', 'search', 'g'], ['Thriller', 'Thriller', 'flame', 'g'],
  ['Mecha', 'Mecha', 'robot', 'g'], ['Music', 'Musik', 'music', 'g'], ['Psychological', 'Psikologis', 'brain', 'g'],
];
// "g:Action" / "t:Isekai" -> {g, tg}
export const parseGenre = v => { if (!v) return { g: null, tg: null }; const [t, n] = v.split(/:(.+)/); return t === 't' ? { g: null, tg: n } : { g: n, tg: null }; };
export const gkey = x => x[3] + ':' + x[0];
