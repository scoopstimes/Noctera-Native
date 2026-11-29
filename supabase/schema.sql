-- LYYT’ZY Music — jalankan sekali di Supabase: SQL Editor → New query → tempel → Run.
--
-- Sebelum itu, di Authentication → Sign In / Providers → Email:
--   • Enable Email provider  = ON
--   • Confirm email          = OFF   (username dipetakan ke email palsu <username>@lyytzy.app, tidak ada email yang dikirim)

-- ===== Library per akun (favorit, riwayat, playlist, pencarian) =====
create table if not exists public.libraries (
  user_id    uuid primary key references auth.users (id) on delete cascade,
  data       jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);

alter table public.libraries enable row level security;

drop policy if exists "libraries_select_own" on public.libraries;
drop policy if exists "libraries_insert_own" on public.libraries;
drop policy if exists "libraries_update_own" on public.libraries;
drop policy if exists "libraries_delete_own" on public.libraries;

create policy "libraries_select_own" on public.libraries for select to authenticated using ((select auth.uid()) = user_id);
create policy "libraries_insert_own" on public.libraries for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "libraries_update_own" on public.libraries for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "libraries_delete_own" on public.libraries for delete to authenticated using ((select auth.uid()) = user_id);

-- ===== Foto profil (bucket privat, satu file per akun: <user_id>.jpg, maks. 1 MB) =====
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('avatars', 'avatars', false, 1048576, array['image/jpeg'])
on conflict (id) do update set file_size_limit = excluded.file_size_limit, allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "avatars_select_own" on storage.objects;
drop policy if exists "avatars_insert_own" on storage.objects;
drop policy if exists "avatars_update_own" on storage.objects;
drop policy if exists "avatars_delete_own" on storage.objects;

create policy "avatars_select_own" on storage.objects for select to authenticated
  using (bucket_id = 'avatars' and name = (select auth.uid())::text || '.jpg');
create policy "avatars_insert_own" on storage.objects for insert to authenticated
  with check (bucket_id = 'avatars' and name = (select auth.uid())::text || '.jpg');
create policy "avatars_update_own" on storage.objects for update to authenticated
  using (bucket_id = 'avatars' and name = (select auth.uid())::text || '.jpg')
  with check (bucket_id = 'avatars' and name = (select auth.uid())::text || '.jpg');
create policy "avatars_delete_own" on storage.objects for delete to authenticated
  using (bucket_id = 'avatars' and name = (select auth.uid())::text || '.jpg');
