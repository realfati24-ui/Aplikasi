const cache = {};
export const isNative = () => !!(window.Capacitor && window.Capacitor.isNativePlatform && window.Capacitor.isNativePlatform());
// Ambil plugin Capacitor (tanpa bundler). Mengembalikan null bila bukan di aplikasi Android.
export function plugin(name) {
  if (name in cache) return cache[name];
  const C = window.Capacitor;
  let p = null;
  try { if (C && isNative()) p = (C.Plugins && C.Plugins[name]) || (C.registerPlugin && C.registerPlugin(name)) || null; } catch { p = null; }
  return (cache[name] = p);
}
export const fileSrc = uri => (window.Capacitor && window.Capacitor.convertFileSrc ? window.Capacitor.convertFileSrc(uri) : uri);
