-- =====================================================================
-- NimeKu - skema database Supabase (PostgreSQL)
-- Jalankan SELURUHNYA di Supabase > SQL Editor > New query > Run
-- Aman dijalankan ulang (memakai IF NOT EXISTS / OR REPLACE).
-- =====================================================================

-- ---------- PROFIL ----------
create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  username text unique not null,
  avatar_url text,
  bio text not null default '',
  role text not null default 'user' check (role in ('user','moderator','admin')),
  banned boolean not null default false,
  premium_until timestamptz,
  eps_watched int not null default 0,
  minutes_watched int not null default 0,
  hide_stats boolean not null default false,
  created_at timestamptz not null default now()
);

create or replace function public.is_admin() returns boolean
language sql stable security definer set search_path = public as
$$ select exists(select 1 from profiles where id = auth.uid() and role = 'admin') $$;

create or replace function public.is_staff() returns boolean
language sql stable security definer set search_path = public as
$$ select exists(select 1 from profiles where id = auth.uid() and role in ('admin','moderator')) $$;

create or replace function public.is_banned() returns boolean
language sql stable security definer set search_path = public as
$$ select coalesce((select banned from profiles where id = auth.uid()), false) $$;

create or replace function public.is_premium() returns boolean
language sql stable security definer set search_path = public as
$$ select coalesce((select premium_until > now() from profiles where id = auth.uid()), false) $$;

-- Profil otomatis dibuat saat pengguna mendaftar
create or replace function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = public as $$
declare base text; uname text;
begin
  base := coalesce(nullif(new.raw_user_meta_data->>'username',''), split_part(new.email,'@',1));
  base := regexp_replace(lower(base), '[^a-z0-9_]', '', 'g');
  if base = '' then base := 'user'; end if;
  uname := base;
  if exists(select 1 from profiles where username = uname) then uname := base || substr(md5(random()::text),1,4); end if;
  insert into profiles(id, username, avatar_url) values (new.id, uname, new.raw_user_meta_data->>'avatar_url');
  return new;
end $$;
drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users for each row execute function public.handle_new_user();

-- Pengguna biasa tidak boleh mengubah role / banned / premium sendiri
create or replace function public.protect_profile() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() and coalesce(current_setting('app.bypass', true), '') <> '1' then
    new.role := old.role; new.banned := old.banned; new.premium_until := old.premium_until;
  end if;
  return new;
end $$;
drop trigger if exists protect_profile_trg on public.profiles;
create trigger protect_profile_trg before update on public.profiles for each row execute function public.protect_profile();

alter table public.profiles enable row level security;
drop policy if exists "profil: semua boleh baca" on public.profiles;
create policy "profil: semua boleh baca" on public.profiles for select using (true);
drop policy if exists "profil: ubah milik sendiri" on public.profiles;
create policy "profil: ubah milik sendiri" on public.profiles for update using (auth.uid() = id or public.is_admin());

