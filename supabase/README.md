# DBU Connect Supabase Backend

This directory contains the SQL backend setup for DBU Connect.

## Migration

Apply `migrations/001_initial_backend.sql` in the Supabase SQL editor, or run it from a secure terminal with `psql`.

Then apply the later migrations in order:

- `migrations/002_notifications.sql` — in-app notifications table, RPC, and triggers
- `migrations/003_people_who_liked_me.sql` — `get_people_who_liked_me()` RPC for the Discover "People Who Liked You" list

Until 003 is applied, the app's "People Who Liked You" list stays empty in Supabase mode (it shows the last cached list, if any). Mock mode is unaffected.

Do **not** put the Postgres connection string or database password in the Android app. The mobile app should only use:

- `SUPABASE_URL`
- `SUPABASE_ANON_KEY`

These are read by `app/build.gradle.kts` from `local.properties` or environment variables.

## What the migration creates

- User profiles
- Privacy settings
- Likes/passes
- Mutual-match creation
- Matches and messages
- Events and per-user RSVPs
- Blocks and reports
- RLS policies
- Supabase Storage buckets/policies for profile photos and event posters
- Realtime publication entries for messages, matches, and RSVPs
