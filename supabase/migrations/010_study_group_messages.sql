-- DBU Connect Migration 010: Telegram-Style Study Group Discussion (Replies, @mentions & Pinned Messages)
-- Run this in the Supabase SQL Editor after migrations 001–009.

-- ─────────────────────────────────────────────────────────────────────────────
-- Study group messages table
-- ─────────────────────────────────────────────────────────────────────────────

create table if not exists public.study_group_messages (
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references public.study_groups(id) on delete cascade,
    sender_id uuid not null references public.profiles(id) on delete cascade,
    text text not null check (length(trim(text)) > 0),
    reply_to_id uuid references public.study_group_messages(id) on delete set null,
    mentioned_usernames text[] not null default '{}',
    is_pinned boolean not null default false,
    "timestamp" bigint not null default ((extract(epoch from now()) * 1000)::bigint),
    created_at timestamptz not null default now()
);

create index if not exists study_group_messages_group_time_idx
    on public.study_group_messages(group_id, "timestamp" asc);

create index if not exists study_group_messages_pinned_idx
    on public.study_group_messages(group_id, is_pinned)
    where is_pinned = true;

-- ─────────────────────────────────────────────────────────────────────────────
-- Expand notification types for STUDY_GROUP_MENTION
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
                'CALL_REJECTED',
                'STUDY_GROUP_INVITE',
                'STUDY_GROUP_MENTION'
            )
        );
end $$;

-- ─────────────────────────────────────────────────────────────────────────────
-- Row Level Security
-- ─────────────────────────────────────────────────────────────────────────────

alter table public.study_group_messages enable row level security;

drop policy if exists "Group members can view study group messages" on public.study_group_messages;
create policy "Group members can view study group messages"
on public.study_group_messages
for select
to authenticated
using (
    exists (
        select 1 from public.study_groups sg
        where sg.id = group_id and sg.creator_id = auth.uid()
    )
    or exists (
        select 1 from public.study_group_members sgm
        where sgm.group_id = group_id and sgm.user_id = auth.uid()
    )
);

drop policy if exists "Group members can send study group messages" on public.study_group_messages;
create policy "Group members can send study group messages"
on public.study_group_messages
for insert
to authenticated
with check (
    sender_id = auth.uid()
    and (
        exists (
            select 1 from public.study_groups sg
            where sg.id = group_id and sg.creator_id = auth.uid()
        )
        or exists (
            select 1 from public.study_group_members sgm
            where sgm.group_id = group_id and sgm.user_id = auth.uid()
        )
    )
);

-- ─────────────────────────────────────────────────────────────────────────────
-- RPCs
-- ─────────────────────────────────────────────────────────────────────────────

