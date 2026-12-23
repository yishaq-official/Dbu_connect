-- DBU Connect Seed: Sample Upcoming Campus Events
-- Run this in the Supabase SQL Editor after migrations 001–012.
-- Uses timestamps relative to now() so all events start as upcoming.
-- Safe to re-run (uses fixed UUIDs with ON CONFLICT DO NOTHING).

with organizer as (
    select id
    from public.profiles
    order by is_admin desc, created_at asc
    limit 1
)
insert into public.events (
    id,
    title,
    description,
    date_time,
    end_time,
    location,
    image_url,
    tags,
    created_by
)
values
    (
        '11111111-1111-4111-8111-111111111001',
        'DBU Tech & Innovation Hackathon',
        'Team up with students across Computing and Engineering to build practical campus solutions in 24 hours. Mentors and certificates included.',
        (extract(epoch from (now() + interval '1 day')) * 1000)::bigint,
        (extract(epoch from (now() + interval '1 day 6 hours')) * 1000)::bigint,
        'ICT Center Main Hall',
        'https://images.unsplash.com/photo-1504384308090-c894fdcc538d?w=900',
        array['Tech', 'Software Engineering', 'Computer Science'],
        (select id from organizer)
    ),
    (
        '11111111-1111-4111-8111-111111111002',
        'Midterm Study Night: Algorithms & Data Structures',
        'Peer-led problem-solving session covering trees, graphs, dynamic programming, and past exam walkthroughs.',
        (extract(epoch from (now() + interval '2 days')) * 1000)::bigint,
        (extract(epoch from (now() + interval '2 days 3 hours')) * 1000)::bigint,
        'Main Library Reading Room 204',
        'https://images.unsplash.com/photo-1522202176988-66273c2fd55f?w=900',
        array['Study', 'Computer Science', 'Information Technology'],
        (select id from organizer)
    ),
    (
        '11111111-1111-4111-8111-111111111003',
        'Campus Coffee & Cultural Networking Mixer',
        'Meet classmates from every college over traditional Ethiopian coffee, music, and student club showcases.',
        (extract(epoch from (now() + interval '4 days')) * 1000)::bigint,
        (extract(epoch from (now() + interval '4 days 2 hours')) * 1000)::bigint,
        'Student Lounge Courtyard',
        'https://images.unsplash.com/photo-1511632765486-a01980e01a18?w=900',
        array['Social', 'Culture', 'Networking'],
        (select id from organizer)
    ),
    (
        '11111111-1111-4111-8111-111111111004',
        'Career Prep: CV & Technical Interview Workshop',
        'Hands-on guidance for internship applications, portfolio reviews, and mock interviews with senior students and alumni.',
        (extract(epoch from (now() + interval '6 days')) * 1000)::bigint,
        (extract(epoch from (now() + interval '6 days 2 hours')) * 1000)::bigint,
        'Auditorium B',
        'https://images.unsplash.com/photo-1524178232363-1fb2b075b655?w=900',
        array['Career', 'Workshop', 'All Departments'],
        (select id from organizer)
    ),
    (
        '11111111-1111-4111-8111-111111111005',
        'DBU Inter-Department Football Friendly',
        'Come cheer on your department or join the open pickup matches at the main campus field.',
        (extract(epoch from (now() + interval '9 days')) * 1000)::bigint,
        (extract(epoch from (now() + interval '9 days 3 hours')) * 1000)::bigint,
        'Main Campus Stadium',
        'https://images.unsplash.com/photo-1517466787929-bc90951d0974?w=900',
        array['Sports', 'Social', 'Campus Life'],
        (select id from organizer)
    )
on conflict (id) do nothing;
