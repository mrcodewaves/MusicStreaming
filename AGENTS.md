# Repository Guidelines

## Project Structure & Module Organization
- Keep source code in `src/`. If this repo contains multiple components (e.g., `server/`, `web/`, `mobile/`), treat each as a self-contained module with its own `README.md` and dependency lockfile.
- Place tests in `tests/` (or alongside code as `*.test.*` when a framework expects co-location).
- Store static assets in `assets/` (or `public/` for web-facing files).
- Put one-off tooling in `scripts/` and reference it from documented commands (avoid “mystery scripts”).

## Build, Test, and Development Commands
This repository currently has no detected build system or task runner. When you add one, expose the common workflows through a single, obvious entrypoint and keep this list updated:
- `make setup` / `npm ci` / `pip install -r requirements.txt`: install dependencies.
- `make dev` / `npm run dev`: run the app locally with live reload.
- `make test` / `npm test` / `pytest`: run the test suite.
- `make lint` / `npm run lint`: run static checks and formatting.

## Coding Style & Naming Conventions
- Prefer automated formatting (e.g., Prettier, Black, gofmt). If you add a formatter, also add a CI check and a single command to run it locally.
- Use consistent naming: `PascalCase` for types/classes, `camelCase` for variables/functions, `kebab-case` for directories and non-code files where applicable.
- Keep configuration explicit and versioned: `config/`, `.env.example`, and documented defaults in `README.md`.

## Testing Guidelines
- Add tests for new behavior and bug fixes; avoid changing production code without a corresponding test when practical.
- Naming: `*.test.*` or `*_test.*` depending on the chosen framework.
- Keep tests deterministic (no real network, time, or randomness without control/mocking).

## Commit & Pull Request Guidelines
- No git history was found; use Conventional Commits as a default: `feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:`.
- PRs should include: a short summary, linked issue/ticket, steps to verify, and screenshots/screen recordings for UI changes.

## Security & Configuration Tips
- Never commit secrets (API keys, stream URLs, tokens). Use environment variables and update `.env.example` when adding new config.
