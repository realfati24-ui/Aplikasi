const P = 'nk2_';
export const store = {
  get(k, d) { try { const v = localStorage.getItem(P + k); return v == null ? d : JSON.parse(v); } catch { return d; } },
  set(k, v) { try { localStorage.setItem(P + k, JSON.stringify(v)); } catch { /* storage penuh/dimatikan */ } },
  del(k) { try { localStorage.removeItem(P + k); } catch { /* abaikan */ } },
};
