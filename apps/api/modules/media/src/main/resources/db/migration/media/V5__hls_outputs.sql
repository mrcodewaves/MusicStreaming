create table if not exists media.hls_outputs (
  track_id uuid primary key references catalog.tracks(id) on delete cascade,
  source_asset_id uuid not null references media.assets(id) on delete cascade,
  state text not null,
  bucket text not null,
  master_key text not null,
  error text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists hls_outputs_source_asset_id_idx on media.hls_outputs (source_asset_id);

