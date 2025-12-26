# Media Pipeline (Ingestion → HLS → Publish)

## 1. Goals (V1)
- Creators upload audio and artwork.
- Platform validates files, transcodes and packages to HLS.
- Playback is served via CDN; origin is private.
- Minimal encryption to discourage hotlinking and casual scraping.

### Checklist
- [ ] Define supported input formats (default: WAV/FLAC/MP3/AAC).
- [ ] Define max file size and duration.

## 2. End-to-End Workflow
```mermaid
sequenceDiagram
  participant C as Creator Web
  participant API as API (Media Module)
  participant S3 as Object Storage
  participant Q as Job Queue
  participant W as Pipeline Worker
  participant CDN as CDN

  C->>API: POST /media/uploads (metadata)
  API->>S3: Create presigned PUT URL
  API-->>C: uploadUrl + uploadId
  C->>S3: PUT file (direct)
  C->>API: POST /media/uploads/{id}/complete
  API->>Q: Enqueue validate/transcode job
  W->>S3: Read uploaded source
  W->>W: Validate + probe + checksum
  W->>W: Transcode ladder
  W->>W: Package HLS (CMAF-friendly) + encrypt (AES-128)
  W->>S3: Write packaged HLS segments/manifests (+ key material reference)
  W->>API: Mark asset PUBLISHED + version
  API-->>CDN: CDN serves from private origin
```

### Checklist
- [ ] Direct-to-S3 uploads with server-side verification (size/checksum).
- [ ] Job queue and worker separate from API.

## 3. Storage Layout (S3-compatible)
Principles:
- Immutable publish artifacts (versioned by content hash or version id).
- Separate raw uploads from published outputs.
- Do not overwrite manifests; publish new version and switch pointer.

### 3.1 Bucket layout
- `media-raw/creators/{creatorId}/uploads/{uploadId}/source.{ext}`
- `media-published/tracks/{trackId}/versions/{versionId}/hls/master.m3u8`
- `media-published/tracks/{trackId}/versions/{versionId}/hls/{rendition}/index.m3u8`
- `media-published/tracks/{trackId}/versions/{versionId}/hls/{rendition}/seg-{number}.m4s`
- `media-published/tracks/{trackId}/versions/{versionId}/keys/{keyId}.key` (if AES-128)
- `media-artwork/creators/{creatorId}/releases/{releaseId}/cover.{ext}`

### 3.2 Immutability and versioning
- Enable bucket versioning (if supported).
- Store `versionId` in DB `audio_asset.version_id`.
- Maintain a stable pointer: `tracks/{trackId}/current` in DB, not in storage.

### Checklist
- [ ] Lock down bucket to private; only CDN and workers can read.
- [ ] Implement “garbage collection” job for abandoned uploads.

## 4. Validation (Minimum viable)
Validate before transcode:
- Audio duration and sample rate
- Detect empty/silent tracks beyond threshold
- Check for clipping (basic)
- Verify file type matches extension (magic bytes)
- Compute checksum and store in DB

### Checklist
- [ ] Add `ffprobe`-based validation output to job logs.
- [ ] Reject files that exceed duration/size limits.

## 5. Transcode + Packaging Recommendations
### 5.1 Container format
- Use **CMAF** fragments (`.m4s`) where feasible to ease future DASH support.

### 5.2 Bitrate ladder (AAC-LC, stereo)
For small scale, balance cost (egress) vs quality:
- 64 kbps (low bandwidth)
- 96 kbps
- 160 kbps (default)
- 256 kbps (premium)

Why:
- 160 kbps AAC is “good enough” for most listeners.
- 256 kbps reserved for paying users if needed (cost control lever).

### 5.3 Segment duration
- **4 seconds** default.
Why:
- Lower latency than 6s without exploding request count.
- Works well with ABR and reduces rebuffering on moderate networks.

### Checklist
- [ ] Confirm ladder based on initial cost model and user quality expectations.
- [ ] Ensure keyframes align with segment boundaries.

## 6. Encryption / DRM Strategy Options

### 6.1 Minimum viable (V1): Signed manifests + AES-128 keys
- Manifest request requires API entitlement check; API mints **short-TTL signed URL**.
- For HLS AES-128:
  - Keys are stored privately.
  - Key URI in playlist points to an API endpoint that issues short-TTL signed key fetch.

Pros: simplest, prevents hotlinking, minimal player changes.  
Cons: not strong DRM; content can be captured.

### Checklist
- [ ] Implement signed URL minting and key endpoint auth.
- [ ] Rate limit key requests per session/device.

### 6.2 Future (V2): Multi-DRM
- Widevine (Android/Chrome), FairPlay (iOS/Safari), PlayReady (Edge/Windows)
- Prefer a DRM vendor (reduces complexity) unless you have strong DRM expertise.

### Checklist
- [ ] Add a “DRM capability” field to clients.
- [ ] Store per-track policy to require DRM in future.

## 7. Failure Handling (Production requirements)
### 7.1 Idempotency
- `uploadId` is idempotency key for “complete upload”.
- Pipeline job uses `jobId` and `assetVersionId` and must be re-runnable.

### 7.2 Retries
- Automatic retries for transient failures (network, throttling).
- Exponential backoff with jitter.

### 7.3 Dead Letter Queue (DLQ)
- After N attempts, move job to DLQ with error reason.
- Admin UI lists DLQ items and allows retry after fix.

### Checklist
- [ ] Define retry policy per failure type.
- [ ] Implement “quarantine” for suspicious files.

## 8. Operational Model (Job State + Idempotency)
### 8.1 Job state machine (recommended)
- `QUEUED` → `RUNNING` → `SUCCEEDED`
- `RUNNING` → `RETRYING` (transient) → `RUNNING`
- `RUNNING/RETRYING` → `FAILED` → `DLQ` (after max attempts)

### 8.2 Idempotency keys
- Upload completion: idempotency key = `uploadId`
- Pipeline execution: idempotency key = `(trackId, versionId)`
- Storage publish path includes `versionId` so retries never overwrite artifacts.

### Checklist
- [ ] Every job log line includes `jobId`, `trackId`, `versionId`, and `traceId`.
- [ ] Retrying a job never produces duplicate “current version” pointers.

## 9. Admin Tooling Requirements (V1 must-have)
Pipeline ops tooling is a launch blocker; you need visibility before you need scale.

### 9.1 Admin UI capabilities
- Upload intents list: state, creator, file metadata, checksum, createdAt.
- Job list: status, attempts, last error, worker host, durations.
- DLQ view: filter by error type; “retry” button; “quarantine” button.
- Track version view: list versions, active pointer, manifest URLs, encryption policy.
- “Reindex from storage” tool: verify artifacts exist and match DB pointers.

### 9.2 Runbook-driven actions
- Cancel stuck job (safe if idempotent).
- Force republish: create new `versionId` and rerun pipeline.
- Remove/replace corrupt artifacts (by version) without breaking other versions.

### Checklist
- [ ] Define the minimum dashboards: queue depth, success rate, p95 job duration, DLQ growth.
- [ ] Add an admin-only “download ffprobe metadata” action for debugging.
