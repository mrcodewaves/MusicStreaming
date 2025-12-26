# ADR-0002: HLS-only (V1) vs HLS + DASH (V1)

## Status
Accepted (2025-12-26)

## Context
We need reliable playback on web in V1 with minimal complexity:
- Safari natively supports HLS.
- Other browsers can use hls.js.
- DASH increases packaging surface area, testing matrix, and player complexity.

We still want a migration path to DASH later for platform coverage and efficiency.

## Decision
Implement **HLS-only in V1**, packaged in a **CMAF-friendly** way to keep the door open for adding DASH in V2 without re-encoding everything.

## Options Considered
1) HLS-only (chosen)
2) HLS + DASH in V1
3) DASH-only

## Pros / Cons
### 1) HLS-only
Pros:
- Fastest route to a working, testable V1.
- Smaller QA matrix; fewer packaging/playback edge cases.
- Best alignment with Apple ecosystem.
Cons:
- DASH-only platforms or preferences are not served until V2.

### 2) HLS + DASH in V1
Pros:
- Wider compatibility earlier.
- Future-proofed delivery options.
Cons:
- Higher complexity in packaging, storage layout, players, and QA.

### 3) DASH-only
Pros:
- Strong standards story for non-Apple platforms.
Cons:
- Poor fit for Safari/iOS without extra layers; unacceptable for V1.

## Consequences
- V1 player stack: Safari native HLS; hls.js for others.
- Pipeline must output CMAF-compatible segments where feasible.
- DASH output is added later by expanding the packager step, not rewriting the pipeline.

## Rollback
If HLS-only creates unacceptable user impact on target platforms:
- Add DASH packaging in V1.5/V2 using the same encoded renditions (CMAF),
- ship a DASH-capable player for platforms that benefit, while retaining HLS for Apple/Safari.

