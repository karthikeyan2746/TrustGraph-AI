# TrustGraph AI

**Intelligent Financial Transaction Security and Fraud Prevention Ecosystem**
*Protect Every Transaction. Detect Every Threat. Build Financial Trust.*

> **Simulation only.** All wallets, balances and transfers are simulated demo data in INR. No real money, banks, UPI or payment infrastructure is involved. The AI model is trained on **synthetic data** and must be validated on representative real-world data before any real financial use.

## Portfolio overview

TrustGraph AI is a full-stack fraud-detection **simulation** demonstrating how to combine a financial-style transaction workflow with explainable risk scoring, role-based operations, and reproducible service deployment. It is designed to run locally with Docker Compose; it is not a real banking product or a production-ready financial service.

**Engineering highlights:** an authoritative Java settlement/state-machine boundary; retry-safe transfers and balanced ledger entries; a Python XGBoost + Isolation Forest scorer combined with policy and graph signals; analyst review and audit flows; a React customer/analyst/admin workspace; and CI checks for frontend, backend, AI tests, dependency advisories, and Compose configuration.

## Run locally

On Windows, run `start-local.bat` from the project directory. On Linux/macOS/WSL, run `./start-local.sh`. Open **http://localhost:5173** after the Compose services report healthy. The launcher creates random local secrets and a local-only demo password on first run. Demo credentials and the OTP mock are deliberately restricted to the local demonstration setup; the generated `.env` is ignored by Git.

To find an existing local demo password in PowerShell, run `Get-Content .env | Select-String '^SEED_DEMO_PASSWORD='`. Demo account emails are listed below. Do not copy the password or `.env` into source control.

## 1-4. Overview, problem and objectives

Digital payment fraud (account takeover, scam payees, mule networks, rapid-fire transfers) is usually detected *after* money has moved. TrustGraph AI evaluates **every transfer before the simulated ledger is touched**, using behavioural machine learning, anomaly detection, configurable policy rules and graph analytics over account relationships, then applies **adaptive authentication**: allow, step-up verify, hold for analyst review, or block - always with a human-readable explanation.

Objectives: prevent fraudulent transfers pre-settlement; detect abnormal behaviour; detect suspicious beneficiaries and mule networks; explain every decision; adapt authentication to risk; give customers real-time alerts, analysts an investigation workspace and admins governance (thresholds, rules, audit).

## 5. Major features

- JWT auth with refresh-token **rotation + reuse detection**, BCrypt, lockout, rate limiting, strict RBAC (Customer / Fraud Analyst / Administrator) with object-level checks.
- Simulated wallet with **double-entry ledger**, row-level locking, **idempotent transfers**, no overdrafts.
- **Hybrid fraud engine**: XGBoost + Isolation Forest + rules + NetworkX graph -> 0-100 score -> ALLOW / STEP_UP_REQUIRED / REVIEW_PENDING / BLOCKED (thresholds admin-configurable).
- **TrustGraph beneficiary intelligence** (Trusted / Normal / Elevated / Suspicious / Blocked) with pre-transfer warnings and interactive network graphs.
- **Adaptive authentication**: OTP step-up (hashed, expiring, attempt-limited, single-use), analyst review queue, hard blocks.
- Customer **Security Centre** (devices, sessions, events, alerts, transfer lock, reporting), **Analyst workspace** (cases, notes, approve/reject, escalate, flag, network) and **Admin console** (users, thresholds, rules, model analytics, system health, audit logs).
- Explainability for customers *and* analysts (indicators, component scores, SHAP contributions).

## 6. Technology stack

React 18 + Vite + Tailwind + Recharts + Lucide + Axios + React Router + react-force-graph | Java 17 + Spring Boot 3.3 + Spring Security + JPA/Hibernate + Flyway + JWT + springdoc | MySQL 8 | Python 3.11+ + FastAPI + scikit-learn + XGBoost + pandas + NumPy + NetworkX + Joblib | Docker, Docker Compose, JUnit 5, Mockito, Testcontainers, pytest.

## 7. Architecture

See [docs/SYSTEM_ARCHITECTURE.md](docs/SYSTEM_ARCHITECTURE.md). Spring Boot is the sole authority for balances, ledger and state transitions; the Python service only scores, and the backend validates every AI response and recomputes the decision itself.

```
TrustGraph-AI/
├── frontend/      React SPA (26 pages: customer, analyst, admin)
├── backend/       Spring Boot API, Flyway migrations, tests
├── ai-service/    FastAPI scoring + graph service, training scripts, model artifacts, tests
├── database/      schema reference + seed-data notes
├── docs/          architecture, DB, API, AI, security, testing, Postman collection
├── scripts/       non-Docker run scripts (.sh/.bat), MySQL init
├── docker-compose.yml, .env.example, start-local.sh, start-local.bat
```

