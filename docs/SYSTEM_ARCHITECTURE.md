# System Architecture

Three independently maintainable applications plus MySQL.

| Component | Tech | Responsibility | Port |
|---|---|---|---|
| `frontend/` | React 18, Vite, Tailwind, Recharts, react-force-graph, Axios | Customer, analyst and admin UIs (UX-only route guards) | 5173 |
| `backend/` | Java 17, Spring Boot 3.3, Security, JPA, Flyway, JWT | **Authoritative** auth, RBAC, wallet, ledger, state machine, orchestration, audit | 8080 |
| `ai-service/` | Python, FastAPI, XGBoost, scikit-learn, NetworkX | Fraud probability, anomaly score, rule score, graph analytics, model metrics | 8000 |
| MySQL 8 | InnoDB | System of record | 3306 |

```mermaid
sequenceDiagram
  participant U as Customer (React)
  participant B as Spring Boot
  participant D as MySQL
  participant A as AI service
  U->>B: POST /transactions/transfer (idempotencyKey)
  B->>D: tx1: validate, reserve check, INSERT CREATED
  B->>D: tx2: RISK_ANALYSIS, build 17 features, policy rules
  B->>A: POST /fraud/score (no DB transaction held)
  A-->>B: scores + indicators (validated, never trusted)
  B->>D: tx3: store analysis, recompute decision, transition state
  alt ALLOW
    B->>D: settle (row locks, re-checks, DEBIT+CREDIT)
  else STEP_UP_REQUIRED
    B-->>U: OTP challenge (hash stored)
  else REVIEW_PENDING
    B->>D: create fraud case for analysts
  else BLOCKED
    B-->>U: blocked + explanation
  end
```

## Backend packages
`config` (security, OpenAPI, seeder) - `security` (JWT, filters, rate limit) - `controller` - `service` (auth, wallet, analyst, admin, analytics) - `transaction` (transfer orchestration, settlement, step-up) - `fraud` (AI client, feature extraction, rule engine, decision, graph) - `beneficiary` (risk intelligence) - `notification` - `audit` - `domain` (framework-free policy, state machine, OTP hashing, geo) - `repository` - `entity` - `dto` - `mapper` - `exception` - `validation`.

## Key design choices
- **Network calls never run inside DB transactions** (three short transactions around the AI call).
- **Fail-safe AI policy**: unavailable/invalid AI never maps to ALLOW; configurable via `ai.unavailable.action`.
- **Hybrid score**: `Final = 0.65*ML + 0.20*Rules + 0.15*Graph`; ML = `0.75*XGBoost + 0.25*IsolationForest`. Admin policy rules can only raise a decision.
- **Graph intelligence** is computed by NetworkX over real platform transfers (cached 60 s) and feeds both transaction scoring and beneficiary risk profiles.
- **Shared feature schema**: `backend/.../FeatureExtractor` and `ai-service/app/features.py` define the same 17 names/units; the backend clamps values to the AI schema ranges.
