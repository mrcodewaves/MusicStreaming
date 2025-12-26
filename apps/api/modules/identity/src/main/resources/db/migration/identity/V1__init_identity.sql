create schema if not exists identity;

create table if not exists identity.users (
  id uuid primary key,
  email text not null,
  password_hash text not null,
  created_at timestamptz not null default now()
);

create unique index if not exists users_email_unique on identity.users (lower(email));
