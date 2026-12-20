-- DBU Connect Migration 009: Study Group Invitations (@username search, Friends picker & Notifications)
-- Run this in the Supabase SQL Editor after migrations 001–008.

-- ─────────────────────────────────────────────────────────────────────────────
-- Study group invites table
-- ─────────────────────────────────────────────────────────────────────────────

create table if not exists public.study_group_invites (
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references public.study_groups(id) on delete cascade,
    inviter_id uuid not null references public.profiles(id) on delete cascade,
    invitee_id uuid not null references public.profiles(id) on delete cascade,
    status text not null default 'PENDING' check (status in ('PENDING', 'ACCEPTED', 'DECLINED')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check (inviter_id <> invitee_id)
);

create unique index if not exists study_group_invites_group_invitee_idx
    on public.study_group_invites(group_id, invitee_id);

create index if not exists study_group_invites_invitee_status_idx
    on public.study_group_invites(invitee_id, status, created_at desc);

create index if not exists study_group_invites_group_status_idx
    on public.study_group_invites(group_id, status, created_at desc);

drop trigger if exists study_group_invites_set_updated_at on public.study_group_invites;
create trigger study_group_invites_set_updated_at
before update on public.study_group_invites
for each row execute function public.set_updated_at();

-- ─────────────────────────────────────────────────────────────────────────────
-- Expand notification types for STUDY_GROUP_INVITE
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
                'STUDY_GROUP_INVITE'
            )
        );
end $$;

-- ─────────────────────────────────────────────────────────────────────────────
-- Notification trigger for study group invites
-- ─────────────────────────────────────────────────────────────────────────────

create or replace function public.notify_study_group_invite_event()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    inviter_name text;
    inviter_photo text;
    group_title text;
    group_course text;
begin
    if (tg_op = 'INSERT' and new.status = 'PENDING')
       or (tg_op = 'UPDATE' and new.status = 'PENDING' and old.status <> 'PENDING') then
        select p.name, coalesce(p.photos[1], '')
          into inviter_name, inviter_photo
        from public.profiles p
        where p.id = new.inviter_id;

        select sg.title, sg.course_code
          into group_title, group_course
        from public.study_groups sg
        where sg.id = new.group_id;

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
            new.invitee_id,
            'STUDY_GROUP_INVITE',
            'Study Group Invite',
            coalesce(inviter_name, 'A classmate') || ' invited you to join ' ||
                coalesce(group_title, 'a study group') ||
                case when length(trim(coalesce(group_course, ''))) > 0 then ' (' || group_course || ')' else '' end,
            new.inviter_id,
            coalesce(inviter_name, 'DBU Student'),
            coalesce(inviter_photo, ''),
            new.id::text
        );
    end if;

    return new;
end;
$$;

drop trigger if exists study_group_invites_notify on public.study_group_invites;
create trigger study_group_invites_notify
after insert or update on public.study_group_invites
for each row execute function public.notify_study_group_invite_event();

-- ─────────────────────────────────────────────────────────────────────────────
-- Row Level Security
-- ─────────────────────────────────────────────────────────────────────────────

alter table public.study_group_invites enable row level security;

drop policy if exists "Users can view own study group invites" on public.study_group_invites;
create policy "Users can view own study group invites"
on public.study_group_invites
for select
to authenticated
using (auth.uid() = invitee_id or auth.uid() = inviter_id);

drop policy if exists "Members can create study group invites" on public.study_group_invites;
create policy "Members can create study group invites"
on public.study_group_invites
for insert
to authenticated
with check (auth.uid() = inviter_id and inviter_id <> invitee_id);

drop policy if exists "Invitees can respond to own study group invites" on public.study_group_invites;
create policy "Invitees can respond to own study group invites"
on public.study_group_invites
for update
to authenticated
using (auth.uid() = invitee_id or auth.uid() = inviter_id)
with check (auth.uid() = invitee_id or auth.uid() = inviter_id);

-- ─────────────────────────────────────────────────────────────────────────────
-- RPCs
-- ─────────────────────────────────────────────────────────────────────────────

