# Repository Guidelines

## Project Structure & Module Organization
- This is a monorepo. Keep components self-contained under:
  - `apps/api` (Kotlin/Spring Boot modular monolith)
  - `apps/worker-media` (Kotlin media worker)
  - `apps/web` (React + TypeScript)
  - `packages/openapi` (OpenAPI + generated clients)
  - `infra` (Docker + IaC later)
  - `docs` (architecture, ADRs, project log)
- Keep tests co-located when the framework expects it (e.g., Kotlin tests under `src/test`, TS tests as configured), otherwise prefer `tests/`.
- Put one-off tooling in `scripts/` and reference it from documented commands (avoid “mystery scripts”).

## Git + GitHub Workflow (Required for Entire Project Lifecycle)
This repo must remain **continuously synced** with GitHub: `https://github.com/mrcodewaves/MusicStreaming`.

### Branching policy
- Default branch: `main` (protected in GitHub when feasible).
- Work happens on short-lived feature branches: `feat/<topic>`, `fix/<topic>`, `chore/<topic>`, `docs/<topic>`.
- Never commit directly to `main` unless explicitly requested.

### Required pre-work steps (every change)
- Ensure you are on a clean, up-to-date branch:
  - `git status`
  - `git fetch origin`
  - `git pull --ff-only origin main` (when starting from `main`)
- Create a branch for the task:
  - `git checkout -b feat/<topic>`

### Required commit practices
- Use Conventional Commits: `feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:`.
- Keep commits small and scoped; avoid unrelated changes.
- Before committing:
  - `git status`
  - Run relevant checks (`make test`, `make lint`, or module-specific commands).
- Commit with a clear message:
  - `git add -A`
  - `git commit -m "feat: <summary>"`

### Required push + PR flow
- Push your branch:
  - `git push -u origin <branch>`
- Open a PR to `main`:
  - `gh pr create --base main --fill`
- After CI passes and review is complete, merge via GitHub (preferred) or CLI:
  - `gh pr merge --merge --delete-branch=false`
- Sync local `main` after merge:
  - `git checkout main`
  - `git pull --ff-only origin main`

### Keeping the repo healthy
- Keep `main` green: do not merge failing CI.
- Always pull with `--ff-only` to avoid accidental merge commits.
- Never rewrite shared history on `main` (no force pushes).

### GitHub CLI expectations
- Use `gh auth status -h github.com` to confirm the correct account (`mrcodewaves`) is active.
- Create/view repos, PRs, and checks via `gh` when helpful.
- Prefer GitHub Issues for tracking work items; link Issues ↔ PRs.

### Emergency recovery commands (use carefully)
- Undo local changes (uncommitted): `git restore .` and `git clean -fd` (destructive).
- Undo last local commit (not pushed): `git reset --soft HEAD~1`.
- Abort a rebase: `git rebase --abort`.

## Build, Test, and Development Commands
Prefer the `Makefile` as the single entrypoint for common workflows:
- `make setup`: install/build dependencies.
- `make dev`: run API + web (+ docker deps).
- `make dev-worker-docker`: run the media worker in Docker.
- `make test`: run tests + typecheck.
- `make lint`: run lint checks.
- `make fmt`: format code.

## Coding Style & Naming Conventions
- Prefer automated formatting (e.g., Prettier, Black, gofmt). If you add a formatter, also add a CI check and a single command to run it locally.
- Use consistent naming: `PascalCase` for types/classes, `camelCase` for variables/functions, `kebab-case` for directories and non-code files where applicable.
- Keep configuration explicit and versioned: `config/`, `.env.example`, and documented defaults in `README.md`.

## Testing Guidelines
- Add tests for new behavior and bug fixes; avoid changing production code without a corresponding test when practical.
- Naming: `*.test.*` or `*_test.*` depending on the chosen framework.
- Keep tests deterministic (no real network, time, or randomness without control/mocking).

## Code Commenting Policy (Required)
From now on, all code we create or modify must include **complete, meaningful, explanatory comments**. The intent is that a new contributor can understand the why/how without reading every commit.

### Kotlin (Spring Boot / Worker)
- Add a KDoc header at the top of each new/modified file describing:
  - the file’s purpose, ownership/module, and how it’s used
  - security assumptions (authz, trust boundaries) when relevant
- Add KDoc for public classes/functions and any non-obvious private logic.
- Prefer “why” comments over “what the code does” comments.
- Keep comments up-to-date; treat stale comments as bugs.

### TypeScript/React
- Add JSDoc for exported functions/components and non-obvious logic.
- For UI flows (auth/upload/playback), comment on lifecycle/state assumptions and error-handling intent.

### Scope note
- We will not mass-edit untouched legacy files just to add comments (high churn). Instead, any file we touch will be brought up to this standard.

## Commit & Pull Request Guidelines
- No git history was found; use Conventional Commits as a default: `feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:`.
- PRs must include:
  - a short summary + intent
  - linked GitHub Issue(s) (use `Refs #N` or `Closes #N` when appropriate)
  - steps to verify locally
  - a checklist (tests, security, docs)
  - screenshots/screen recordings for UI changes
- Merge PRs with `--delete-branch=false` (do not delete branches after merge).

## Project Progress Logging (Required)
In addition to PRs and Issues, maintain a lightweight in-repo log:
- `docs/PROGRESS.md`: running engineering log (what we did, what’s next, blockers, decisions)
- `docs/CHANGELOG.md`: user-facing milestone notes (what changed per milestone/release)
Update these as part of meaningful changes (PR checklist item).

## GitHub Issues Workflow (Required)
- Before starting a non-trivial task, ensure there is a GitHub Issue:
  - If missing, create one: `gh issue create` (use templates/labels)
- Keep the Issue updated as work progresses:
  - acceptance criteria, risks, and “done when” checklist
  - links to PR(s) and relevant docs/ADRs

## Security & Configuration Tips
- Never commit secrets (API keys, stream URLs, tokens). Use environment variables and update `.env.example` when adding new config.