## 8. Modules

| # | Module | Where |
|---|---|---|
| 1 | Authentication & accounts | `AuthService`, `SecurityConfig`, `/login` `/register` |
| 2 | Simulated wallet + ledger | `WalletService`, `SettlementService`, Wallet page |
| 3 | AI fraud engine | `ai-service/`, `fraud/` package |
| 4 | Beneficiary intelligence | `BeneficiaryRiskService`, `GraphService`, network pages |
| 5 | Adaptive authentication | `StepUpService`, state machine |
| 6 | Customer security centre | `SecurityCentreService`, Security page |
| 7 | Analyst dashboard | `AnalystService`, `/analyst/*` |
| 8 | Admin dashboard | `AdminService`, `/admin/*` |

## 9-11. AI/ML methodology, risk scoring, graph analytics

Documented in [docs/AI_MODEL_DOCUMENTATION.md](docs/AI_MODEL_DOCUMENTATION.md).

`Final = 0.65 x ML + 0.20 x Rules + 0.15 x Graph`, all 0-100; ML = 0.75 x XGBoost probability + 0.25 x Isolation-Forest anomaly. Bands: **0-34 Low/ALLOW - 35-59 Medium/STEP_UP_REQUIRED - 60-79 High/REVIEW_PENDING - 80-100 Critical/BLOCKED** (configurable, validated non-overlapping). Admin policy rules (max single transfer, new-beneficiary large transfer, velocity, daily limit, risky/blocked recipient) can only *raise* a decision. If the AI service is unavailable the configured safety policy applies (default **REVIEW_PENDING**, never ALLOW).

Graph analytics (NetworkX): circular transfers, fan-in/fan-out, pass-through mules, proximity to flagged accounts, dense clusters.

## 12-13. Database and API

[docs/DATABASE_DESIGN.md](docs/DATABASE_DESIGN.md) (18 tables via Flyway) - [docs/API_DOCUMENTATION.md](docs/API_DOCUMENTATION.md) (62 endpoints) - Swagger UI (local development only; disabled by default) - Postman collection in `docs/`.

## 14-17. Prerequisites, install, configuration, Docker

**Prerequisites:** Docker Desktop (recommended) - or Java 17+, Maven 3.9+, Node 20.19+/22.12+, Python 3.11+, MySQL 8.

```bash
./start-local.sh          # Linux/macOS/WSL/Git-Bash   (Windows: start-local.bat)
```
On first run it creates `.env` with **randomly generated** secrets and a local-only demo password, then runs `docker compose up --build -d`. The launcher explicitly enables demo users, the mock OTP inbox, and local API docs for development. The example environment file and Compose defaults keep those features off. Order is enforced by health checks: MySQL -> AI service -> backend (Flyway + optional seed) -> frontend.

| Service | URL |
|---|---|
| Frontend | http://localhost:5173 |
| Spring Boot API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html (local launcher only) |
| Python AI service | http://localhost:8000 |
| MySQL | localhost:3307 (Docker host port; configurable with `MYSQL_HOST_PORT`) |

Configuration: copy `.env.example` -> `.env` manually if you prefer; replace every `CHANGE_ME` value with a unique secret. This safe template disables demo seeding, the mock OTP endpoint and API docs. Never commit `.env`. The launch scripts generate an environment file only when one does not already exist; an existing `.env` keeps its own settings.

The Compose stack binds its published ports to `127.0.0.1` by default. The `start-local` scripts deliberately enable demo-only features for local development. They do not configure TLS, production OTP delivery, managed secrets, backups, or deployment-specific monitoring; do not expose this simulation as a production financial service.

## 18. Non-Docker setup

1. MySQL: replace both `CHANGE_ME_DB_PASSWORD` values in `scripts/init-mysql.sql` with a unique strong password, run the script as MySQL root, and keep the password for the backend.
2. Set `DB_PASSWORD`, a random `JWT_SECRET` (at least 32 bytes), a random `OTP_SECRET`, and `AI_INTERNAL_API_KEY` in the environment. The AI key must be identical for the backend and AI service. For local HTTP development only, set `COOKIE_SECURE=false`; use `COOKIE_SECURE=true` behind HTTPS. Demo seeding, the mock OTP endpoint and API docs stay off unless explicitly enabled.
3. AI service: start `scripts/run-ai.sh` (or `.bat`) with `AI_INTERNAL_API_KEY` set -> http://localhost:8000.
4. Backend: start `scripts/run-backend.sh` (or `.bat`) with the required secrets set; Flyway creates the schema.
5. Frontend: start `scripts/run-frontend.sh` (or `.bat`) -> http://localhost:5173. For local demos only, explicitly enable seeding and the mock OTP endpoint and set `SEED_DEMO_PASSWORD` before starting the backend. Demo passwords are never compiled into the frontend.

