create table if not exists identity.device_sessions (
  id uuid primary key,
  user_id uuid not null references identity.users(id) on delete cascade,
  device_name text,
  user_agent text,
  ip inet,
  refresh_token_hash text not null,
  refresh_token_expires_at timestamptz not null,
  created_at timestamptz not null default now(),
  last_used_at timestamptz not null default now(),
  revoked_at timestamptz,
  revoked_reason text
);

create unique index if not exists device_sessions_refresh_token_hash_unique
  on identity.device_sessions (refresh_token_hash);

create index if not exists device_sessions_user_id_idx
  on identity.device_sessions (user_id);

create index if not exists device_sessions_user_id_active_idx
  on identity.device_sessions (user_id)
  where revoked_at is null;

