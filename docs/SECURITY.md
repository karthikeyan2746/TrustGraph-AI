# Security

> TrustGraph AI is a **simulation** (no real money, banks or UPI). The controls below are implemented as if it were real, but the system has **not** undergone a professional security review or penetration test.

## 1. Security architecture

```
Browser (React SPA) --HTTPS--> Spring Boot (authoritative) --X-Internal-Key--> Python AI service (advisory)
                                   |
                                   +--> MySQL (ledger, audit, config)
```

- **Spring Boot is the only service that moves money or changes state.** The AI service is stateless and advisory; it has no database access and cannot touch wallets or ledgers.
- The backend validates every AI response (numeric ranges, enum values, transaction reference, and that `final = 0.65 ML + 0.20 Rules + 0.15 Graph`) and **recomputes the decision itself** from admin-configured thresholds and policy rules. The AI's `recommended_action` is logged but never trusted.
- If the AI service is down, times out or returns something invalid, the configured safety policy applies (default `REVIEW_PENDING`; `ALLOW` is not selectable). The decision is recorded as `model_status = UNAVAILABLE`.

## 2. Authentication flow

1. `POST /api/auth/login` -> BCrypt (cost 12) verification with constant-effort handling for unknown users (no user enumeration).
2. Response body carries a short-lived (15 min) **HS256 JWT access token** (kept in JS memory only, never localStorage). The **refresh token** (256-bit random) is set as an **HttpOnly, SameSite=Strict, Secure (when HTTPS)** cookie scoped to `/api/auth`; only its SHA-256 hash is stored.
3. `POST /api/auth/refresh` **rotates** the refresh token. Presenting an already-rotated token is treated as theft: the entire token family is revoked and the event is audited.
4. 5 failed logins lock the account for 15 minutes. Per-IP rate limits apply (auth endpoints stricter). Password change revokes all sessions.
5. Role and account status are loaded from the database on every request, so disabling a user or changing a role takes effect immediately.

CSRF: the API is stateless and authenticated by an `Authorization` header, so classic CSRF does not apply. The only cookie-authenticated endpoints (`/refresh`, `/logout`) require `SameSite=Strict`, a CORS-restricted origin and the custom header `X-Requested-With: TrustGraph`.

## 3. Authorization model (RBAC)

| Role | Can access |
|---|---|
| CUSTOMER | `/api/wallet`, `/api/transactions`, `/api/beneficiaries`, `/api/security`, `/api/dashboard`, own profile |
| FRAUD_ANALYST | `/api/analyst/**` only (cases, notes, approve/reject, graph, beneficiary intel) |
| ADMIN | `/api/admin/**` only (users, config, rules, audit, health) - admins cannot approve transfers (separation of duties) |

Enforced in three layers: URL rules in `SecurityConfig`, `@PreAuthorize` on admin controllers, and **object-level checks** in services (a customer can only load transactions, beneficiaries, risk analyses and notifications that belong to them; foreign ids return 404). Denied attempts are written to `audit_logs` as `ACCESS_DENIED`. Frontend route guards are UX only.

## 4. Transaction authorisation workflow

`CREATED -> RISK_ANALYSIS -> ALLOWED | STEP_UP_REQUIRED | REVIEW_PENDING | BLOCKED`.

- Only `SettlementService.settle()` creates ledger entries. It refuses any status except `ALLOWED`, `STEP_UP_VERIFIED`, `APPROVED`, **and** re-verifies the evidence: a stored analysis whose decision matches, a VERIFIED single-use OTP challenge, or an APPROVED analyst case. There is no public "complete transfer" endpoint.
- At settlement it re-checks account status, transfer lock, blocked recipient and **balance under row locks** (wallets locked in id order -> no deadlocks, no overdraft, no lost update).
- Idempotency keys (unique per user) make retries safe; reuse with different parameters is rejected.
- Step-up OTP: random 6 digits, stored only as HMAC-SHA256, 5-minute expiry, 3 attempts, single use, resend limit. **Delivery is a mock** (dev mailbox); see limitations.
- Analyst approve/reject, notes, escalation and flagging are all audited. Analysts have no API that can modify a completed ledger entry.

## 5. Fraud detection workflow

Feature extraction (Java) -> AI service (XGBoost probability + Isolation-Forest anomaly + rule score + graph score) -> hybrid score 0-100 -> backend recomputes decision (thresholds + policy-rule floors, most restrictive wins) -> state machine transition -> customer/analyst explanation stored in `fraud_analysis_results`.

## 6. Data protection

- Passwords: BCrypt. Refresh tokens, device fingerprints: SHA-256. OTPs: HMAC-SHA256. None stored in plaintext; DTOs never expose hashes.
- Account numbers masked everywhere except the owner's wallet; staff graph/case views use anonymised `ACC-XXXXXXXX` ids.
- Free text rejects `<`/`>` (Bean Validation) and is sanitised again server-side; React escapes output. JPA parameterised queries prevent SQL injection.
- Logs avoid secrets and PII; unexpected errors return a reference id, not a stack trace.
- Secrets come from required environment variables; the backend fails startup when the JWT, OTP, database or AI shared secret is missing. `.env` is git-ignored. Demo seeding, the mock OTP endpoint, API docs and non-secure cookies are off in the safe configuration; the local launcher opts into demo settings explicitly.
- Security headers: CSP, `X-Frame-Options: DENY`, `X-Content-Type-Options`, `Referrer-Policy: no-referrer`, HSTS (on HTTPS).

## 7. Known limitations

- Fraud model trained on **synthetic** data; metrics are not real-world performance. Must be validated on representative data before any real use.
- OTP delivery is a **development mock**; `DEV_OTP_ENDPOINT_ENABLED` must be `false` outside local demos.
- Device id and location are **client-supplied demo signals** (no real device attestation or IP geolocation).
- Rate limiting and graph cache are **in-memory** (single instance).
- No MFA for staff, no SIEM integration, no field-level encryption at rest, no key rotation for JWT/OTP secrets.
- Backend tests are run with Maven; see [TESTING.md](TESTING.md) for the current command and integration-test requirements.

## 8. Production hardening checklist

This repository is a local/demo stack, not a production financial service. Before any public deployment, select a hosting target and configure TLS termination, public origins/API URL, managed secrets and rotation, production database credentials/TLS/encryption/backups, a real OTP provider, staff MFA, distributed rate limiting, private backend-to-AI networking, immutable audit storage, dependency/SBOM scanning, DAST/penetration testing, model governance and regulatory review as applicable. Keep `SEED_ENABLED`, `DEV_OTP_ENDPOINT_ENABLED` and `SWAGGER_ENABLED` disabled; do not expose MySQL or the AI service publicly. The synthetic-model metrics and simulated ledger are not suitable for real financial decisions.
