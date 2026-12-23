-- Daily reminders. Run once in your Supabase project (SQL Editor > New query > Run),
-- after supabase.sql and after deploying the daily-reminder Edge Function.
-- Before running, replace the two placeholders in the cron job at the bottom.
--
-- The table holds only what's needed to send a reminder: a time, a time zone, whether
-- to email, and the browser push addresses. Each account can see only its own row.
-- Records stay in the encrypted vaults table and are never read here.

create table if not exists public.reminders (
  user_id uuid primary key default auth.uid() references auth.users (id) on delete cascade,
  at_min int not null check (at_min between 0 and 1439),         -- minutes after midnight, local time
  tz text not null check (length(tz) between 1 and 64),          -- e.g. Asia/Kolkata
  email boolean not null default false,
  push jsonb not null default '[]' check (jsonb_typeof(push) = 'array' and jsonb_array_length(push) <= 5 and length(push::text) < 8000),
  last_sent date,                                                -- local date of the last reminder
  addr text                                                      -- the account's email, filled in below
);

alter table public.reminders enable row level security;

revoke all on public.reminders from anon, authenticated;
grant select, insert, update, delete on public.reminders to authenticated;
grant all on public.reminders to service_role;

drop policy if exists "Own row only" on public.reminders;
create policy "Own row only" on public.reminders
  for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

-- Email always goes to the account's own address, never one typed into the app.
create or replace function public.reminders_addr() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  new.addr := (select email from auth.users where id = new.user_id);
  return new;
end $$;
revoke all on function public.reminders_addr() from public, anon, authenticated;

drop trigger if exists reminders_addr on public.reminders;
create trigger reminders_addr before insert or update on public.reminders
  for each row execute function public.reminders_addr();

-- Run the function every 15 minutes. Replace YOUR-PROJECT-REF and YOUR-CRON-SECRET
-- (the CRON_SECRET you saved in Edge Functions > Secrets) before running.
create extension if not exists pg_cron;
create extension if not exists pg_net;

select cron.unschedule('daily-reminder') where exists (select 1 from cron.job where jobname = 'daily-reminder');
select cron.schedule('daily-reminder', '*/15 * * * *', $$
  select net.http_post(
    url := 'https://YOUR-PROJECT-REF.supabase.co/functions/v1/daily-reminder',
    headers := '{"Content-Type": "application/json", "x-cron-secret": "YOUR-CRON-SECRET"}'::jsonb,
    body := '{}'::jsonb
  );
$$);
