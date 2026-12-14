export const fmtTime = s => {
  if (!isFinite(s) || s < 0) s = 0;
  const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = Math.floor(s % 60);
  const p = n => String(n).padStart(2, '0');
  return h ? `${h}:${p(m)}:${p(x)}` : `${m}:${p(x)}`;
};
export const pad = (n, l = 2) => String(n).padStart(l, '0');
export const slug = t => String(t).toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
export const num = n => (n || 0).toLocaleString('id-ID');
export const ago = iso => {
  const s = Math.max(1, Math.floor((Date.now() - new Date(iso)) / 1000));
  if (s < 60) return 'baru saja';
  const m = Math.floor(s / 60); if (m < 60) return m + ' mnt lalu';
  const h = Math.floor(m / 60); if (h < 24) return h + ' jam lalu';
  const d = Math.floor(h / 24); if (d < 30) return d + ' hari lalu';
  return new Date(iso).toLocaleDateString('id-ID');
};
export const bytes = n => (n > 1073741824 ? (n / 1073741824).toFixed(2) + ' GB' : n > 1048576 ? (n / 1048576).toFixed(1) + ' MB' : Math.round(n / 1024) + ' KB');
