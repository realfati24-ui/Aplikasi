const plugin = () => window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.ScreenOrientation;
export async function lockLandscape() {
  try { const p = plugin(); if (p) await p.lock({ orientation: 'landscape' }); else if (screen.orientation && screen.orientation.lock) await screen.orientation.lock('landscape'); } catch { /* tidak didukung */ }
}
export async function unlock() {
  try { const p = plugin(); if (p) await p.unlock(); else if (screen.orientation && screen.orientation.unlock) screen.orientation.unlock(); } catch { /* tidak didukung */ }
}
