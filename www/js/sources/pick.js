export const LANG = { 'sub-id': 'Sub Indonesia', 'sub-en': 'Sub English', 'dub-ja': 'Dub Jepang', 'dub-en': 'Dub English', '': 'Default' };
// Pilih stream terbaik dari server/bahasa/kualitas yang diminta (sel) dan preferensi pengguna (prefs).
export function pick(streams, sel = {}, prefs = {}) {
  if (!streams.length) return null;
  const servers = [...new Set(streams.map(s => s.server))];
  const server = servers.includes(sel.server) ? sel.server : servers[0];
  const ss = streams.filter(s => s.server === server);
  const langs = [...new Set(ss.map(s => s.lang))];
  const lang = langs.includes(sel.lang) ? sel.lang : langs.includes(prefs.audio) ? prefs.audio : langs[0];
  const qs = ss.filter(s => s.lang === lang).sort((a, b) => b.q - a.q);
  let want = sel.q != null ? sel.q : prefs.quality && prefs.quality !== 'auto' ? +prefs.quality : 0;
  if (sel.q == null && prefs.saver) want = Math.min(want || 480, 480);
  const stream = qs.find(s => s.q === want) || (want ? qs.find(s => s.q && s.q <= want) : null) || qs[0];
  return { stream, server, lang, servers, langs, qs };
}
