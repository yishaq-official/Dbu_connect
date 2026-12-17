-- DBU Connect Migration 003: Study Groups & Membership RPCs
-- Run this in the Supabase SQL Editor after migrations 001 and 002.

-- ─────────────────────────────────────────────────────────────────────────────
-- Study groups and memberships
-- ─────────────────────────────────────────────────────────────────────────────

create table if not exists public.study_groups (
    id uuid primary key default gen_random_uuid(),
    title text not null check (length(trim(title)) > 0),
    course_code text not null check (length(trim(course_code)) > 0),
    department text not null check (length(trim(department)) > 0),
    description text not null default '',
    meeting_time text not null check (length(trim(meeting_time)) > 0),
    location text not null check (length(trim(location)) > 0),
    creator_id uuid not null references public.profiles(id) on delete cascade,
    member_count integer not null default 1 check (member_count >= 0),
    max_members integer not null default 8 check (max_members between 2 and 100),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table if not exists public.study_group_members (
    group_id uuid not null references public.study_groups(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    joined_at timestamptz not null default now(),
    primary key (group_id, user_id)
);

create index if not exists study_groups_department_idx on public.study_groups(department);
create index if not exists study_groups_creator_idx on public.study_groups(creator_id);
create index if not exists study_group_members_user_idx on public.study_group_members(user_id);

drop trigger if exists study_groups_set_updated_at on public.study_groups;
create trigger study_groups_set_updated_at
before update on public.study_groups
for each row execute function public.set_updated_at();

-- ─────────────────────────────────────────────────────────────────────────────
-- Row Level Security
-- ─────────────────────────────────────────────────────────────────────────────

alter table public.study_groups enable row level security;
alter table public.study_group_members enable row level security;

drop policy if exists "Signed-in users can view study groups" on public.study_groups;
create policy "Signed-in users can view study groups"
on public.study_groups
for select
to authenticated
using (true);

drop policy if exists "Users can create study groups" on public.study_groups;
create policy "Users can create study groups"
on public.study_groups
for insert
to authenticated
with check (auth.uid() = creator_id);

drop policy if exists "Creators can update own study groups" on public.study_groups;
create policy "Creators can update own study groups"
on public.study_groups
for update
to authenticated
using (auth.uid() = creator_id)
with check (auth.uid() = creator_id);

drop policy if exists "Creators can delete own study groups" on public.study_groups;
create policy "Creators can delete own study groups"
on public.study_groups
for delete
to authenticated
using (auth.uid() = creator_id);

drop policy if exists "Signed-in users can view group memberships" on public.study_group_members;
create policy "Signed-in users can view group memberships"
on public.study_group_members
for select
to authenticated
using (true);

drop policy if exists "Users manage own study group memberships" on public.study_group_members;
create policy "Users manage own study group memberships"
on public.study_group_members
for all
to authenticated
using (auth.uid() = user_id)
with check (auth.uid() = user_id);

-- ─────────────────────────────────────────────────────────────────────────────
-- RPC functions used by the Android app
-- ─────────────────────────────────────────────────────────────────────────────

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
    is_joined boolean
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
        sub.is_joined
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
            sg.created_at
        from public.study_groups sg
        left join public.study_group_members all_members
          on all_members.group_id = sg.id
        group by sg.id
    ) sub
    order by sub.is_joined desc, sub.created_at desc;
end;
$$;

create or replace function public.create_study_group(
    group_title text,
    group_course_code text,
    group_department text,
    group_description text,
    group_meeting_time text,
    group_location text,
    group_max_members integer default 8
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
    is_joined boolean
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
        max_members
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
        greatest(2, least(coalesce(group_max_members, 8), 100))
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
    is_joined boolean
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    current_members integer;
    group_limit integer;
    already_member boolean;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    select sg.max_members into group_limit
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
    is_joined boolean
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

    if not exists (select 1 from public.study_groups sg where sg.id = target_group_id) then
        raise exception 'Study group not found';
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

grant execute on function public.get_study_groups_for_current_user() to authenticated;
grant execute on function public.create_study_group(text, text, text, text, text, text, integer) to authenticated;
grant execute on function public.join_study_group(uuid) to authenticated;
grant execute on function public.leave_study_group(uuid) to authenticated;

do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
        if not exists (
            select 1 from pg_publication_tables
            where pubname = 'supabase_realtime'
              and schemaname = 'public'
              and tablename = 'study_groups'
        ) then
            alter publication supabase_realtime add table public.study_groups;
        end if;
    end if;
end $$;