create or replace function public.get_study_group_messages(target_group_id uuid)
returns table (
    id uuid,
    group_id uuid,
    sender_id uuid,
    sender_name text,
    sender_username text,
    sender_photo_url text,
    sender_is_owner boolean,
    text text,
    reply_to_id uuid,
    reply_to_sender_name text,
    reply_to_text text,
    mentioned_usernames text[],
    is_pinned boolean,
    "timestamp" bigint
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    owner_id uuid;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    select sg.creator_id into owner_id
    from public.study_groups sg
    where sg.id = target_group_id;

    if owner_id is null then
        raise exception 'Study group not found';
    end if;

    if owner_id <> current_user_id and not exists (
        select 1 from public.study_group_members m
        where m.group_id = target_group_id and m.user_id = current_user_id
    ) then
        raise exception 'Join this study group to view its discussion';
    end if;

    return query
    select
        msg.id,
        msg.group_id,
        msg.sender_id,
        p.name as sender_name,
        coalesce(p.username, '') as sender_username,
        coalesce(p.photos[1], '') as sender_photo_url,
        (msg.sender_id = owner_id) as sender_is_owner,
        msg.text,
        msg.reply_to_id,
        coalesce(rp.name, '') as reply_to_sender_name,
        coalesce(rm.text, '') as reply_to_text,
        msg.mentioned_usernames,
        msg.is_pinned,
        msg."timestamp"
    from public.study_group_messages msg
    join public.profiles p on p.id = msg.sender_id
    left join public.study_group_messages rm on rm.id = msg.reply_to_id
    left join public.profiles rp on rp.id = rm.sender_id
    where msg.group_id = target_group_id
    order by msg."timestamp" asc, msg.created_at asc
    limit 250;
end;
$$;

create or replace function public.send_study_group_message(
    target_group_id uuid,
    message_text text,
    reply_to_message_id uuid default null,
    mentioned_handles text[] default '{}'
)
returns table (
    id uuid,
    group_id uuid,
    sender_id uuid,
    sender_name text,
    sender_username text,
    sender_photo_url text,
    sender_is_owner boolean,
    text text,
    reply_to_id uuid,
    reply_to_sender_name text,
    reply_to_text text,
    mentioned_usernames text[],
    is_pinned boolean,
    "timestamp" bigint
)
language plpgsql
security definer
set search_path = public
as $$
#variable_conflict use_column
declare
    current_user_id uuid := auth.uid();
    owner_id uuid;
    group_title text;
    sender_name text;
    sender_photo text;
    cleaned_text text := trim(coalesce(message_text, ''));
    normalized_handles text[] := coalesce(
        (select array_agg(distinct lower(ltrim(trim(h), '@')))
         from unnest(coalesce(mentioned_handles, '{}')) as h
         where length(trim(h)) > 0),
        '{}'
    );
    created_id uuid;
    now_ms bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    if cleaned_text = '' then
        raise exception 'Message cannot be empty';
    end if;

    select sg.creator_id, sg.title into owner_id, group_title
    from public.study_groups sg
    where sg.id = target_group_id;

    if owner_id is null then
        raise exception 'Study group not found';
    end if;

    if owner_id <> current_user_id and not exists (
        select 1 from public.study_group_members m
        where m.group_id = target_group_id and m.user_id = current_user_id
    ) then
        raise exception 'Join this study group to send messages';
    end if;

    insert into public.study_group_messages (
        group_id,
        sender_id,
        text,
        reply_to_id,
        mentioned_usernames,
        "timestamp"
    )
    values (
        target_group_id,
        current_user_id,
        cleaned_text,
        reply_to_message_id,
        normalized_handles,
        now_ms
    )
    returning study_group_messages.id into created_id;

    if array_length(normalized_handles, 1) > 0 then
        select p.name, coalesce(p.photos[1], '')
          into sender_name, sender_photo
        from public.profiles p
        where p.id = current_user_id;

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
        select distinct
            p.id,
            'STUDY_GROUP_MENTION',
            coalesce(group_title, 'Study Group') || ' Mention',
            coalesce(sender_name, 'A classmate') || ' mentioned you: "' || left(cleaned_text, 100) || '"',
            current_user_id,
            coalesce(sender_name, 'DBU Student'),
            coalesce(sender_photo, ''),
            target_group_id::text
        from public.profiles p
        join public.study_group_members m
          on m.user_id = p.id
         and m.group_id = target_group_id
        where p.id <> current_user_id
          and lower(coalesce(p.username, '')) = any(normalized_handles);
    end if;

    return query
    select *
    from public.get_study_group_messages(target_group_id) gm
    where gm.id = created_id;
end;
$$;

create or replace function public.pin_study_group_message(
    target_group_id uuid,
    target_message_id uuid,
    pinned boolean default true
)
returns table (
    id uuid,
    group_id uuid,
    sender_id uuid,
    sender_name text,
    sender_username text,
    sender_photo_url text,
    sender_is_owner boolean,
    text text,
    reply_to_id uuid,
    reply_to_sender_name text,
    reply_to_text text,
    mentioned_usernames text[],
    is_pinned boolean,
    "timestamp" bigint
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    owner_id uuid;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    select sg.creator_id into owner_id
    from public.study_groups sg
    where sg.id = target_group_id;

    if owner_id is null then
        raise exception 'Study group not found';
    end if;

    if owner_id <> current_user_id then
        raise exception 'Only the group owner can pin or unpin messages';
    end if;

    if pinned then
        update public.study_group_messages msg
        set is_pinned = false
        where msg.group_id = target_group_id
          and msg.is_pinned = true;
    end if;

    update public.study_group_messages msg
    set is_pinned = pinned
    where msg.id = target_message_id
      and msg.group_id = target_group_id;

    return query
    select *
    from public.get_study_group_messages(target_group_id) gm
    where gm.id = target_message_id;
end;
$$;

grant execute on function public.get_study_group_messages(uuid) to authenticated;
grant execute on function public.send_study_group_message(uuid, text, uuid, text[]) to authenticated;
grant execute on function public.pin_study_group_message(uuid, uuid, boolean) to authenticated;
