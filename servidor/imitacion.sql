-- Lo mínimo de Supabase para probar en local.
create role anon nologin; create role authenticated nologin; create schema auth; create schema extensions; create schema storage;
create table auth.users (id uuid primary key, email text, raw_user_meta_data jsonb, email_confirmed_at timestamptz default now());
create function auth.uid() returns uuid language sql stable as $$ select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
create table storage.buckets (id text primary key, name text, public boolean, file_size_limit bigint, allowed_mime_types text[]);
create table storage.objects (id uuid, bucket_id text, name text); alter table storage.objects enable row level security;
create function storage.foldername(n text) returns text[] language sql immutable as $$ select (string_to_array(n, '/'))[1 : array_length(string_to_array(n, '/'), 1) - 1] $$;
grant select, insert, update, delete on storage.objects to anon, authenticated; -- como en Supabase: deciden las reglas
