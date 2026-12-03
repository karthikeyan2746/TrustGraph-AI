# API Documentation

Interactive OpenAPI/Swagger UI: **http://localhost:8080/swagger-ui/index.html** (spec JSON: `/v3/api-docs`, importable into Postman via *Import > Link*). These endpoints are disabled by default; enable `SWAGGER_ENABLED=true` only for local development.
A ready-made Postman collection is in `docs/TrustGraph_AI.postman_collection.json`.

## Conventions

- All responses use the envelope `{ "success": true, "data": ..., "message": ..., "timestamp": ... }`; errors use `{ "success": false, "error": { "code", "message", "details" } }`.
- Lists are paged: `?page=0&size=10` -> `{ content, page, size, totalElements, totalPages }`.
- Authentication: `Authorization: Bearer <access token>` (15 min). The refresh token is an HttpOnly `SameSite=Strict` cookie scoped to `/api/auth`; `POST /api/auth/refresh` and `/logout` additionally require the header `X-Requested-With: TrustGraph`.
- Optional demo signals: `X-Device-Id` (device fingerprint source) and `X-Sim-Location` (simulated city, e.g. `Mumbai`).
- Money is `DECIMAL(15,2)` in INR and always SIMULATED.
- `POST /api/transactions/transfer` requires an `idempotencyKey` in the body; replays return HTTP 200 with `duplicate: true`.

## Endpoints

| Area | Method | Path | Access |
|---|---|---|---|
| Administration | GET | `/api/admin/dashboard` | ADMIN |
| Administration | GET | `/api/admin/fraud-analytics` | ADMIN |
| Administration | GET | `/api/admin/users` | ADMIN |
| Administration | POST | `/api/admin/users` | ADMIN |
| Administration | PUT | `/api/admin/users/{id}/status` | ADMIN |
| Administration | POST | `/api/admin/users/{id}/unlock` | ADMIN |
| Administration | GET | `/api/admin/fraud-configuration` | ADMIN |
| Administration | PUT | `/api/admin/fraud-configuration` | ADMIN |
| Administration | PUT | `/api/admin/fraud-rules/{id}` | ADMIN |
| Administration | GET | `/api/admin/beneficiary-risk` | ADMIN |
| Administration | POST | `/api/admin/beneficiary-risk/{walletRef}` | ADMIN |
| Administration | GET | `/api/admin/model-performance` | ADMIN |
| Administration | GET | `/api/admin/system-health` | ADMIN |
| Administration | GET | `/api/admin/audit-logs` | ADMIN |
| Fraud analyst | GET | `/api/analyst/overview` | FRAUD_ANALYST |
| Fraud analyst | GET | `/api/analyst/cases` | FRAUD_ANALYST |
| Fraud analyst | GET | `/api/analyst/cases/{id}` | FRAUD_ANALYST |
| Fraud analyst | POST | `/api/analyst/cases/{id}/approve` | FRAUD_ANALYST |
| Fraud analyst | POST | `/api/analyst/cases/{id}/reject` | FRAUD_ANALYST |
| Fraud analyst | POST | `/api/analyst/cases/{id}/notes` | FRAUD_ANALYST |
| Fraud analyst | POST | `/api/analyst/cases/{id}/investigated` | FRAUD_ANALYST |
| Fraud analyst | POST | `/api/analyst/cases/{id}/escalate` | FRAUD_ANALYST |
| Fraud analyst | POST | `/api/analyst/beneficiaries/{walletRef}/flag` | FRAUD_ANALYST |
| Fraud analyst | GET | `/api/analyst/beneficiaries` | FRAUD_ANALYST |
| Fraud analyst | GET | `/api/analyst/graph` | FRAUD_ANALYST |
| Authentication | POST | `/api/auth/register` | public |
| Authentication | POST | `/api/auth/login` | public |
| Authentication | POST | `/api/auth/refresh` | public |
| Authentication | POST | `/api/auth/logout` | public |
| Authentication | GET | `/api/auth/me` | any signed-in user |
| Authentication | GET | `/api/auth/sessions` | any signed-in user |
| Authentication | DELETE | `/api/auth/sessions/{id}` | any signed-in user |
| Beneficiaries | POST | `/api/beneficiaries` | CUSTOMER |
| Beneficiaries | GET | `/api/beneficiaries` | CUSTOMER |
| Beneficiaries | GET | `/api/beneficiaries/{id}` | CUSTOMER |
| Beneficiaries | DELETE | `/api/beneficiaries/{id}` | CUSTOMER |
| Beneficiaries | GET | `/api/beneficiaries/graph` | CUSTOMER |
| Customer dashboard | GET | `/api/dashboard` | CUSTOMER |
| Dev tools (disabled by default) | GET | `/api/dev/otp/{reference}` | CUSTOMER |
| Dev tools (disabled by default) | GET | `/api/dev/status` | CUSTOMER |
| Profile | GET | `/api/profile` | any signed-in user |
| Profile | PUT | `/api/profile` | any signed-in user |
| Profile | POST | `/api/profile/password` | any signed-in user |
| Profile | GET | `/api/profile/cities` | any signed-in user |
| Security Centre | GET | `/api/security/overview` | CUSTOMER |
| Security Centre | GET | `/api/security/events` | CUSTOMER |
| Security Centre | GET | `/api/security/devices` | CUSTOMER |
| Security Centre | GET | `/api/security/notifications` | CUSTOMER |
| Security Centre | POST | `/api/security/notifications/{id}/ack` | CUSTOMER |
| Security Centre | POST | `/api/security/report-transaction` | CUSTOMER |
| Security Centre | POST | `/api/security/transfer-lock` | CUSTOMER |
| Transactions | POST | `/api/transactions/transfer` | CUSTOMER |
| Transactions | GET | `/api/transactions` | CUSTOMER |
| Transactions | GET | `/api/transactions/pending` | CUSTOMER |
| Transactions | GET | `/api/transactions/{id}` | CUSTOMER |
| Transactions | GET | `/api/transactions/{id}/risk` | CUSTOMER |
| Transactions | GET | `/api/transactions/{id}/receipt` | CUSTOMER |
| Transactions | POST | `/api/transactions/{id}/step-up` | CUSTOMER |
| Transactions | POST | `/api/transactions/{id}/step-up/resend` | CUSTOMER |
| Wallet (simulated) | GET | `/api/wallet` | CUSTOMER |
| Wallet (simulated) | GET | `/api/wallet/balance` | CUSTOMER |
| Wallet (simulated) | GET | `/api/wallet/ledger` | CUSTOMER |

