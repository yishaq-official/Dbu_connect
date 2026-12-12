-- DBU Connect Migration 003: "People Who Liked You" RPC (issue #5)
-- Run this in the Supabase SQL Editor after migrations 001 and 002.
--
-- RLS on public.profile_actions only lets a user read rows where they are the actor,
-- so the app cannot query incoming likes directly. This SECURITY DEFINER function
-- returns only the current user's incoming likes and applies the same visibility
-- rules as Discover:
--   * only 'like' actions targeting auth.uid() from complete profiles
--   * excludes users blocked in either direction
--   * excludes users the current user already liked or passed
--   * excludes users already matched with the current user
--   * excludes likers with privacy_settings.hide_profile = true
--   * blanks department / nulls year when the liker hides them

create or replace function public.get_people_who_liked_me()
returns table (
    id uuid,
    name text,
    age integer,
    department text,
    year integer,
    bio text,
    photos text[],
    interests text[],
    intent text,
    liked_at bigint
)
language plpgsql
stable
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
        liker.id,
        liker.name,
        liker.age,
        case when coalesce(ps.show_department, true) then liker.department else '' end,
        case when coalesce(ps.show_year, true) then liker.year else null end,
        liker.bio,
        liker.photos,
        liker.interests,
        liker.intent,
        (extract(epoch from pa.created_at) * 1000)::bigint
    from public.profile_actions pa
    join public.profiles liker
      on liker.id = pa.actor_id
    left join public.privacy_settings ps
      on ps.user_id = liker.id
    where pa.target_id = current_user_id
      and pa.action = 'like'
      and liker.is_profile_complete = true
      and not coalesce(ps.hide_profile, false)
      and not public.users_are_blocked(current_user_id, liker.id)
      and not exists (
          select 1
          from public.profile_actions mine
          where mine.actor_id = current_user_id
            and mine.target_id = liker.id
      )
      and not exists (
          select 1
          from public.matches m
          where (m.user_a_id = current_user_id and m.user_b_id = liker.id)
             or (m.user_a_id = liker.id and m.user_b_id = current_user_id)
      )
    order by pa.created_at desc;
end;
$$;

revoke execute on function public.get_people_who_liked_me() from public, anon;
grant execute on function public.get_people_who_liked_me() to authenticated;