create or replace function public.search_students_for_invite(
    query_text text default '',
    target_group_id uuid default null
)
returns table (
    user_id uuid,
    name text,
    username text,
    department text,
    year integer,
    photo_url text,
    is_friend boolean,
    is_already_member boolean,
    has_pending_invite boolean
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    cleaned text := lower(ltrim(trim(coalesce(query_text, '')), '@'));
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    return query
    select
        p.id as user_id,
        p.name,
        coalesce(p.username, '') as username,
        coalesce(p.department, '') as department,
        coalesce(p.year, 1) as year,
        coalesce(p.photos[1], '') as photo_url,
        exists (
            select 1
            from public.matches m
            where (m.user_a_id = current_user_id and m.user_b_id = p.id)
               or (m.user_b_id = current_user_id and m.user_a_id = p.id)
        ) as is_friend,
        (
            target_group_id is not null and exists (
                select 1
                from public.study_group_members sgm
                where sgm.group_id = target_group_id
                  and sgm.user_id = p.id
            )
        ) as is_already_member,
        (
            target_group_id is not null and exists (
                select 1
                from public.study_group_invites sgi
                where sgi.group_id = target_group_id
                  and sgi.invitee_id = p.id
                  and sgi.status = 'PENDING'
            )
        ) as has_pending_invite
    from public.profiles p
    where p.id <> current_user_id
      and (
          cleaned = ''
          or lower(coalesce(p.username, '')) like '%' || cleaned || '%'
          or lower(coalesce(p.name, '')) like '%' || cleaned || '%'
          or lower(coalesce(p.department, '')) like '%' || cleaned || '%'
      )
    order by
        is_friend desc,
        is_already_member asc,
        has_pending_invite asc,
        (case when cleaned <> '' and lower(coalesce(p.username, '')) like cleaned || '%' then 0 else 1 end) asc,
        p.name asc
    limit 40;
end;
$$;

create or replace function public.send_study_group_invite(
    target_group_id uuid,
    target_user_id uuid
)
returns table (
    id uuid,
    group_id uuid,
    group_title text,
    course_code text,
    department text,
    inviter_id uuid,
    inviter_name text,
    inviter_username text,
    inviter_photo_url text,
    status text,
    created_at bigint
)
language plpgsql
security definer
set search_path = public
as $$
#variable_conflict use_column
declare
    current_user_id uuid := auth.uid();
    owner_id uuid;
    is_member boolean;
    target_exists boolean;
    upserted_id uuid;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    if target_user_id = current_user_id then
        raise exception 'You cannot invite yourself';
    end if;

    select sg.creator_id into owner_id
    from public.study_groups sg
    where sg.id = target_group_id;

    if owner_id is null then
        raise exception 'Study group not found';
    end if;

    select exists (
        select 1
        from public.study_group_members m
        where m.group_id = target_group_id
          and m.user_id = current_user_id
    ) into is_member;

    if owner_id <> current_user_id and not is_member then
        raise exception 'Only group members can invite others';
    end if;

    select exists (
        select 1 from public.profiles p where p.id = target_user_id
    ) into target_exists;

    if not target_exists then
        raise exception 'Student not found';
    end if;

    if exists (
        select 1
        from public.study_group_members m
        where m.group_id = target_group_id
          and m.user_id = target_user_id
    ) then
        raise exception 'This student is already a member of the group';
    end if;

    insert into public.study_group_invites (group_id, inviter_id, invitee_id, status)
    values (target_group_id, current_user_id, target_user_id, 'PENDING')
    on conflict (group_id, invitee_id) do update
    set inviter_id = excluded.inviter_id,
        status = 'PENDING',
        updated_at = now()
    returning study_group_invites.id into upserted_id;

    return query
    select
        sgi.id,
        sgi.group_id,
        sg.title as group_title,
        sg.course_code,
        sg.department,
        sgi.inviter_id,
        p.name as inviter_name,
        coalesce(p.username, '') as inviter_username,
        coalesce(p.photos[1], '') as inviter_photo_url,
        sgi.status,
        (extract(epoch from sgi.created_at) * 1000)::bigint as created_at
    from public.study_group_invites sgi
    join public.study_groups sg on sg.id = sgi.group_id
    join public.profiles p on p.id = sgi.inviter_id
    where sgi.id = upserted_id;
end;
$$;

create or replace function public.get_my_study_group_invites()
returns table (
    id uuid,
    group_id uuid,
    group_title text,
    course_code text,
    department text,
    inviter_id uuid,
    inviter_name text,
    inviter_username text,
    inviter_photo_url text,
    status text,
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
        sgi.id,
        sgi.group_id,
        sg.title as group_title,
        sg.course_code,
        sg.department,
        sgi.inviter_id,
        p.name as inviter_name,
        coalesce(p.username, '') as inviter_username,
        coalesce(p.photos[1], '') as inviter_photo_url,
        sgi.status,
        (extract(epoch from sgi.created_at) * 1000)::bigint as created_at
    from public.study_group_invites sgi
    join public.study_groups sg on sg.id = sgi.group_id
    join public.profiles p on p.id = sgi.inviter_id
    where sgi.invitee_id = current_user_id
      and sgi.status = 'PENDING'
    order by sgi.created_at desc;
end;
$$;

create or replace function public.respond_study_group_invite(
    invite_id uuid,
    accept_invite boolean
)
returns table (
    id uuid,
    group_id uuid,
    group_title text,
    course_code text,
    department text,
    inviter_id uuid,
    inviter_name text,
    inviter_username text,
    inviter_photo_url text,
    status text,
    created_at bigint
)
language plpgsql
security definer
set search_path = public
as $$
#variable_conflict use_column
declare
    current_user_id uuid := auth.uid();
    inv record;
    current_members integer;
    group_limit integer;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    select sgi.*
      into inv
    from public.study_group_invites sgi
    where sgi.id = invite_id
    for update;

    if inv.id is null then
        raise exception 'Invite not found';
    end if;

    if inv.invitee_id <> current_user_id then
        raise exception 'You can only respond to your own invites';
    end if;

    if accept_invite then
        select sg.max_members into group_limit
        from public.study_groups sg
        where sg.id = inv.group_id
        for update;

        if group_limit is null then
            raise exception 'This study group no longer exists';
        end if;

        if not exists (
            select 1
            from public.study_group_members m
            where m.group_id = inv.group_id
              and m.user_id = current_user_id
        ) then
            select count(*)::integer into current_members
            from public.study_group_members m
            where m.group_id = inv.group_id;

            if current_members >= group_limit then
                raise exception 'This study group is already full';
            end if;

            insert into public.study_group_members (group_id, user_id)
            values (inv.group_id, current_user_id)
            on conflict do nothing;

            update public.study_groups sg
            set member_count = (
                select count(*)::integer
                from public.study_group_members m
                where m.group_id = inv.group_id
            )
            where sg.id = inv.group_id;
        end if;

        update public.study_group_invites sgi
        set status = 'ACCEPTED',
            updated_at = now()
        where sgi.id = invite_id;
    else
        update public.study_group_invites sgi
        set status = 'DECLINED',
            updated_at = now()
        where sgi.id = invite_id;
    end if;

    return query
    select
        sgi.id,
        sgi.group_id,
        sg.title as group_title,
        sg.course_code,
        sg.department,
        sgi.inviter_id,
        p.name as inviter_name,
        coalesce(p.username, '') as inviter_username,
        coalesce(p.photos[1], '') as inviter_photo_url,
        sgi.status,
        (extract(epoch from sgi.created_at) * 1000)::bigint as created_at
    from public.study_group_invites sgi
    join public.study_groups sg on sg.id = sgi.group_id
    join public.profiles p on p.id = sgi.inviter_id
    where sgi.id = invite_id;
end;
$$;

grant execute on function public.search_students_for_invite(text, uuid) to authenticated;
grant execute on function public.send_study_group_invite(uuid, uuid) to authenticated;
grant execute on function public.get_my_study_group_invites() to authenticated;
grant execute on function public.respond_study_group_invite(uuid, boolean) to authenticated;
