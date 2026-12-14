import { api, rpc, user, enabled } from './client.js';
const me = () => user() && user().id;
const PR = 'profiles(username,avatar_url,premium_until)';

export const comments = {
  list: (a, ep) => api(`comments?anime_id=eq.${a}&ep=eq.${ep}&order=created_at.asc&limit=200&select=id,body,parent_id,created_at,user_id,${PR},comment_votes(value,user_id)`),
  add: (a, ep, body, parent) => api('comments', { method: 'POST', body: { anime_id: a, ep, user_id: me(), parent_id: parent || null, body }, prefer: 'return=minimal' }),
  async vote(id, val, existing) {
    if (existing === val) return api(`comment_votes?comment_id=eq.${id}&user_id=eq.${me()}`, { method: 'DELETE' });
    return api('comment_votes?on_conflict=comment_id,user_id', { method: 'POST', body: { comment_id: id, user_id: me(), value: val }, prefer: 'resolution=merge-duplicates' });
  },
  del: id => api(`comments?id=eq.${id}`, { method: 'DELETE' }),
};
export const report = (type, id, reason) => api('reports', { method: 'POST', body: { reporter_id: me(), target_type: type, target_id: id, reason }, prefer: 'return=minimal' });

export const reviews = {
  list: a => api(`reviews?anime_id=eq.${a}&order=updated_at.desc&limit=50&select=rating,body,updated_at,user_id,${PR}`),
  save: (a, rating, body) => api('reviews?on_conflict=anime_id,user_id', { method: 'POST', body: { anime_id: a, user_id: me(), rating, body, updated_at: new Date().toISOString() }, prefer: 'resolution=merge-duplicates' }),
};

export const forum = {
  threads: (q, cat) => api(`threads?order=created_at.desc&limit=50&hidden=eq.false${cat ? `&category=eq.${cat}` : ''}${q ? `&title=ilike.*${encodeURIComponent(q)}*` : ''}&select=id,title,category,anime_id,created_at,profiles(username,avatar_url),posts(count)`),
  thread: id => api(`threads?id=eq.${id}&select=*,profiles(username,avatar_url)`).then(r => r[0]),
  posts: id => api(`posts?thread_id=eq.${id}&hidden=eq.false&order=created_at.asc&select=*,profiles(username,avatar_url)`),
  create: o => api('threads', { method: 'POST', body: { ...o, user_id: me() }, prefer: 'return=representation' }).then(r => r[0]),
  reply: (id, body) => api('posts', { method: 'POST', body: { thread_id: id, user_id: me(), body }, prefer: 'return=minimal' }),
  del: (kind, id) => api(`${kind}?id=eq.${id}`, { method: 'DELETE' }),
};

export const social = {
  profile: id => api(`profiles?id=eq.${id}&select=id,username,avatar_url,bio,premium_until,eps_watched,minutes_watched,hide_stats,created_at`).then(r => r[0]),
  counts: id => rpc('profile_counts', { uid: id }),
  isFollowing: id => api(`follows?follower_id=eq.${me()}&following_id=eq.${id}&select=follower_id`).then(r => r.length > 0),
  follow: id => api('follows', { method: 'POST', body: { follower_id: me(), following_id: id }, prefer: 'return=minimal' }),
  unfollow: id => api(`follows?follower_id=eq.${me()}&following_id=eq.${id}`, { method: 'DELETE' }),
};

export const notif = {
  list: () => api(`notifications?user_id=eq.${me()}&order=created_at.desc&limit=50`),
  announcements: () => api('announcements?active=eq.true&order=created_at.desc&limit=10'),
  markRead: () => api(`notifications?user_id=eq.${me()}&read=eq.false`, { method: 'PATCH', body: { read: true }, prefer: 'return=minimal' }),
  unread: () => api(`notifications?user_id=eq.${me()}&read=eq.false&select=id`).then(r => r.length),
};

export const stats = {
  topWatched: (days = 7, limit = 20) => rpc('top_watched', { p_days: days, p_limit: limit }),
  topRated: (limit = 30) => rpc('top_rated', { p_limit: limit }),
  editorPicks: () => api('catalog?editor_pick=eq.true&hidden=eq.false&order=sort.asc&select=anime_id,note&limit=20'),
  hidden: () => api('catalog?hidden=eq.true&select=anime_id'),
  logView: (anime_id, ep) => { if (enabled()) api('watch_events', { method: 'POST', body: { anime_id, ep, user_id: me() || null }, prefer: 'return=minimal' }).catch(() => {}); },
};
