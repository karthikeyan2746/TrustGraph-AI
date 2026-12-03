# Testing

## Python AI service (pytest)
```bash
cd ai-service && pip install -r requirements-dev.txt
pytest -q tests          # 17 tests
```
The checked-in model artifact makes tests reproducible without regenerating the synthetic training set. To retrain explicitly, run `python training/generate_dataset.py && python training/train_model.py`.
Covers: model loading/health, Scenarios A-F (normal, unusual amount, new beneficiary, suspicious device, velocity, suspicious recipient/takeover), score-formula identity, custom/invalid thresholds, input validation (422), documented rule fallback, batch scoring, metrics, graph patterns (cycle, fan-in, pass-through, flagged proximity), anti-misleading indicators.

## Backend (JUnit 5 + Mockito + Testcontainers)
The Maven test suite runs locally with:
```bash
cd backend && mvn verify        # Java 17+, Maven 3.9+. Integration tests need Docker (skipped automatically without it).
```
On Windows with Docker Desktop's Linux engine, set the engine pipe in PowerShell before running Maven if Testcontainers does not detect Docker automatically:
```powershell
$env:DOCKER_HOST = 'npipe:////./pipe/dockerDesktopLinuxEngine'
mvn -f backend/pom.xml clean verify
```
The clean Maven verification passed all 53 tests with Docker available, including all five `ApiSecurityIntegrationTest` cases. Those integration tests are skipped automatically when Testcontainers cannot detect a Docker engine.
| Test class | Scenarios / behaviour |
|---|---|
| `DomainLogicTest` | thresholds, non-overlap validation, strictest-decision-wins, state machine forbids bypass, OTP hashing, haversine. |
| `FraudDecisionServiceTest` | AI recommendation ignored when score disagrees; policy floors; **AI unavailable never ALLOW**; out-of-range / formula-tampered / wrong-ref / unknown-action responses rejected |
| `SettlementServiceTest` | **A** balanced DEBIT/CREDIT + balances; **G** insufficient balance -> no ledger; REVIEW_PENDING/BLOCKED/REJECTED cannot settle; APPROVED needs approved case; STEP_UP_VERIFIED needs verified challenge; transfer-lock and blocked recipient re-checked; double-settle safe |
| `StepUpServiceTest` | hash-only storage, correct OTP settles, attempt limit cancels, expiry, no reuse, ownership |
| `TransferServiceTest` | **G** insufficient/reserved balance; **H** duplicate idempotency key; key reuse conflict; transfer lock; foreign beneficiary 404; REVIEW/BLOCK/STEP-UP never settle; ALLOW settles via SettlementService |
| `AnalystServiceTest` | **I** approve -> fresh settlement + audit; reject -> ledger untouched; resolved cases immutable; escalate/investigate audited |
| `ApiSecurityIntegrationTest` | **J** unauthenticated 401, customer 403 on admin/analyst APIs, no hash/refresh token in bodies, HttpOnly cookie, CSRF header, lockout (Testcontainers MySQL) |

## Frontend
```bash
cd frontend && npm ci && npm audit && npm run build
```
The GitHub Actions workflow runs the frontend audit/build, backend tests, Python dependency audit/tests, and Compose configuration validation for pushes and pull requests.

## End-to-end verification

The local Docker Compose stack has been built and smoke-tested. The Testcontainers integration test requires a Docker engine that is accessible to the Java Testcontainers client; if unavailable, it is skipped. Follow the README's local checklist for demo login and transaction scenarios.
