# Changelog

User-facing summary of changes by milestone/release. This complements `docs/PROGRESS.md`.

## Unreleased
- Dev: `make dev` fails fast if ports are in use and (by default) also starts the Dockerized media worker for end-to-end HLS packaging.
- Web: creator “My tracks” list with HLS status and one-click playback.
- Catalog: publish tracks and browse public (published) tracks with playback.

## 0.1.0 (Scaffold)
- API scaffold (Spring Boot 3.x, JDK 21) with `/api/v1/health` and structured error responses.
- Web scaffold (React + TypeScript + Vite) with dev proxy to API.
- Auth (register/login/refresh/logout + `/api/v1/me`) with JWT access and rotating refresh tokens.
- Media uploads via pre-signed S3/MinIO URLs (direct-to-storage) with completion step.
- Media worker packages uploaded audio into HLS (fMP4) using FFmpeg, queued via Redis.
- Playback sessions return a session-scoped HLS manifest URL; web uses `hls.js` to play in Chrome.
