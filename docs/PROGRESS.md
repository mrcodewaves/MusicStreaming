# Project Progress Log

This is the running engineering log for `mrcodewaves/MusicStreaming`. Keep it short, factual, and actionable.

## How To Update This File (Required)
- Update this file in every meaningful PR:
  - what changed (1–3 bullets)
  - what’s next (top 3–10 bullets)
  - blockers/risks (if any)
- Link to the relevant GitHub Issue(s) and PR(s).
- Prefer checklists over long prose.

## Current Focus
- Milestone: V1 — creator upload → HLS packaging → playback (web-first)
- Tracking: https://github.com/mrcodewaves/MusicStreaming/issues/15
- Creator Library: https://github.com/mrcodewaves/MusicStreaming/issues/21
- Publish + Public Browse: https://github.com/mrcodewaves/MusicStreaming/issues/23

## Status Snapshot
- ✅ Web app running at `http://localhost:5173`
- ✅ API running at `http://localhost:8080`
- ✅ Pre-signed direct-to-S3 (MinIO) uploads
- ✅ Media worker packages HLS (CMAF-ish fMP4) via FFmpeg
- ✅ Session-scoped HLS playback endpoints + `hls.js` in web

## 2025-12-27
**What changed**
- PR #17: Improve local dev startup guardrails (detect port collisions, fix MinIO init reliability): https://github.com/mrcodewaves/MusicStreaming/pull/17
- PR #18: Start `worker-media` in Docker by default during `make dev` (set `DEV_RUN_WORKER_MEDIA=0` to skip): https://github.com/mrcodewaves/MusicStreaming/pull/18
- PR #20: Add per-track HLS packaging status endpoint + web UI polling: https://github.com/mrcodewaves/MusicStreaming/pull/20
- PR #22: Add “My tracks” list UI + list endpoint enriched with HLS status: https://github.com/mrcodewaves/MusicStreaming/pull/22

**What’s next**
- [ ] Validate end-to-end: upload → worker HLS → playback session (manifest + segments) on a fresh clone
- [ ] Add a minimal “media jobs” admin view in API (queue depth, last N jobs, last error, retry)
- [ ] Add entitlement checks in playback session creation (V1: owner-only → tier gating)
- [ ] Formalize CORS/config for object storage for browser playback and uploads

## Decisions / Notes
- Use session-scoped playback tokens to keep the MinIO bucket private while still allowing the browser player to fetch playlists/segments.

## Next Tasks (Short-Term)
- [ ] Add start/stop/troubleshooting docs (ports, how to fully stop Docker deps, how to reset local data)
- [ ] Add minimal admin visibility for media jobs (queue depth, last failures, retry)
- [ ] Add entitlement checks in playback session creation (V1: owner-only → tier gating)
- [ ] Formalize CORS/config for object storage for browser playback and uploads

## Risks / Blockers
- Port collisions are now detected early, but developers still need a quick “stop everything” workflow (docs + `make down`).
