import { toStream, fill } from './base.js';
// Sumber berbasis pola URL milik pengguna, misal https://server-saya.com/{id}/{ep}.m3u8
export const templateProvider = s => ({
  id: s.id, name: s.name,
  async resolve(a, ep) { return [toStream(fill(s.value, a, ep), s.name)].filter(Boolean); },
});