-- ---------- KOLEKSI & RIWAYAT (sinkronisasi) ----------
create table if not exists public.library_items (
  user_id uuid not null references public.profiles(id) on delete cascade,
  anime_id int not null,
  status text not null default '',
  fav boolean not null default false,
  rating int not null default 0,
  title text, cover text, score text, format text, eps int default 0,
  updated_at bigint not null default 0,
  primary key (user_id, anime_id)
);
create table if not exists public.watch_progress (
  user_id uuid not null references public.profiles(id) on delete cascade,
  anime_id int not null, ep int not null,
  t int not null default 0, d int not null default 0,
  title text, cover text, score text,
  updated_at bigint not null default 0,
  primary key (user_id, anime_id, ep)
);
alter table public.library_items enable row level security;
alter table public.watch_progress enable row level security;
drop policy if exists "koleksi: milik sendiri" on public.library_items;
create policy "koleksi: milik sendiri" on public.library_items for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "riwayat: milik sendiri" on public.watch_progress;
create policy "riwayat: milik sendiri" on public.watch_progress for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------- KATALOG (dikelola admin) & SERVER STREAMING ----------
create table if not exists public.catalog (
  anime_id int primary key,
  editor_pick boolean not null default false,
  hidden boolean not null default false,
  sort int not null default 0,
  note text,
  created_at timestamptz not null default now()
);
create table if not exists public.streams (
  id bigserial primary key,
  anime_id int not null,
  ep int not null,
  server text not null default 'Server 1',
  quality text default '',            -- contoh: 360p, 480p, 720p, 1080p
  url text not null,
  type text not null default 'auto',  -- auto | hls | video | youtube
  lang text not null default 'sub-id',-- sub-id | sub-en | dub-ja | dub-en
  subs jsonb not null default '[]',   -- [{"lang":"id","label":"Indonesia","url":"https://...vtt"}]
  skip jsonb not null default '{}',   -- {"op":[85,175],"ed":[1320,1410]} (detik)
  premium_only boolean not null default false,
  created_at timestamptz not null default now()
);
create index if not exists streams_lookup on public.streams (anime_id, ep);
alter table public.catalog enable row level security;
alter table public.streams enable row level security;
drop policy if exists "katalog: baca" on public.catalog;  create policy "katalog: baca" on public.catalog for select using (true);
drop policy if exists "katalog: admin tulis" on public.catalog; create policy "katalog: admin tulis" on public.catalog for all using (public.is_admin()) with check (public.is_admin());
drop policy if exists "stream: baca" on public.streams;
create policy "stream: baca" on public.streams for select using (not premium_only or public.is_premium() or public.is_admin());
drop policy if exists "stream: admin tulis" on public.streams; create policy "stream: admin tulis" on public.streams for all using (public.is_admin()) with check (public.is_admin());

