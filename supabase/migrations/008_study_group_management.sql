-- DBU Connect Migration 008: Study Group Management (Owner Controls, Invite-Only & Member Roster)
-- Run this in the Supabase SQL Editor after migrations 001–007.

-- ─────────────────────────────────────────────────────────────────────────────
-- Add invite-only visibility toggle to study_groups
-- ─────────────────────────────────────────────────────────────────────────────

alter table public.study_groups
    add column if not exists is_invite_only boolean not null default false;

-- ─────────────────────────────────────────────────────────────────────────────
-- Update listing, create, join & leave RPCs to include is_invite_only
-- ─────────────────────────────────────────────────────────────────────────────

drop function if exists public.create_study_group(text, text, text, text, text, text, integer);
drop function if exists public.join_study_group(uuid);
drop function if exists public.leave_study_group(uuid);
drop function if exists public.get_study_groups_for_current_user();

create or replace function public.get_study_groups_for_current_user()
returns table (
    id uuid,
    title text,
    course_code text,
    department text,
    description text,
    meeting_time text,
    location text,
    creator_id uuid,
    member_count integer,
    max_members integer,
    is_joined boolean,
    is_invite_only boolean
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
        sub.id,
        sub.title,
        sub.course_code,
        sub.department,
        sub.description,
        sub.meeting_time,
        sub.location,
        sub.creator_id,
        sub.member_count,
        sub.max_members,
        sub.is_joined,
        sub.is_invite_only
    from (
        select
            sg.id,
            sg.title,
            sg.course_code,
            sg.department,
            sg.description,
            sg.meeting_time,
            sg.location,
            sg.creator_id,
            count(all_members.user_id)::integer as member_count,
            sg.max_members,
            exists (
                select 1
                from public.study_group_members my_membership
                where my_membership.group_id = sg.id
                  and my_membership.user_id = current_user_id
            ) as is_joined,
            sg.is_invite_only,
            sg.created_at
        from public.study_groups sg
        left join public.study_group_members all_members
          on all_members.group_id = sg.id
        where not sg.is_invite_only
           or sg.creator_id = current_user_id
           or exists (
               select 1
               from public.study_group_members m
               where m.group_id = sg.id
                 and m.user_id = current_user_id
           )
        group by sg.id
    ) sub
    order by (sub.creator_id = current_user_id) desc, sub.is_joined desc, sub.created_at desc;
end;
$$;

create or replace function public.create_study_group(
    group_title text,
    group_course_code text,
    group_department text,
    group_description text,
    group_meeting_time text,
    group_location text,
    group_max_members integer default 8,
    group_is_invite_only boolean default false
)
returns table (
    id uuid,
    title text,
    course_code text,
    department text,
    description text,
    meeting_time text,
    location text,
    creator_id uuid,
    member_count integer,
    max_members integer,
    is_joined boolean,
    is_invite_only boolean
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    created_id uuid;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    insert into public.study_groups (
        title,
        course_code,
        department,
        description,
        meeting_time,
        location,
        creator_id,
        member_count,
        max_members,
        is_invite_only
    )
    values (
        trim(group_title),
        upper(trim(group_course_code)),
        trim(group_department),
        coalesce(trim(group_description), ''),
        trim(group_meeting_time),
        trim(group_location),
        current_user_id,
        1,
        greatest(2, least(coalesce(group_max_members, 8), 100)),
        coalesce(group_is_invite_only, false)
    )
    returning study_groups.id into created_id;

    insert into public.study_group_members (group_id, user_id)
    values (created_id, current_user_id)
    on conflict do nothing;

    return query
    select *
    from public.get_study_groups_for_current_user() g
    where g.id = created_id;
end;
$$;

create or replace function public.join_study_group(target_group_id uuid)
returns table (
    id uuid,
    title text,
    course_code text,
    department text,
    description text,
    meeting_time text,
    location text,
    creator_id uuid,
    member_count integer,
    max_members integer,
    is_joined boolean,
    is_invite_only boolean
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    current_members integer;
    group_limit integer;
    group_private boolean;
    already_member boolean;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    select sg.max_members, sg.is_invite_only into group_limit, group_private
    from public.study_groups sg
    where sg.id = target_group_id
    for update;

    if group_limit is null then
        raise exception 'Study group not found';
    end if;

    select exists (
        select 1
        from public.study_group_members m
        where m.group_id = target_group_id
          and m.user_id = current_user_id
    ) into already_member;

    if not already_member then
        if group_private then
            raise exception 'This study group is invite-only';
        end if;

        select count(*)::integer into current_members
        from public.study_group_members m
        where m.group_id = target_group_id;

        if current_members >= group_limit then
            raise exception 'This study group is already full';
        end if;

        insert into public.study_group_members (group_id, user_id)
        values (target_group_id, current_user_id)
        on conflict do nothing;
    end if;

    update public.study_groups sg
    set member_count = (
        select count(*)::integer
        from public.study_group_members m
        where m.group_id = target_group_id
    )
    where sg.id = target_group_id;

    return query
    select *
    from public.get_study_groups_for_current_user() g
    where g.id = target_group_id;
end;
$$;

create or replace function public.leave_study_group(target_group_id uuid)
returns table (
    id uuid,
    title text,
    course_code text,
    department text,
    description text,
    meeting_time text,
    location text,
    creator_id uuid,
    member_count integer,
    max_members integer,
    is_joined boolean,
    is_invite_only boolean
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

    if owner_id = current_user_id then
        raise exception 'Transfer ownership or delete the group before leaving';
    end if;

    delete from public.study_group_members m
    where m.group_id = target_group_id
      and m.user_id = current_user_id;

    update public.study_groups sg
    set member_count = (
        select count(*)::integer
        from public.study_group_members m
        where m.group_id = target_group_id
    )
    where sg.id = target_group_id;

    return query
    select *
    from public.get_study_groups_for_current_user() g
    where g.id = target_group_id;
end;
$$;

-- ─────────────────────────────────────────────────────────────────────────────
-- Group member roster & owner management RPCs
-- ─────────────────────────────────────────────────────────────────────────────

create or replace function public.get_study_group_members(target_group_id uuid)
returns table (
    user_id uuid,
    name text,
    username text,
    department text,
    year integer,
    photo_url text,
    is_owner boolean,
    joined_at bigint
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    owner_id uuid;
    is_private boolean;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    select sg.creator_id, sg.is_invite_only into owner_id, is_private
    from public.study_groups sg
    where sg.id = target_group_id;

    if owner_id is null then
        raise exception 'Study group not found';
    end if;

    if is_private and owner_id <> current_user_id and not exists (
        select 1 from public.study_group_members m
        where m.group_id = target_group_id and m.user_id = current_user_id
    ) then
        raise exception 'You do not have access to this group';
    end if;

    return query
    select
        p.id as user_id,
        p.name,
        p.username,
        p.department,
        p.year,
        coalesce(p.photos[1], '') as photo_url,
        (p.id = owner_id) as is_owner,
        (extract(epoch from m.joined_at) * 1000)::bigint as joined_at
    from public.study_group_members m
    join public.profiles p on p.id = m.user_id
    where m.group_id = target_group_id
    order by (p.id = owner_id) desc, m.joined_at asc;
end;
$$;

create or replace function public.update_study_group(
    target_group_id uuid,
    group_title text,
    group_course_code text,
    group_department text,
    group_description text,
    group_meeting_time text,
    group_location text,
    group_max_members integer,
    group_is_invite_only boolean default false
)
returns table (
    id uuid,
    title text,
    course_code text,
    department text,
    description text,
    meeting_time text,
    location text,
    creator_id uuid,
    member_count integer,
    max_members integer,
    is_joined boolean,
    is_invite_only boolean
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    owner_id uuid;
    current_members integer;
    clamped_max integer;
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
        raise exception 'Only the group owner can edit this group';
    end if;

    select count(*)::integer into current_members
    from public.study_group_members m
    where m.group_id = target_group_id;

    clamped_max := greatest(2, least(coalesce(group_max_members, 8), 100));
    if clamped_max < current_members then
        raise exception 'Member limit cannot be less than current member count (%)', current_members;
    end if;

    update public.study_groups
    set
        title = trim(group_title),
        course_code = upper(trim(group_course_code)),
        department = trim(group_department),
        description = coalesce(trim(group_description), ''),
        meeting_time = trim(group_meeting_time),
        location = trim(group_location),
        max_members = clamped_max,
        is_invite_only = coalesce(group_is_invite_only, false)
    where public.study_groups.id = target_group_id;

    return query
    select *
    from public.get_study_groups_for_current_user() g
    where g.id = target_group_id;
end;
$$;

create or replace function public.remove_study_group_member(
    target_group_id uuid,
    target_user_id uuid
)
returns void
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
        raise exception 'Only the group owner can remove members';
    end if;

    if target_user_id = owner_id then
        raise exception 'Owner cannot be removed from their own group';
    end if;

    delete from public.study_group_members m
    where m.group_id = target_group_id
      and m.user_id = target_user_id;

    update public.study_groups sg
    set member_count = (
        select count(*)::integer
        from public.study_group_members m
        where m.group_id = target_group_id
    )
    where sg.id = target_group_id;
end;
$$;

create or replace function public.transfer_study_group_ownership(
    target_group_id uuid,
    new_owner_id uuid
)
returns table (
    id uuid,
    title text,
    course_code text,
    department text,
    description text,
    meeting_time text,
    location text,
    creator_id uuid,
    member_count integer,
    max_members integer,
    is_joined boolean,
    is_invite_only boolean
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
        raise exception 'Only the current owner can transfer ownership';
    end if;

    if not exists (
        select 1 from public.study_group_members m
        where m.group_id = target_group_id and m.user_id = new_owner_id
    ) then
        raise exception 'Selected student must already be a member of this group';
    end if;

    update public.study_groups sg
    set creator_id = new_owner_id
    where sg.id = target_group_id;

    return query
    select *
    from public.get_study_groups_for_current_user() g
    where g.id = target_group_id;
end;
$$;

create or replace function public.delete_study_group(target_group_id uuid)
returns void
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
        raise exception 'Only the group owner can delete this group';
    end if;

    delete from public.study_groups sg
    where sg.id = target_group_id;
end;
$$;

grant execute on function public.get_study_groups_for_current_user() to authenticated;
grant execute on function public.create_study_group(text, text, text, text, text, text, integer, boolean) to authenticated;
grant execute on function public.join_study_group(uuid) to authenticated;
grant execute on function public.leave_study_group(uuid) to authenticated;
grant execute on function public.get_study_group_members(uuid) to authenticated;
grant execute on function public.update_study_group(uuid, text, text, text, text, text, text, integer, boolean) to authenticated;
grant execute on function public.remove_study_group_member(uuid, uuid) to authenticated;
grant execute on function public.transfer_study_group_ownership(uuid, uuid) to authenticated;
grant execute on function public.delete_study_group(uuid) to authenticated;
