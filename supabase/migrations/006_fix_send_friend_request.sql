-- DBU Connect Migration 006: Fix ambiguous column reference in send_friend_request RPC
-- Run this in the Supabase SQL Editor.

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
