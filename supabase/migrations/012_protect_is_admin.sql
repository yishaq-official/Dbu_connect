-- DBU Connect Migration 012: users can't change their own is_admin
-- Run this in the Supabase SQL Editor after migrations 001–011.
--
-- Problem: the "Users can update own profile" policy (001) lets a signed-in user update any
-- column of their own profile row, including is_admin. Inserting their own row with
-- is_admin = true was also allowed. Either way a student could make themselves an admin.
--
-- Fix: a trigger on public.profiles keeps is_admin unchanged for requests from the app
-- (the 'authenticated' and 'anon' roles):
--   * insert: a new profile always starts with is_admin = false.
--   * update: is_admin keeps its current value. Every other column updates as before.
-- The value is kept rather than the update being rejected. The app sends is_admin with every
-- profile save, so if its local copy is out of date, the edit still goes through and the
-- stored is_admin is left alone.
--
-- Not affected:
--   * Existing admins stay admins. This migration changes no rows, and the app can't demote
--     anyone either.
--   * The Supabase dashboard (SQL Editor and Table Editor) and server code using the
--     service_role key can still set is_admin to true or false.

create or replace function public.protect_profile_is_admin()
returns trigger
language plpgsql
set search_path = public
as $$
begin
    -- auth.role() is the role of the API request: 'authenticated' or 'anon' from the app,
    -- 'service_role' from server keys, and null in the dashboard, where no request is made.
    if coalesce(auth.role(), '') not in ('authenticated', 'anon') then
        return new;
    end if;

    if tg_op = 'INSERT' then
        new.is_admin := false;
    elsif new.is_admin is distinct from old.is_admin then
        new.is_admin := old.is_admin;
    end if;

    return new;
end;
$$;

drop trigger if exists profiles_protect_is_admin on public.profiles;
create trigger profiles_protect_is_admin
before insert or update on public.profiles
for each row execute function public.protect_profile_is_admin();

-- How to check it (after running this file):
--   1. In the app, edit a profile (bio, photo, interests): the change saves.
--   2. As a student, call
--        PATCH /rest/v1/profiles?id=eq.<own id>  with body {"is_admin": true}
--      using the student's access token. The request succeeds, but is_admin stays false.
--   3. In the SQL Editor, run
--        update public.profiles set is_admin = true where id = '<user id>';
--      and the user becomes an admin. Setting it back to false demotes them.
