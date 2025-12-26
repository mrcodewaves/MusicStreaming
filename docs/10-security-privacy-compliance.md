# Security, Privacy, and Compliance

## 1. Threat Model (V1)
### 1.1 Abuse and scraping
- Hotlinking manifests/segments
- Account sharing
- Automated scraping of catalog metadata

### 1.2 Account compromise
- Token theft (XSS), credential stuffing
- Refresh token replay

### 1.3 Content abuse
- Copyright infringement uploads
- Harassment/spam in comments

```mermaid
flowchart TB
  T1[Scraping / hotlinking] --> C1[Signed URLs + short TTL]
  T1 --> C2[Rate limits + WAF]
  T2[Token theft / XSS] --> C3[CSP + httpOnly refresh cookies]
  T2 --> C4[Refresh rotation + reuse detection]
  T3[Credential stuffing] --> C5[Login throttles + bot protection]
  T4[Upload abuse] --> C6[File validation + quarantine]
  T4 --> C7[DMCA + repeat infringer]
  T5[Account sharing] --> C8[Device limits + anomaly detection]
  T6[Admin misuse] --> C9[Audit logs + least privilege]
```

### Checklist
- [ ] Document threat scenarios and mitigations (update quarterly).
- [ ] Add security test plan for auth and playback endpoints.

## 2. Security Controls (Minimum viable)
### 2.1 Transport and headers
- HTTPS everywhere (HSTS)
- Secure cookies if used; CSP for web
- CORS restricted to web domains

### 2.2 Encryption
- In transit: TLS 1.2+
- At rest:
  - Postgres encrypted disk (cloud-managed)
  - S3 server-side encryption (SSE-KMS if available)
- Secrets: store in a secrets manager (not `.env` in prod)

### Checklist
- [ ] Rotate secrets quarterly (at least).
- [ ] Use separate KMS keys for media vs app secrets.

### 2.3 IAM + least privilege
- Separate roles:
  - API runtime
  - Worker runtime
  - CI deployer
  - Admin human access (break-glass)

### Checklist
- [ ] No shared credentials.
- [ ] Enforce MFA for admin accounts.

### 2.4 WAF / rate limiting
- CDN WAF rules for obvious bot patterns
- API gateway rate limits:
  - auth endpoints
  - playback session endpoints
  - comments/post creation

### Checklist
- [ ] Add bot mitigation for signup/login.
- [ ] Add IP-based throttles + user-based throttles.

### 2.5 Audit logs (non-negotiable)
Audit log events must be emitted for:
- Admin actions: takedowns, bans, entitlement overrides, payouts/ledger actions
- Creator actions: publish/unpublish, tier changes
- Auth events: login, refresh reuse detection, session revocations

Minimum audit log fields:
- `eventId`, `occurredAt`, `actorUserId`, `actorRole`, `action`, `resourceType`, `resourceId`, `reason`, `traceId`

### Checklist
- [ ] Store audit logs append-only and protect access (admin-only + break-glass).
- [ ] Add tamper-evidence later (hash chain) when revenue scale warrants it.

## 3. Privacy (GDPR/CCPA basics)
### 3.1 Data minimization
- Only store what you need for operation and analytics.
- Hash IPs (salted) for abuse detection rather than storing raw IP long-term.

### 3.2 Retention policy (recommended defaults)
- Auth/security logs: 90 days
- Listening events raw: 13 months (tune)
- Comments/posts: until deletion
- Payment records: per Stripe + legal requirements

### Checklist
- [ ] Write a retention job and verify it in staging.
- [ ] Maintain a data inventory (PII list + purpose).

### 3.3 DSAR workflow (design + minimal tooling)
- Export user profile + library + memberships + comments
- Delete user account:
  - anonymize where required (ledger/payments keep per legal)
  - revoke sessions

### Checklist
- [ ] Implement admin DSAR request ticket flow.
- [ ] Add user self-service deletion in V1.5 (optional).

## 4. DMCA Takedown Workflow (Legal launch requirement)
### 4.1 Intake
- Public DMCA form and email address.
- Required fields:
  - claimant identity and signature
  - work identification
  - infringing URL/track ID

### 4.2 Processing
- Validate request completeness.
- Temporarily disable playback and hide content.
- Notify uploader and allow counter-notice workflow (as required).

### 4.3 Repeat infringer policy
- Track strikes per uploader.
- Enforce escalating penalties:
  - warning → temporary suspension → termination.

### Checklist
- [ ] Build an admin UI for takedowns and counter-notices.
- [ ] Publish DMCA policy and repeat infringer policy on website.
