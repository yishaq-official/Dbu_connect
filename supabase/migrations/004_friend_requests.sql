-- DBU Connect Migration 004: Friend / Connection Requests & Persistent Discover RPCs
-- Run this in the Supabase SQL Editor after migrations 001, 002, and 003.

-- ─────────────────────────────────────────────────────────────────────────────
-- Friend requests table
-- ─────────────────────────────────────────────────────────────────────────────

create table if not exists public.friend_requests (
    id uuid primary key default gen_random_uuid(),
    sender_id uuid not null references public.profiles(id) on delete cascade,
    receiver_id uuid not null references public.profiles(id) on delete cascade,
    note text not null default '',
    status text not null default 'PENDING' check (status in ('PENDING', 'ACCEPTED', 'DECLINED')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check (sender_id <> receiver_id)
);

create unique index if not exists friend_requests_sender_receiver_idx
    on public.friend_requests(sender_id, receiver_id);

create index if not exists friend_requests_receiver_status_idx
    on public.friend_requests(receiver_id, status, created_at desc);

create index if not exists friend_requests_sender_status_idx
    on public.friend_requests(sender_id, status, created_at desc);

drop trigger if exists friend_requests_set_updated_at on public.friend_requests;
create trigger friend_requests_set_updated_at
before update on public.friend_requests
for each row execute function public.set_updated_at();

-- ─────────────────────────────────────────────────────────────────────────────
-- Expand notification types for Friend Requests & Acceptances
-- ─────────────────────────────────────────────────────────────────────────────

do $$
declare
    constraint_name text;
begin
    for constraint_name in
        select c.conname
        from pg_constraint c
        join pg_class t on t.oid = c.conrelid
        join pg_namespace n on n.oid = t.relnamespace
        where n.nspname = 'public'
          and t.relname = 'notifications'
          and c.contype = 'c'
          and pg_get_constraintdef(c.oid) ilike '%type%'
    loop
        execute format('alter table public.notifications drop constraint if exists %I', constraint_name);
    end loop;

    alter table public.notifications
        add constraint notifications_type_check
        check (
            type in (
                'MUTUAL_LIKE',
                'NEW_MESSAGE',
                'PROFILE_LIKED',
                'FRIEND_REQUEST',
                'REQUEST_ACCEPTED',
                'EVENT_REMINDER',
                'INCOMING_CALL',
                'CALL_ACCEPTED',
                'CALL_REJECTED'
            )
        );
end $$;

-- Remove legacy dating-style "It's a Match!" trigger so connection acceptance
-- triggers a single clean REQUEST_ACCEPTED notification instead.
drop trigger if exists matches_notify_match on public.matches;

-- ─────────────────────────────────────────────────────────────────────────────
-- Notification triggers for friend requests
-- ─────────────────────────────────────────────────────────────────────────────

create or replace function public.notify_friend_request_event()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    sender_name text;
    sender_photo text;
    receiver_name text;
    receiver_photo text;
    matched_id uuid;
    request_message text;
begin
    if (tg_op = 'INSERT' and new.status = 'PENDING')
       or (tg_op = 'UPDATE' and new.status = 'PENDING' and old.status <> 'PENDING') then
        select p.name, coalesce(p.photos[1], '')
          into sender_name, sender_photo
        from public.profiles p
        where p.id = new.sender_id;

        if length(trim(coalesce(new.note, ''))) > 0 then
            request_message := coalesce(sender_name, 'Someone') || ': "' || trim(new.note) || '"';
        else
            request_message := coalesce(sender_name, 'A student') || ' sent you a connection request.';
        end if;

        insert into public.notifications(
            user_id,
            type,
            title,
            message,
            from_user_id,
            from_user_name,
            from_user_photo,
            related_id
        )
        values (
            new.receiver_id,
            'FRIEND_REQUEST',
            'New Connection Request',
            request_message,
            new.sender_id,
            coalesce(sender_name, 'DBU Student'),
            coalesce(sender_photo, ''),
            new.id::text
        );
    elsif tg_op = 'UPDATE' and new.status = 'ACCEPTED' and old.status <> 'ACCEPTED' then
        select p.name, coalesce(p.photos[1], '')
          into receiver_name, receiver_photo
        from public.profiles p
        where p.id = new.receiver_id;

        select m.id into matched_id
        from public.matches m
        where least(m.user_a_id, m.user_b_id) = least(new.sender_id, new.receiver_id)
          and greatest(m.user_a_id, m.user_b_id) = greatest(new.sender_id, new.receiver_id)
        limit 1;

        insert into public.notifications(
            user_id,
            type,
            title,
            message,
            from_user_id,
            from_user_name,
            from_user_photo,
            related_id
        )
        values (
            new.sender_id,
            'REQUEST_ACCEPTED',
            'Connection Accepted',
            coalesce(receiver_name, 'Your classmate') || ' accepted your friend request — say hi!',
            new.receiver_id,
            coalesce(receiver_name, 'DBU Student'),
            coalesce(receiver_photo, ''),
            coalesce(matched_id::text, new.id::text)
        );
    end if;

    return new;
end;
$$;

drop trigger if exists friend_requests_notify on public.friend_requests;
create trigger friend_requests_notify
after insert or update on public.friend_requests
for each row execute function public.notify_friend_request_event();

-- ─────────────────────────────────────────────────────────────────────────────
-- Row Level Security
-- ─────────────────────────────────────────────────────────────────────────────

alter table public.friend_requests enable row level security;

drop policy if exists "Users can view own friend requests" on public.friend_requests;
create policy "Users can view own friend requests"
on public.friend_requests
for select
to authenticated
using (auth.uid() = sender_id or auth.uid() = receiver_id);

drop policy if exists "Users can send own friend requests" on public.friend_requests;
create policy "Users can send own friend requests"
on public.friend_requests
for insert
to authenticated
with check (auth.uid() = sender_id and sender_id <> receiver_id);

drop policy if exists "Users can update incoming friend requests" on public.friend_requests;
create policy "Users can update incoming friend requests"
on public.friend_requests
for update
to authenticated
using (auth.uid() = receiver_id or auth.uid() = sender_id)
with check (auth.uid() = receiver_id or auth.uid() = sender_id);

drop policy if exists "Senders can cancel own pending requests" on public.friend_requests;
create policy "Senders can cancel own pending requests"
on public.friend_requests
for delete
to authenticated
using (auth.uid() = sender_id);

-- ─────────────────────────────────────────────────────────────────────────────
-- RPC functions for persistent Discover & Friend Requests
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
        p.department,
        p.year,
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
    where p.id <> current_user_id
      and p.is_profile_complete = true
      and not coalesce((
          select ps.hide_profile
          from public.privacy_settings ps
          where ps.user_id = p.id
      ), false)
      and not public.users_are_blocked(current_user_id, p.id)
    order by p.updated_at desc;
end;
$$;

create or replace function public.get_friend_requests_for_current_user()
returns table (
    id uuid,
    sender_id uuid,
    receiver_id uuid,
    other_user_id uuid,
    other_user_name text,
    other_user_photo_url text,
    department text,
    year integer,
    note text,
    status text,
    is_incoming boolean,
    created_at bigint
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
        fr.id,
        fr.sender_id,
        fr.receiver_id,
        other_profile.id as other_user_id,
        other_profile.name as other_user_name,
        coalesce(other_profile.photos[1], '') as other_user_photo_url,
        other_profile.department,
        other_profile.year,
        fr.note,
        fr.status,
        (fr.receiver_id = current_user_id) as is_incoming,
        (extract(epoch from fr.created_at) * 1000)::bigint as created_at
    from public.friend_requests fr
    join public.profiles other_profile
      on other_profile.id = case
          when fr.receiver_id = current_user_id then fr.sender_id
          else fr.receiver_id
      end
    where fr.status = 'PENDING'
      and (fr.receiver_id = current_user_id or fr.sender_id = current_user_id)
      and not public.users_are_blocked(current_user_id, other_profile.id)
    order by fr.created_at desc;
end;
$$;

create or replace function public.send_friend_request(
    target_user_id uuid,
    request_note text default ''
)
returns table (
    id uuid,
    sender_id uuid,
    receiver_id uuid,
    other_user_id uuid,
    other_user_name text,
    other_user_photo_url text,
    department text,
    year integer,
    note text,
    status text,
    is_incoming boolean,
    created_at bigint
)
language plpgsql
security definer
set search_path = public
as $$
#variable_conflict use_column
declare
    current_user_id uuid := auth.uid();
    upserted_id uuid;
    incoming_id uuid;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    if target_user_id = current_user_id then
        raise exception 'You cannot send a friend request to yourself';
    end if;

    if public.users_are_blocked(current_user_id, target_user_id) then
        raise exception 'Unable to send request';
    end if;

    if not exists (
        select 1
        from public.profiles p
        where p.id = target_user_id
          and p.is_profile_complete = true
    ) then
        raise exception 'Profile not found';
    end if;

    -- If target user already sent us a pending request, accept it cleanly.
    select fr.id into incoming_id
    from public.friend_requests fr
    where fr.sender_id = target_user_id
      and fr.receiver_id = current_user_id
      and fr.status = 'PENDING'
    limit 1;

    if incoming_id is not null then
        insert into public.matches(user_a_id, user_b_id, created_at, is_new)
        values (target_user_id, current_user_id, (extract(epoch from now()) * 1000)::bigint, true)
        on conflict do nothing;

        update public.friend_requests fr
        set status = 'ACCEPTED', updated_at = now()
        where fr.id = incoming_id;

        return query
        select
            fr.id,
            fr.sender_id,
            fr.receiver_id,
            p.id as other_user_id,
            p.name as other_user_name,
            coalesce(p.photos[1], '') as other_user_photo_url,
            p.department,
            p.year,
            fr.note,
            fr.status,
            true as is_incoming,
            (extract(epoch from fr.created_at) * 1000)::bigint as created_at
        from public.friend_requests fr
        join public.profiles p on p.id = fr.sender_id
        where fr.id = incoming_id;
        return;
    end if;

    insert into public.friend_requests(sender_id, receiver_id, note, status)
    values (current_user_id, target_user_id, trim(coalesce(request_note, '')), 'PENDING')
    on conflict (sender_id, receiver_id)
    do update set
        note = trim(coalesce(excluded.note, '')),
        status = 'PENDING',
        updated_at = now()
    returning friend_requests.id into upserted_id;

    return query
    select *
    from public.get_friend_requests_for_current_user() r
    where r.id = upserted_id;
end;
$$;

create or replace function public.cancel_friend_request(target_user_id uuid)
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

    delete from public.friend_requests fr
    where fr.sender_id = current_user_id
      and fr.receiver_id = target_user_id
      and fr.status = 'PENDING';
end;
$$;

create or replace function public.respond_friend_request(
    target_request_id uuid,
    accept_request boolean
)
returns table (
    id uuid,
    user_a_id uuid,
    user_b_id uuid,
    user_name text,
    user_photo_url text,
    created_at bigint,
    is_new boolean,
    last_message text,
    last_message_time bigint,
    unread_count integer,
    is_online boolean
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    req_sender_id uuid;
    matched_id uuid;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    select fr.sender_id into req_sender_id
    from public.friend_requests fr
    where fr.id = target_request_id
      and fr.receiver_id = current_user_id
      and fr.status = 'PENDING'
    for update;

    if req_sender_id is null then
        raise exception 'Friend request not found';
    end if;

    if accept_request then
        insert into public.matches(user_a_id, user_b_id, created_at, is_new)
        values (req_sender_id, current_user_id, (extract(epoch from now()) * 1000)::bigint, true)
        on conflict do nothing;

        update public.friend_requests fr
        set status = 'ACCEPTED', updated_at = now()
        where fr.id = target_request_id;

        select m.id into matched_id
        from public.matches m
        where least(m.user_a_id, m.user_b_id) = least(req_sender_id, current_user_id)
          and greatest(m.user_a_id, m.user_b_id) = greatest(req_sender_id, current_user_id)
        limit 1;

        return query
        select *
        from public.get_matches_for_current_user() existing_match
        where existing_match.id = matched_id;
    else
        update public.friend_requests fr
        set status = 'DECLINED', updated_at = now()
        where fr.id = target_request_id;
    end if;

    return;
end;
$$;

grant execute on function public.get_discover_students_for_current_user() to authenticated;
grant execute on function public.get_friend_requests_for_current_user() to authenticated;
grant execute on function public.send_friend_request(uuid, text) to authenticated;
grant execute on function public.cancel_friend_request(uuid) to authenticated;
grant execute on function public.respond_friend_request(uuid, boolean) to authenticated;
