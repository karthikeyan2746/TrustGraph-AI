# Seed data

Seed data is created by the backend class `config/DemoDataSeeder` (enabled with `SEED_ENABLED=true`, runs once on an empty database).
It is generated programmatically rather than as static SQL so that:

- passwords are BCrypt-hashed from `SEED_DEMO_PASSWORD` (or randomly generated and printed once) - no hash or password is stored in the repo;
- balances, ledger entries and `balance_after` values are computed consistently in chronological order;
- the data is deterministic (`Random(42)`) apart from timestamps relative to "now".

Reference data (roles, default thresholds, default fraud rules) is in Flyway migration `V2__reference_data.sql`.

## What is seeded

| Item | Details |
|---|---|
| Staff | `admin@trustgraph.demo`, `analyst@trustgraph.demo` |
| Customers | alice (TG1000000001), bob (TG1000000002), carol (TG1000000003), dev (TG1000000004), priya, vikram, meera, suresh, anita, rahul (`@trustgraph.demo`) |
| Mule ring | Quick Remit Traders, Swift Pay Services, Lucky Trade Company (fan-in, pass-through, circular transfers) |
| Flagged account | Rajesh Trader (TG9000000009) - already saved as a beneficiary of Alice ("Rajesh T.") for Scenario F |
| History | ~30 days of simulated transfers; completed ones have balanced DEBIT/CREDIT ledger entries |
| Cases | 3 open REVIEW_PENDING cases, 2 rejected, 1 approved; 2 blocked transfers |
| Trusted device | each demo customer has device id `demo-device-<name>` (the login page quick-fill sets it) |

Seeded transactions are labelled `seed_data = TRUE`, `model_status = SEEDED` and their analysis scores are illustrative, not model output.
