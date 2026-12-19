-- DBU Connect Migration 007: Unique @username handles & existing-user backfill
-- Run this in the Supabase SQL Editor after migrations 001–006.

-- ─────────────────────────────────────────────────────────────────────────────
-- Add username column, format check & unique case-insensitive index
-- ─────────────────────────────────────────────────────────────────────────────

alter table public.profiles
    add column if not exists username text not null default '';

alter table public.profiles
    drop constraint if exists profiles_username_format_check;

alter table public.profiles
    add constraint profiles_username_format_check
    check (
        username = ''
        or (
            length(username) between 3 and 24
            and username ~ '^[a-z][a-z0-9_]*$'
        )
    );

create unique index if not exists profiles_username_lower_unique
    on public.profiles (lower(username))
    where length(trim(username)) > 0;

-- ─────────────────────────────────────────────────────────────────────────────
-- Automatic collision-free backfill for existing users without a username
-- ─────────────────────────────────────────────────────────────────────────────

do $$
declare
    rec record;
    raw_source text;
    cleaned text;
    base_handle text;
    candidate text;
    suffix_counter integer;
begin
    for rec in
        select p.id, p.name, p.email
        from public.profiles p
        where coalesce(trim(p.username), '') = ''
        order by p.created_at asc, p.id asc
    loop
        raw_source := coalesce(
            nullif(trim(rec.name), ''),
            nullif(split_part(coalesce(rec.email, ''), '@', 1), ''),
            'dbu_student'
        );

        cleaned := regexp_replace(lower(raw_source), '[^a-z0-9_]+', '_', 'g');
        cleaned := regexp_replace(cleaned, '_+', '_', 'g');
        cleaned := trim(both '_' from cleaned);

        if cleaned = '' or cleaned !~ '^[a-z]' then
            cleaned := 'u_' || cleaned;
        end if;
        while length(cleaned) < 3 loop
            cleaned := cleaned || '0';
        end loop;

        base_handle := left(cleaned, 18);
        candidate := base_handle;

        if exists (
            select 1 from public.profiles existing
            where lower(existing.username) = lower(candidate)
              and existing.id <> rec.id
        ) then
            candidate := left(base_handle, 19) || '_' || substr(replace(rec.id::text, '-', ''), 1, 4);
        end if;

        suffix_counter := 1;
        while exists (
            select 1 from public.profiles existing
            where lower(existing.username) = lower(candidate)
              and existing.id <> rec.id
        ) loop
            candidate := left(base_handle, 19) || '_' || suffix_counter::text;
            suffix_counter := suffix_counter + 1;
        end loop;

        update public.profiles
        set username = candidate
        where id = rec.id;
    end loop;
end $$;

-- ─────────────────────────────────────────────────────────────────────────────
-- Username availability check RPC
-- ─────────────────────────────────────────────────────────────────────────────

create or replace function public.check_username_available(candidate text)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    normalized text := regexp_replace(lower(trim(coalesce(candidate, ''))), '^@+', '');
begin
    if length(normalized) < 3 or length(normalized) > 24 then
        return false;
    end if;

    if normalized !~ '^[a-z][a-z0-9_]*$' then
        return false;
    end if;

    return not exists (
        select 1
        from public.profiles p
        where lower(p.username) = normalized
          and (current_user_id is null or p.id <> current_user_id)
    );
end;
$$;

grant execute on function public.check_username_available(text) to authenticated;

-- ─────────────────────────────────────────────────────────────────────────────
-- Include username in Discover, Blocked Users & Friend Request RPCs
-- ─────────────────────────────────────────────────────────────────────────────

drop function if exists public.get_discover_students_for_current_user();
create or replace function public.get_discover_students_for_current_user()
returns table (
    id uuid,
    user_id uuid,
    username text,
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
        p.username,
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

drop function if exists public.get_blocked_users_for_current_user();
create or replace function public.get_blocked_users_for_current_user()
returns table (
    id uuid,
    username text,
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
        p.username,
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

drop function if exists public.send_friend_request(uuid, text);
drop function if exists public.get_friend_requests_for_current_user();

create or replace function public.get_friend_requests_for_current_user()
returns table (
    id uuid,
    sender_id uuid,
    receiver_id uuid,
    other_user_id uuid,
    other_user_name text,
    other_user_username text,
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
        other_profile.username as other_user_username,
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
    other_user_username text,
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
            p.username as other_user_username,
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

grant execute on function public.get_discover_students_for_current_user() to authenticated;
grant execute on function public.get_blocked_users_for_current_user() to authenticated;
grant execute on function public.get_friend_requests_for_current_user() to authenticated;
grant execute on function public.send_friend_request(uuid, text) to authenticated;
