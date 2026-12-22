-- DBU Connect Migration 011: Discover campus events (organizer, interested count, attendee preview)
-- Run this in the Supabase SQL Editor after migrations 001–010.
--
-- Changes:
--   * events.created_by now defaults to the signed-in admin who creates the event.
--   * get_events_for_current_user() also returns organizer_id, organizer_name,
--     interested_count and attendee_photos.
--   * rsvp_event() is recreated so it returns the same new row shape.
--   * Admins can replace or remove event posters in the event-posters bucket.
--
-- attendee_photos holds up to 3 photos of students who are GOING. It never includes
-- the current user, students who hid their profile, or anyone who blocked or was
-- blocked by the current user. Those students are still counted in attendee_count.

-- ─────────────────────────────────────────────────────────────────────────────
-- Organizer
-- ─────────────────────────────────────────────────────────────────────────────

alter table public.events
    alter column created_by set default auth.uid();

-- ─────────────────────────────────────────────────────────────────────────────
-- Event RPCs (return shape changes, so drop and recreate)
-- ─────────────────────────────────────────────────────────────────────────────

drop function if exists public.rsvp_event(uuid, text);
drop function if exists public.get_events_for_current_user();

create or replace function public.get_events_for_current_user()
returns table (
    id uuid,
    title text,
    description text,
    date_time bigint,
    end_time bigint,
    location text,
    image_url text,
    tags text[],
    rsvp_status text,
    attendee_count integer,
    attendees_from_dept integer,
    organizer_id uuid,
    organizer_name text,
    interested_count integer,
    attendee_photos text[]
)
language plpgsql
security definer
set search_path = public
as $$
declare
    current_user_id uuid := auth.uid();
    current_department text;
begin
    if current_user_id is null then
        raise exception 'Not authenticated';
    end if;

    select p.department into current_department
    from public.profiles p
    where p.id = current_user_id;

    return query
    select
        e.id,
        e.title,
        e.description,
        e.date_time,
        e.end_time,
        e.location,
        e.image_url,
        e.tags,
        coalesce(my_rsvp.status, 'NONE') as rsvp_status,
        coalesce(going.total, 0) as attendee_count,
        coalesce(going.from_dept, 0) as attendees_from_dept,
        e.created_by as organizer_id,
        coalesce(organizer.name, '') as organizer_name,
        coalesce(interested.total, 0) as interested_count,
        coalesce(preview.photos, '{}'::text[]) as attendee_photos
    from public.events e
    left join public.event_rsvps my_rsvp
      on my_rsvp.event_id = e.id
     and my_rsvp.user_id = current_user_id
    left join public.profiles organizer
      on organizer.id = e.created_by
    left join lateral (
        select
            count(*)::integer as total,
            count(*) filter (
                where attendee.department = current_department
                  and current_department is not null
                  and current_department <> ''
            )::integer as from_dept
        from public.event_rsvps going_rsvp
        left join public.profiles attendee
          on attendee.id = going_rsvp.user_id
        where going_rsvp.event_id = e.id
          and going_rsvp.status = 'GOING'
    ) going on true
    left join lateral (
        select count(*)::integer as total
        from public.event_rsvps interested_rsvp
        where interested_rsvp.event_id = e.id
          and interested_rsvp.status = 'INTERESTED'
    ) interested on true
    left join lateral (
        select array_agg(visible.photo order by visible.rsvp_time desc) as photos
        from (
            select
                attendee.photos[1] as photo,
                preview_rsvp.updated_at as rsvp_time
            from public.event_rsvps preview_rsvp
            join public.profiles attendee
              on attendee.id = preview_rsvp.user_id
            left join public.privacy_settings attendee_privacy
              on attendee_privacy.user_id = attendee.id
            where preview_rsvp.event_id = e.id
              and preview_rsvp.status = 'GOING'
              and preview_rsvp.user_id <> current_user_id
              and coalesce(attendee_privacy.hide_profile, false) = false
              and not public.users_are_blocked(current_user_id, preview_rsvp.user_id)
              and coalesce(attendee.photos[1], '') <> ''
            order by preview_rsvp.updated_at desc
            limit 3
        ) visible
    ) preview on true
    order by e.date_time asc;
end;
$$;

create or replace function public.rsvp_event(target_event_id uuid, new_status text)
returns table (
    id uuid,
    title text,
    description text,
    date_time bigint,
    end_time bigint,
    location text,
    image_url text,
    tags text[],
    rsvp_status text,
    attendee_count integer,
    attendees_from_dept integer,
    organizer_id uuid,
    organizer_name text,
    interested_count integer,
    attendee_photos text[]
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

    if new_status not in ('NONE', 'GOING', 'INTERESTED', 'NOT_GOING') then
        raise exception 'Invalid RSVP status';
    end if;

    if not exists (select 1 from public.events where events.id = target_event_id) then
        raise exception 'Event not found';
    end if;

    insert into public.event_rsvps(event_id, user_id, status)
    values (target_event_id, current_user_id, new_status)
    on conflict (event_id, user_id)
    do update set status = excluded.status, updated_at = now();

    update public.events e
    set attendee_count = (
        select count(*)::integer
        from public.event_rsvps r
        where r.event_id = target_event_id
          and r.status = 'GOING'
    )
    where e.id = target_event_id;

    return query
    select *
    from public.get_events_for_current_user() current_event
    where current_event.id = target_event_id;
end;
$$;

grant execute on function public.get_events_for_current_user() to authenticated;
grant execute on function public.rsvp_event(uuid, text) to authenticated;

-- ─────────────────────────────────────────────────────────────────────────────
-- Event poster storage (admins can replace or remove posters)
-- ─────────────────────────────────────────────────────────────────────────────

drop policy if exists "Admins can update event posters" on storage.objects;
create policy "Admins can update event posters"
on storage.objects
for update
to authenticated
using (
    bucket_id = 'event-posters'
    and public.current_user_is_admin()
)
with check (
    bucket_id = 'event-posters'
    and public.current_user_is_admin()
);

drop policy if exists "Admins can delete event posters" on storage.objects;
create policy "Admins can delete event posters"
on storage.objects
for delete
to authenticated
using (
    bucket_id = 'event-posters'
    and public.current_user_is_admin()
);

-- Ask PostgREST to pick up the new function signatures.
notify pgrst, 'reload schema';
