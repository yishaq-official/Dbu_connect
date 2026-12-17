-- DBU Connect Migration 005: Profile Privacy Enforcement, Blocked Users RPCs & Support Feedback
-- Run this in the Supabase SQL Editor after migrations 001–004.

-- ─────────────────────────────────────────────────────────────────────────────
-- Support Feedback Table
-- ─────────────────────────────────────────────────────────────────────────────

create table if not exists public.support_feedback (
    id uuid primary key default gen_random_uuid(),
    user_id uuid references public.profiles(id) on delete set null,
    category text not null check (category in ('Bug Report', 'Feature Idea', 'Safety Concern', 'Other')),
    message text not null check (length(trim(message)) > 0),
    app_version text not null default '1.0.0',
    created_at timestamptz not null default now()
);

create index if not exists support_feedback_user_idx on public.support_feedback(user_id, created_at desc);

alter table public.support_feedback enable row level security;

drop policy if exists "Users can insert own support feedback" on public.support_feedback;
create policy "Users can insert own support feedback"
on public.support_feedback
for insert
to authenticated
with check (auth.uid() = user_id);

drop policy if exists "Users can view own support feedback" on public.support_feedback;
create policy "Users can view own support feedback"
on public.support_feedback
for select
to authenticated
using (auth.uid() = user_id);

-- ─────────────────────────────────────────────────────────────────────────────
-- Blocked Users List & Unblock RPCs
-- ─────────────────────────────────────────────────────────────────────────────

create or replace function public.get_blocked_users_for_current_user()
returns table (
    id uuid,
    name text,
    department text,
    year integer,
    photo_url text,
    blocked_at bigint
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    return query
    select
        p.id,
        p.name,
        p.department,
        p.year,
        coalesce(p.photos[1], '') as photo_url,
        (extract(epoch from b.created_at) * 1000)::bigint as blocked_at
    from public.blocks b
    join public.profiles p on p.id = b.blocked_id
    where b.blocker_id = current_user_id
    order by b.created_at desc;
end;
$$;

create or replace function public.unblock_user(target_user_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    delete from public.blocks b
    where b.blocker_id = current_user_id
      and b.blocked_id = target_user_id;
end;
$$;

grant execute on function public.get_blocked_users_for_current_user() to authenticated;
grant execute on function public.unblock_user(uuid) to authenticated;

-- ─────────────────────────────────────────────────────────────────────────────
-- Respect show_department and show_year in Discover RPC
-- ─────────────────────────────────────────────────────────────────────────────

create or replace function public.get_discover_students_for_current_user()
returns table (
    id uuid,
    user_id uuid,
    photo_url text,
    photos text[],
    name text,
    age integer,
    department text,
    year integer,
    interests text[],
    bio text,
    intent text,
    connection_status text,
    pending_request_id text
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    return query
    select
        p.id,
        p.id as user_id,
        coalesce(p.photos[1], '') as photo_url,
        p.photos,
        p.name,
        p.age,
        case
            when coalesce(ps.show_department, true) then p.department
            else ''
        end as department,
        case
            when coalesce(ps.show_year, true) then p.year
            else 0
        end as year,
        p.interests,
        p.bio,
        p.intent,
        case
            when exists (
                select 1
                from public.matches m
                where (m.user_a_id = current_user_id and m.user_b_id = p.id)
                   or (m.user_b_id = current_user_id and m.user_a_id = p.id)
            ) then 'CONNECTED'
            when exists (
                select 1
                from public.friend_requests fr_sent
                where fr_sent.sender_id = current_user_id
                  and fr_sent.receiver_id = p.id
                  and fr_sent.status = 'PENDING'
            ) then 'REQUEST_SENT'
            when exists (
                select 1
                from public.friend_requests fr_recv
                where fr_recv.sender_id = p.id
                  and fr_recv.receiver_id = current_user_id
                  and fr_recv.status = 'PENDING'
            ) then 'REQUEST_RECEIVED'
            else 'NONE'
        end as connection_status,
        (
            select fr_any.id::text
            from public.friend_requests fr_any
            where fr_any.status = 'PENDING'
              and (
                  (fr_any.sender_id = current_user_id and fr_any.receiver_id = p.id)
                  or (fr_any.sender_id = p.id and fr_any.receiver_id = current_user_id)
              )
            limit 1
        ) as pending_request_id
    from public.profiles p
    left join public.privacy_settings ps on ps.user_id = p.id
    where p.id <> current_user_id
      and p.is_profile_complete = true
      and not coalesce(ps.hide_profile, false)
      and not public.users_are_blocked(current_user_id, p.id)
    order by p.updated_at desc;
end;
$$;
