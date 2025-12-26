create schema if not exists media;

create table if not exists media.assets (
  id uuid primary key,
  owner_user_id uuid not null references identity.users(id) on delete cascade,
  track_id uuid not null references catalog.tracks(id) on delete cascade,
  type text not null,
  state text not null,
  bucket text not null,
  object_key text not null,
  content_type text not null,
  size_bytes bigint not null,
  etag text,
  created_at timestamptz not null default now(),
  uploaded_at timestamptz
);

create unique index if not exists assets_bucket_key_unique on media.assets (bucket, object_key);
create index if not exists assets_track_id_idx on media.assets (track_id);
create index if not exists assets_owner_user_id_idx on media.assets (owner_user_id);