## Transaction statuses

`CREATED -> RISK_ANALYSIS -> ALLOWED | STEP_UP_REQUIRED | REVIEW_PENDING | BLOCKED`; `ALLOWED -> COMPLETED`; `STEP_UP_REQUIRED -> STEP_UP_VERIFIED -> COMPLETED`; `REVIEW_PENDING -> APPROVED -> COMPLETED` or `REJECTED`; failures end in `FAILED`.

## Common error codes

`VALIDATION_ERROR`, `UNAUTHENTICATED`, `FORBIDDEN`, `NOT_FOUND`, `INSUFFICIENT_BALANCE`, `TRANSFERS_DISABLED`, `IDEMPOTENCY_KEY_REUSED`, `INVALID_OTP`, `OTP_EXPIRED`, `TOO_MANY_ATTEMPTS`, `ACCOUNT_LOCKED` (HTTP 423), `RATE_LIMITED` (429), `NOT_AUTHORISED` (settlement refused), `BENEFICIARY_BLOCKED`.

## Python AI service (internal)

Protected by the `X-Internal-Key` header (shared secret). FastAPI docs are disabled by default; `SWAGGER_ENABLED=true` enables them for local development at http://localhost:8000/docs.

| Method | Path | Purpose |
|---|---|---|
| GET | `/health` | liveness + model status |
| POST | `/api/v1/fraud/score` | hybrid score for one transaction |
| POST | `/api/v1/fraud/batch-score` | up to 500 transactions |
| POST | `/api/v1/graph/analyze` | NetworkX graph analysis of transfer edges |
| GET | `/api/v1/model/metrics` | persisted evaluation metrics |
