# Database Design

MySQL 8, schema owned by **Flyway** (`backend/src/main/resources/db/migration`). `spring.jpa.hibernate.ddl-auto=none`.
All monetary values are **simulated** INR `DECIMAL(15,2)`. No plaintext passwords, refresh tokens, OTPs, PINs, CVVs or bank credentials are ever stored.

## Design decisions

- **Double-entry ledger**: `wallet_ledger_entries` has `UNIQUE(transaction_id, entry_type)` so a transaction can have at most one DEBIT and one CREDIT; wallets have `CHECK (balance >= 0)`.
- **Idempotency**: `UNIQUE(user_id, idempotency_key)` on `transactions` is the final guard against double processing, even under concurrent requests.
- **Row-level locking**: settlement locks the transaction row and both wallet rows (`SELECT ... FOR UPDATE`, ascending id order) inside one DB transaction.
- **Audit independence**: `audit_logs.actor_id` and `authentication_events.user_id` intentionally have no foreign keys; audit writes use `REQUIRES_NEW` so they survive rollbacks and can never block business transactions.
- **Hashes only**: `refresh_tokens.token_hash` (SHA-256), `step_up_challenges.otp_hash` (HMAC-SHA256), `devices.fingerprint_hash` (SHA-256).
- **Masking**: account numbers are masked (`TG******1234`) in every API response except the owner's own wallet view; staff views use anonymised ids.

## ER overview

```mermaid
erDiagram
  roles ||--o{ users : "role_id"
  users ||--o{ wallets : "user_id"
  users ||--o{ beneficiaries : "owner_id"
  wallets ||--o{ beneficiaries : "target_wallet_id"
  users ||--o{ devices : "user_id"
  users ||--o{ transactions : "user_id"
  wallets ||--o{ transactions : "sender_wallet_id"
  wallets ||--o{ transactions : "receiver_wallet_id"
  beneficiaries ||--o{ transactions : "beneficiary_id"
  devices ||--o{ transactions : "device_id"
  transactions ||--o{ wallet_ledger_entries : "transaction_id"
  wallets ||--o{ wallet_ledger_entries : "wallet_id"
  transactions ||--o{ fraud_analysis_results : "transaction_id"
  transactions ||--o{ fraud_cases : "transaction_id"
  users ||--o{ fraud_cases : "assigned_analyst_id"
  fraud_cases ||--o{ case_notes : "case_id"
  users ||--o{ case_notes : "author_id"
  wallets ||--o{ beneficiary_risk_profiles : "wallet_id"
  users ||--o{ notifications : "user_id"
  users ||--o{ refresh_tokens : "user_id"
  transactions ||--o{ step_up_challenges : "transaction_id"
```

## Tables

| # | Table | Purpose |
|---|---|---|
| 1 | `roles` | role catalogue for RBAC (CUSTOMER, FRAUD_ANALYST, ADMIN). |
| 2 | `users` | all platform users; password stored only as BCrypt hash. |
| 3 | `wallets` | simulated wallet per customer. Balance can never go negative. |
| 4 | `beneficiaries` | saved payees of a customer (each points to an in-platform wallet). |
| 5 | `devices` | devices seen for a user (fingerprint stored only as SHA-256 hash). |
| 6 | `transactions` | every transfer attempt and its lifecycle state (state machine in backend). |
| 7 | `wallet_ledger_entries` | double-entry ledger. At most one DEBIT and one CREDIT per transaction. |
| 8 | `fraud_analysis_results` | result of the hybrid fraud analysis per transaction (explainability record). |
| 9 | `fraud_cases` | analyst investigation cases for transactions needing review. |
| 10 | `case_notes` | analyst notes attached to a case. |
| 11 | `beneficiary_risk_profiles` | TrustGraph beneficiary intelligence: risk profile per receiving wallet. |
| 12 | `notifications` | in-app security notifications for customers. |
| 13 | `authentication_events` | login / token / security events. No FK on user_id so history survives user changes. |
| 14 | `refresh_tokens` | refresh tokens (SHA-256 hash only) with rotation families; doubles as the session list. |
| 15 | `step_up_challenges` | one-time step-up challenges (OTP stored only as HMAC hash). |
| 16 | `audit_logs` | append-only audit trail. No FK on actor_id on purpose (audit must never block or vanish). |
| 17 | `system_configurations` | admin-editable runtime configuration (thresholds, AI-unavailable policy, limits). |
| 18 | `fraud_rules` | admin-configurable policy rules that set a minimum decision ("floor") on top of the AI score. |

Full column-level reference: `database/schema-documentation/SCHEMA.md`.
