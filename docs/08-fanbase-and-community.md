# Fanbase and Community (Patreon-like Layer)

## 1. Core Concepts
### 1.1 Creator Pages
Creator page contains:
- Bio, links, social
- Catalog (releases/tracks)
- Membership tiers
- Posts (public + gated)

```mermaid
sequenceDiagram
  autonumber
  participant F as Fan
  participant API as API (Community)
  participant ENT as Entitlements

  F->>API: GET /creators/{id}/page
  API-->>F: creator + catalog + tiers + posts (filtered)
  F->>API: GET /posts/{postId}
  API->>ENT: EvaluateEntitlement(user, postGate)
  ENT-->>API: ALLOW/DENY + reason
  API-->>F: post content (or 404/403)
```

### Checklist
- [ ] Define creator verification level (unverified vs verified).
- [ ] Decide what’s public (default: creator page + public tracks).

### 1.2 Memberships and Tiers
Tier attributes:
- Price (monthly), currency (start single currency if needed)
- Benefits description
- Access rules: which posts/tracks are included

### Checklist
- [ ] V1 supports monthly recurring only; no annual.
- [ ] Decide if platform takes a fee + payout schedule.

## 2. Gated Content Types (V1)
Supported:
- Posts (text + images)
- Tracks (exclusive or early access)

How gating works:
- Content has `visibility`: `PUBLIC` or `MEMBERS_ONLY`
- If members-only: allowed tiers list; default: any active tier membership
- Early access: `publicAt` timestamp + members can access early

### Checklist
- [ ] Ensure gating is enforced on API for both metadata and streaming manifests.
- [ ] Implement preview snippets for non-members (optional).

## 3. Community Interactions (V1 vs design)
### 3.1 V1 build
- Comments on posts
- Reactions (like)
- Notifications (in-app only, optional)

### 3.2 Design only (V2)
- DMs between creator and fans
- Group/community spaces per creator

### Checklist
- [ ] Implement comment rate limits and anti-spam measures.
- [ ] Add content reporting for posts/comments.

## 4. Relationship to Catalog (Exclusive releases)
Use explicit linkage:
- A `Post` may reference `TrackId`/`ReleaseId`.
- A `Track` may have `accessPolicy` (public/members-only/early access).
- Membership tier grants access via `Entitlements`.

### Checklist
- [ ] Store access policies in catalog (single source of truth).
- [ ] Avoid duplicating access logic in community and playback modules.

## 6. Notifications (V1 minimal, scalable later)
V1:
- In-app notifications feed: new post from followed creator, membership renewal failure (optional).
- Email notifications (optional): DMCA/takedown notices, membership receipts (Stripe already emails for many flows).

V1.5+:
- Push notifications (PWA / native)
- Digest emails

### Checklist
- [ ] Model notifications as append-only rows with read receipts to avoid complex fanout logic early.
- [ ] Ensure notification content respects gating (never leak gated post titles to non-entitled users if policy requires).

## 5. Moderation and Abuse Controls (Minimum viable)
### 5.1 Moderation capabilities
- User reports for posts/comments/tracks
- Admin actions:
  - remove content
  - shadow-ban user
  - ban user + revoke sessions
  - takedown track (unpublish + block playback)

### 5.2 Anti-abuse basics
- Rate limits on comments/posts
- CAPTCHA on signup/posting when risk triggers
- IP reputation checks (optional)

### Checklist
- [ ] Implement moderation audit log (who did what and why).
- [ ] Provide creator-level moderation tools (delete comments on their posts).
