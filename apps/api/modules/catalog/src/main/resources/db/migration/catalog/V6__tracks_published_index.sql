create index if not exists tracks_published_updated_at_idx
  on catalog.tracks (updated_at desc, id desc)
  where status = 'PUBLISHED';