## 19. Demo logins (development only)

Seeded only on an empty database when `SEED_ENABLED=true`; the Windows/Linux local launchers turn this on for local demos. **All demo accounts share the password in `.env` -> `SEED_DEMO_PASSWORD`** (random per install; printed by `start-local`). The development login page has email-only shortcuts; no password is bundled into frontend assets.

| Role | Email | Notes |
|---|---|---|
| Customer | `alice@trustgraph.demo` | account `TG1000000001`, saved beneficiaries Bob (trusted) and "Rajesh T." (flagged) |
| Customer | `bob@trustgraph.demo` | `TG1000000002`, trusted recipient |
| Customer | `carol@`, `dev@` ... `@trustgraph.demo` | `TG1000000003`, `TG1000000004`, ... |
| Fraud analyst | `analyst@trustgraph.demo` | 3 open review cases pre-seeded |
| Administrator | `admin@trustgraph.demo` | |

## 20. Demo scenarios

Sign in as Alice. The "expected" column describes the checked-in model trained on synthetic data; it is illustrative, not evidence of real-world fraud performance. Policy-rule effects come from the default rules.

| Scenario | Steps | Expected |
|---|---|---|
| **A** Normal | Send Money -> Bob, 1000 | score ~3, **ALLOW**, ledger DEBIT+CREDIT, receipt |
| **B** Unusual amount | Bob, 45,000 | score ~59 -> **STEP_UP** (local demo only: use the "DEV-ONLY mock inbox" button); try 52,000 to trigger the max-transfer rule -> **REVIEW** |
| **C** New beneficiary | Beneficiaries -> add `TG1000000003` (Carol), then send 20,000 | score ~74 -> **REVIEW_PENDING** (new-beneficiary rule also requires >= step-up) |
| **D** Suspicious device | Send Money -> Demo simulator: *Unrecognised device* + *Dubai*, Bob 8,000 | score ~76 -> **REVIEW_PENDING**, indicators list device/location |
| **E** Rapid transfers | Send 500 to Bob four times within 5 min | 4th is held by the velocity rule -> **REVIEW_PENDING** (model alone scores it ~21 - the policy layer escalates) |
| **F** Suspicious recipient | Send 500 to "Rajesh T." | beneficiary warning shown first; score ~71 -> **REVIEW_PENDING** (5,000 -> **BLOCKED**) |
| **G** Insufficient balance | Send more than your available balance | rejected, no transaction, no ledger entries |
| **H** Duplicate request | resubmit with the same idempotency key (Postman collection / API) | original result returned, `duplicate: true`, no second transfer |
| **I** Analyst review | sign in as analyst -> Investigation -> open case -> Approve/Reject | approval re-checks balance/account then settles; rejection leaves ledger unchanged; audit entries written |
| **J** Unauthorised | call `/api/admin/dashboard` with a customer token | 403, `ACCESS_DENIED` in Audit Logs |

## 21-22. Testing and model training

See [docs/TESTING.md](docs/TESTING.md). Quick commands:
```bash
cd ai-service && pip install -r requirements-dev.txt && pytest -q tests
cd backend && mvn verify                                # JUnit/Mockito; Testcontainers needs Docker
cd frontend && npm run build                            # production build
cd ai-service && python training/generate_dataset.py && python training/train_model.py && python training/evaluate_model.py
```

## 23. Screenshots

Capture screenshots after running the demo and add them under `docs/screenshots/` before publishing a portfolio copy. Avoid screenshots containing passwords, tokens, or other local secrets.

## 24. Security considerations

See [docs/SECURITY.md](docs/SECURITY.md): architecture, auth flow, RBAC, authorisation workflow, data protection, limitations and a production hardening checklist.

## 25. Limitations and future work

**Limitations:** synthetic training data (metrics are not real-world evidence); mock OTP delivery; client-supplied device/location demo signals; in-memory rate limiter and graph cache; no staff MFA; single-node design; no TLS termination or managed production secrets included in the local Compose stack. A successful build or dependency audit does not make this a production financial service.
**Future:** real OTP/SMS/push provider, device attestation + IP geolocation, Redis rate limiting, model drift monitoring and retraining pipeline on governed real data, case SLAs and assignment, graph database for large networks, notification channels (email/SMS/WebSocket).

## Manual verification checklist (first run)

1. `mvn -f backend verify` compiles and runs the backend tests (Testcontainers needs a Docker engine available to its Java client).
2. `./start-local.sh`; wait for `docker compose ps` to show all four services healthy.
3. Open http://localhost:5173, sign in with a local demo account (credentials are in `.env`), walk through scenarios A-J above.
4. The local launcher enables Swagger/OpenAPI docs only for development; set `SWAGGER_ENABLED=true` in `.env` if using an existing environment file.
5. As admin, change thresholds and confirm an entry appears in Audit Logs.
