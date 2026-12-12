-- Run once in your Supabase project (SQL Editor > New query > Run).
-- Each account can read and write only its own row. The row holds the app's
-- records already encrypted on the device, so the database can't read them.
create table if not exists public.vaults (
  user_id uuid primary key default auth.uid() references auth.users (id) on delete cascade,
  data text not null check (length(data) < 5000000),
  rev bigint not null check (rev > 0)
);

alter table public.vaults enable row level security;

revoke all on public.vaults from anon, authenticated;
grant select, insert, update, delete on public.vaults to authenticated;

drop policy if exists "Own row only" on public.vaults;
create policy "Own row only" on public.vaults
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
