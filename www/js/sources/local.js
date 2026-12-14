const files = new Map();
// Putar file video dari penyimpanan perangkat (milik sendiri).
export const local = {
  get: (id, ep) => files.get(id + ':' + ep) || null,
  pick(id, ep) {
    return new Promise(res => {
      const i = document.createElement('input');
      i.type = 'file'; i.accept = 'video/*,.mp4,.webm,.m3u8';
      i.onchange = () => {
        const f = i.files[0];
        if (!f) return res(null);
        const s = { url: URL.createObjectURL(f), type: 'video', sub: '', label: f.name };
        files.set(id + ':' + ep, s);
        res(s);
      };
      i.click();
    });
  },
};
