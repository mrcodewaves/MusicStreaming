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

## Status Snapshot
- ✅ Web app running at `http://localhost:5173`
- ✅ API running at `http://localhost:8080`
- ✅ Pre-signed direct-to-S3 (MinIO) uploads
- ✅ Media worker packages HLS (CMAF-ish fMP4) via FFmpeg
- ✅ Session-scoped HLS playback endpoints + `hls.js` in web

## Decisions / Notes
- Use session-scoped playback tokens to keep the MinIO bucket private while still allowing the browser player to fetch playlists/segments.

## Next Tasks (Short-Term)
- [ ] Normalize local dev experience (ports, start/stop scripts, troubleshooting)
- [ ] Add minimal admin visibility for media jobs (queue depth, last failures, retry)
- [ ] Add entitlement checks in playback session creation (V1: owner-only → tier gating)
- [ ] Formalize CORS/config for object storage for browser playback and uploads

## Risks / Blockers
- Port collisions in local dev can prevent `make dev` from starting cleanly (resolve via cleanup docs and/or scripts).