-- ---------- KOMENTAR ----------
create table if not exists public.comments (
  id bigserial primary key,
  anime_id int not null, ep int not null default 0,
  user_id uuid not null references public.profiles(id) on delete cascade,
  parent_id bigint references public.comments(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 1000),
  hidden boolean not null default false,
  created_at timestamptz not null default now()
);
create index if not exists comments_lookup on public.comments (anime_id, ep, created_at);
create table if not exists public.comment_votes (
  comment_id bigint not null references public.comments(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  value smallint not null check (value in (-1, 1)),
  primary key (comment_id, user_id)
);
alter table public.comments enable row level security;
alter table public.comment_votes enable row level security;
drop policy if exists "komentar: baca" on public.comments; create policy "komentar: baca" on public.comments for select using (not hidden or public.is_staff());
drop policy if exists "komentar: tulis" on public.comments; create policy "komentar: tulis" on public.comments for insert with check (auth.uid() = user_id and not public.is_banned());
drop policy if exists "komentar: hapus" on public.comments; create policy "komentar: hapus" on public.comments for delete using (auth.uid() = user_id or public.is_staff());
drop policy if exists "komentar: moderasi" on public.comments; create policy "komentar: moderasi" on public.comments for update using (public.is_staff());
drop policy if exists "vote: baca" on public.comment_votes; create policy "vote: baca" on public.comment_votes for select using (true);
drop policy if exists "vote: milik sendiri" on public.comment_votes; create policy "vote: milik sendiri" on public.comment_votes for all using (auth.uid() = user_id) with check (auth.uid() = user_id and not public.is_banned());

-- ---------- FORUM ----------
create table if not exists public.threads (
  id bigserial primary key,
  user_id uuid not null references public.profiles(id) on delete cascade,
  anime_id int,
  category text not null default 'diskusi' check (category in ('diskusi','rekomendasi')),
  title text not null check (char_length(title) between 3 and 120),
  body text not null check (char_length(body) between 1 and 4000),
  hidden boolean not null default false,
  created_at timestamptz not null default now()
);
create table if not exists public.posts (
  id bigserial primary key,
  thread_id bigint not null references public.threads(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 2000),
  hidden boolean not null default false,
  created_at timestamptz not null default now()
);
alter table public.threads enable row level security;
alter table public.posts enable row level security;
drop policy if exists "thread: baca" on public.threads; create policy "thread: baca" on public.threads for select using (not hidden or public.is_staff());
drop policy if exists "thread: tulis" on public.threads; create policy "thread: tulis" on public.threads for insert with check (auth.uid() = user_id and not public.is_banned());
drop policy if exists "thread: hapus" on public.threads; create policy "thread: hapus" on public.threads for delete using (auth.uid() = user_id or public.is_staff());
drop policy if exists "thread: moderasi" on public.threads; create policy "thread: moderasi" on public.threads for update using (public.is_staff());
drop policy if exists "post: baca" on public.posts; create policy "post: baca" on public.posts for select using (not hidden or public.is_staff());
drop policy if exists "post: tulis" on public.posts; create policy "post: tulis" on public.posts for insert with check (auth.uid() = user_id and not public.is_banned());
drop policy if exists "post: hapus" on public.posts; create policy "post: hapus" on public.posts for delete using (auth.uid() = user_id or public.is_staff());
drop policy if exists "post: moderasi" on public.posts; create policy "post: moderasi" on public.posts for update using (public.is_staff());

-- ---------- SOSIAL, REVIEW, LAPORAN ----------
create table if not exists public.follows (
  follower_id uuid not null references public.profiles(id) on delete cascade,
  following_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (follower_id, following_id),
  check (follower_id <> following_id)
);
create table if not exists public.reviews (
  anime_id int not null,
  user_id uuid not null references public.profiles(id) on delete cascade,
  rating int not null check (rating between 1 and 10),
  body text not null default '' check (char_length(body) <= 2000),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  primary key (anime_id, user_id)
);
create table if not exists public.reports (
  id bigserial primary key,
  reporter_id uuid not null references public.profiles(id) on delete cascade,
  target_type text not null check (target_type in ('comment','thread','post')),
  target_id bigint not null,
  reason text not null,
  status text not null default 'open' check (status in ('open','done','dismissed')),
  created_at timestamptz not null default now()
);
alter table public.follows enable row level security;
alter table public.reviews enable row level security;
alter table public.reports enable row level security;
drop policy if exists "follow: baca" on public.follows; create policy "follow: baca" on public.follows for select using (true);
drop policy if exists "follow: tulis" on public.follows; create policy "follow: tulis" on public.follows for insert with check (auth.uid() = follower_id);
drop policy if exists "follow: hapus" on public.follows; create policy "follow: hapus" on public.follows for delete using (auth.uid() = follower_id);
drop policy if exists "review: baca" on public.reviews; create policy "review: baca" on public.reviews for select using (true);
drop policy if exists "review: milik sendiri" on public.reviews; create policy "review: milik sendiri" on public.reviews for all using (auth.uid() = user_id) with check (auth.uid() = user_id and not public.is_banned());
drop policy if exists "laporan: kirim" on public.reports; create policy "laporan: kirim" on public.reports for insert with check (auth.uid() = reporter_id);
drop policy if exists "laporan: staf baca" on public.reports; create policy "laporan: staf baca" on public.reports for select using (public.is_staff());
drop policy if exists "laporan: staf ubah" on public.reports; create policy "laporan: staf ubah" on public.reports for update using (public.is_staff());

-- ---------- NOTIFIKASI, PENGUMUMAN, KONFIGURASI ----------
create table if not exists public.notifications (
  id bigserial primary key,
  user_id uuid not null references public.profiles(id) on delete cascade,
  type text not null, title text not null, body text, link text,
  read boolean not null default false,
  created_at timestamptz not null default now()
);
create table if not exists public.announcements (
  id bigserial primary key, title text not null, body text, link text,
  active boolean not null default true, created_at timestamptz not null default now()
);
create table if not exists public.app_config (key text primary key, value jsonb not null);
alter table public.notifications enable row level security;
alter table public.announcements enable row level security;
alter table public.app_config enable row level security;
drop policy if exists "notif: milik sendiri baca" on public.notifications; create policy "notif: milik sendiri baca" on public.notifications for select using (auth.uid() = user_id);
drop policy if exists "notif: milik sendiri ubah" on public.notifications; create policy "notif: milik sendiri ubah" on public.notifications for update using (auth.uid() = user_id);
drop policy if exists "notif: milik sendiri hapus" on public.notifications; create policy "notif: milik sendiri hapus" on public.notifications for delete using (auth.uid() = user_id);
drop policy if exists "info: baca" on public.announcements; create policy "info: baca" on public.announcements for select using (active or public.is_admin());
drop policy if exists "info: admin tulis" on public.announcements; create policy "info: admin tulis" on public.announcements for all using (public.is_admin()) with check (public.is_admin());
drop policy if exists "config: baca" on public.app_config; create policy "config: baca" on public.app_config for select using (true);
drop policy if exists "config: admin tulis" on public.app_config; create policy "config: admin tulis" on public.app_config for all using (public.is_admin()) with check (public.is_admin());
insert into public.app_config(key, value) values
  ('ads_enabled', 'false'), ('admob_testing', 'true'),
  ('admob_banner', '"ca-app-pub-3940256099942544/6300978111"'),
  ('free_download_limit', '3'), ('premium_download_limit', '30'), ('premium_url', '""')
on conflict (key) do nothing;

-- Trigger pembuat notifikasi (balasan, suka, follow, balasan forum)
create or replace function public.notify_reply() returns trigger language plpgsql security definer set search_path = public as $$
declare pu uuid; un text;
begin
  if new.parent_id is not null then
    select user_id into pu from comments where id = new.parent_id;
    if pu is not null and pu <> new.user_id then
      select username into un from profiles where id = new.user_id;
      insert into notifications(user_id,type,title,body,link) values (pu,'reply', un || ' membalas komentar Anda', left(new.body,120),
        case when new.ep > 0 then '#/watch/' || new.anime_id || '/' || new.ep else '#/anime/' || new.anime_id end);
    end if;
  end if; return new;
end $$;
drop trigger if exists notify_reply_trg on public.comments;
create trigger notify_reply_trg after insert on public.comments for each row execute function public.notify_reply();

create or replace function public.notify_like() returns trigger language plpgsql security definer set search_path = public as $$
declare au uuid; an int; e int; un text;
begin
  if new.value = 1 then
    select user_id, anime_id, ep into au, an, e from comments where id = new.comment_id;
    if au is not null and au <> new.user_id then
      select username into un from profiles where id = new.user_id;
      insert into notifications(user_id,type,title,link) values (au,'like', un || ' menyukai komentar Anda',
        case when e > 0 then '#/watch/' || an || '/' || e else '#/anime/' || an end);
    end if;
  end if; return new;
end $$;
drop trigger if exists notify_like_trg on public.comment_votes;
create trigger notify_like_trg after insert on public.comment_votes for each row execute function public.notify_like();

create or replace function public.notify_follow() returns trigger language plpgsql security definer set search_path = public as $$
declare un text;
begin
  select username into un from profiles where id = new.follower_id;
  insert into notifications(user_id,type,title,link) values (new.following_id,'follow', un || ' mulai mengikuti Anda', '#/user/' || new.follower_id);
  return new;
end $$;
drop trigger if exists notify_follow_trg on public.follows;
create trigger notify_follow_trg after insert on public.follows for each row execute function public.notify_follow();

create or replace function public.notify_post() returns trigger language plpgsql security definer set search_path = public as $$
declare tu uuid; un text;
begin
  select user_id into tu from threads where id = new.thread_id;
  if tu is not null and tu <> new.user_id then
    select username into un from profiles where id = new.user_id;
    insert into notifications(user_id,type,title,body,link) values (tu,'post', un || ' membalas diskusi Anda', left(new.body,120), '#/forum/' || new.thread_id);
  end if; return new;
end $$;
drop trigger if exists notify_post_trg on public.posts;
create trigger notify_post_trg after insert on public.posts for each row execute function public.notify_post();

-- ---------- STATISTIK PENONTON ----------
create table if not exists public.watch_events (
  id bigserial primary key, anime_id int not null, ep int not null,
  user_id uuid, created_at timestamptz not null default now()
);
create index if not exists watch_events_time on public.watch_events (created_at);
alter table public.watch_events enable row level security;
drop policy if exists "event: kirim" on public.watch_events; create policy "event: kirim" on public.watch_events for insert with check (user_id is null or user_id = auth.uid());
drop policy if exists "event: admin baca" on public.watch_events; create policy "event: admin baca" on public.watch_events for select using (public.is_admin());

-- ---------- KODE PREMIUM ----------
create table if not exists public.redeem_codes (
  code text primary key, days int not null check (days > 0),
  used_by uuid references public.profiles(id), used_at timestamptz,
  created_at timestamptz not null default now()
);
alter table public.redeem_codes enable row level security;
drop policy if exists "kode: admin" on public.redeem_codes; create policy "kode: admin" on public.redeem_codes for all using (public.is_admin()) with check (public.is_admin());

-- ---------- FUNGSI RPC ----------
create or replace function public.redeem_code(p_code text) returns timestamptz
language plpgsql security definer set search_path = public as $$
declare r redeem_codes; res timestamptz;
begin
  if auth.uid() is null then raise exception 'Masuk dulu'; end if;
  select * into r from redeem_codes where code = upper(trim(p_code)) and used_by is null for update;
  if not found then raise exception 'Kode tidak valid atau sudah dipakai'; end if;
  update redeem_codes set used_by = auth.uid(), used_at = now() where code = r.code;
  perform set_config('app.bypass', '1', true);
  update profiles set premium_until = greatest(coalesce(premium_until, now()), now()) + make_interval(days => r.days)
   where id = auth.uid() returning premium_until into res;
  return res;
end $$;

create or replace function public.top_watched(p_days int default 7, p_limit int default 20)
returns table(anime_id int, views bigint) language sql security definer set search_path = public as $$
  select anime_id, count(*) from watch_events where created_at > now() - make_interval(days => p_days)
  group by anime_id order by 2 desc limit p_limit $$;

create or replace function public.top_rated(p_limit int default 20)
returns table(anime_id int, avg_rating numeric, votes bigint) language sql security definer set search_path = public as $$
  select anime_id, round(avg(rating)::numeric, 2), count(*) from reviews group by anime_id order by 2 desc, 3 desc limit p_limit $$;

create or replace function public.profile_counts(uid uuid) returns json language sql security definer set search_path = public as $$
  select json_build_object('followers', (select count(*) from follows where following_id = uid), 'following', (select count(*) from follows where follower_id = uid)) $$;

create or replace function public.admin_stats() returns json language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'Khusus admin'; end if;
  return json_build_object(
    'users', (select count(*) from profiles), 'premium', (select count(*) from profiles where premium_until > now()),
    'banned', (select count(*) from profiles where banned),
    'comments', (select count(*) from comments), 'threads', (select count(*) from threads), 'reviews', (select count(*) from reviews),
    'open_reports', (select count(*) from reports where status = 'open'),
    'views_today', (select count(*) from watch_events where created_at > now() - interval '1 day'),
    'views_7d', (select count(*) from watch_events where created_at > now() - interval '7 days'),
    'views_total', (select count(*) from watch_events), 'streams', (select count(*) from streams));
end $$;

-- ---------- STORAGE (subtitle & foto profil) ----------
insert into storage.buckets (id, name, public) values ('subtitles','subtitles', true), ('avatars','avatars', true) on conflict (id) do nothing;
drop policy if exists "sub baca" on storage.objects; create policy "sub baca" on storage.objects for select using (bucket_id in ('subtitles','avatars'));
drop policy if exists "sub admin tulis" on storage.objects; create policy "sub admin tulis" on storage.objects for insert with check (bucket_id = 'subtitles' and public.is_admin());
drop policy if exists "sub admin ubah" on storage.objects; create policy "sub admin ubah" on storage.objects for update using (bucket_id = 'subtitles' and public.is_admin());
drop policy if exists "sub admin hapus" on storage.objects; create policy "sub admin hapus" on storage.objects for delete using (bucket_id = 'subtitles' and public.is_admin());
drop policy if exists "avatar tulis" on storage.objects; create policy "avatar tulis" on storage.objects for insert with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists "avatar ubah" on storage.objects; create policy "avatar ubah" on storage.objects for update using (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);

-- ---------- JADIKAN DIRI ANDA ADMIN (jalankan terpisah setelah mendaftar di aplikasi) ----------
-- update public.profiles set role = 'admin' where id = (select id from auth.users where email = 'EMAIL_ANDA@contoh.com');
