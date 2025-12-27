# Worker Media

Media pipeline worker that consumes Redis jobs and runs `ffprobe`/`ffmpeg` to package uploaded originals into HLS (CMAF-friendly).

## Run locally (requires ffmpeg)
- `./gradlew -p apps/worker-media bootRun`

## Run via Docker (recommended)
- `docker compose -f infra/docker/docker-compose.yml --profile worker up -d --build worker-media`
