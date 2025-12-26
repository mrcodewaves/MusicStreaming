create schema if not exists catalog;

create table if not exists catalog.tracks (
  id uuid primary key,
  owner_user_id uuid not null references identity.users(id) on delete cascade,
  title text not null,
  status text not null,
  rights_attested_at timestamptz not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists tracks_owner_user_id_idx on catalog.tracks (owner_user_id);

