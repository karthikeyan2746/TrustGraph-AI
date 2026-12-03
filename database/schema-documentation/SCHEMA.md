# Schema reference (generated from V1__schema.sql)

## roles

role catalogue for RBAC (CUSTOMER, FRAUD_ANALYST, ADMIN).

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `name VARCHAR(30) NOT NULL UNIQUE` |

## users

all platform users; password stored only as BCrypt hash.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `email VARCHAR(190) NOT NULL UNIQUE` |
| `full_name VARCHAR(120) NOT NULL` |
| `password_hash VARCHAR(100) NOT NULL` |
| `role_id BIGINT NOT NULL` |
| `status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'` |
| `home_city VARCHAR(40) NOT NULL DEFAULT 'Coimbatore'` |
| `failed_login_count INT NOT NULL DEFAULT 0` |
| `locked_until DATETIME(3) NULL` |
| `transfers_disabled BOOLEAN NOT NULL DEFAULT FALSE` |
| `created_at DATETIME(3) NOT NULL` |
| `updated_at DATETIME(3) NOT NULL` |

Foreign keys: `role_id` -> `roles`

Indexes: `idx_users_role(role_id)`

## wallets

simulated wallet per customer. Balance can never go negative.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `user_id BIGINT NOT NULL UNIQUE` |
| `account_number VARCHAR(20) NOT NULL UNIQUE` |
| `balance DECIMAL(15,2) NOT NULL DEFAULT 0.00` |
| `currency VARCHAR(3) NOT NULL DEFAULT 'INR'` |
| `created_at DATETIME(3) NOT NULL` |

Foreign keys: `user_id` -> `users`

## beneficiaries

saved payees of a customer (each points to an in-platform wallet).

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `owner_id BIGINT NOT NULL` |
| `target_wallet_id BIGINT NOT NULL` |
| `nickname VARCHAR(60) NOT NULL` |
| `status VARCHAR(15) NOT NULL DEFAULT 'ACTIVE'` |
| `created_at DATETIME(3) NOT NULL` |

Foreign keys: `owner_id` -> `users`, `target_wallet_id` -> `wallets`

Indexes: `uq_ben_owner_wallet(owner_id, target_wallet_id)`, `idx_ben_wallet(target_wallet_id)`

## devices

devices seen for a user (fingerprint stored only as SHA-256 hash).

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `user_id BIGINT NOT NULL` |
| `fingerprint_hash VARCHAR(64) NOT NULL` |
| `label VARCHAR(160) NOT NULL` |
| `first_seen DATETIME(3) NOT NULL` |
| `last_seen DATETIME(3) NOT NULL` |
| `use_count INT NOT NULL DEFAULT 0` |

Foreign keys: `user_id` -> `users`

Indexes: `uq_dev_user_fp(user_id, fingerprint_hash)`

## transactions

every transfer attempt and its lifecycle state (state machine in backend).

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `reference VARCHAR(30) NOT NULL UNIQUE` |
| `user_id BIGINT NOT NULL` |
| `idempotency_key VARCHAR(80) NOT NULL` |
| `sender_wallet_id BIGINT NOT NULL` |
| `receiver_wallet_id BIGINT NOT NULL` |
| `beneficiary_id BIGINT NULL` |
| `amount DECIMAL(15,2) NOT NULL` |
| `note VARCHAR(140) NULL` |
| `status VARCHAR(25) NOT NULL` |
| `device_id BIGINT NULL` |
| `ip_address VARCHAR(45) NULL` |
| `sim_location VARCHAR(40) NULL` |
| `risk_score DECIMAL(5,2) NULL` |
| `risk_level VARCHAR(10) NULL` |
| `decision VARCHAR(25) NULL` |
| `failure_reason VARCHAR(200) NULL` |
| `reported_suspicious BOOLEAN NOT NULL DEFAULT FALSE` |
| `seed_data BOOLEAN NOT NULL DEFAULT FALSE` |
| `created_at DATETIME(3) NOT NULL` |
| `updated_at DATETIME(3) NOT NULL` |
| `completed_at DATETIME(3) NULL` |

Foreign keys: `user_id` -> `users`, `sender_wallet_id` -> `wallets`, `receiver_wallet_id` -> `wallets`, `beneficiary_id` -> `beneficiaries`, `device_id` -> `devices`

Indexes: `uq_tx_idem(user_id, idempotency_key)`, `idx_tx_sender_created(sender_wallet_id, created_at)`, `idx_tx_receiver_created(receiver_wallet_id, created_at)`, `idx_tx_status(status)`, `idx_tx_created(created_at)`

## wallet_ledger_entries

double-entry ledger. At most one DEBIT and one CREDIT per transaction.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `transaction_id BIGINT NOT NULL` |
| `wallet_id BIGINT NOT NULL` |
| `entry_type VARCHAR(6) NOT NULL` |
| `amount DECIMAL(15,2) NOT NULL` |
| `balance_after DECIMAL(15,2) NOT NULL` |
| `created_at DATETIME(3) NOT NULL` |

Foreign keys: `transaction_id` -> `transactions`, `wallet_id` -> `wallets`

Indexes: `uq_led_tx_type(transaction_id, entry_type)`, `idx_led_wallet_created(wallet_id, created_at)`

## fraud_analysis_results

result of the hybrid fraud analysis per transaction (explainability record).

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `transaction_id BIGINT NOT NULL UNIQUE` |
| `features_json TEXT NULL` |
| `fraud_probability DECIMAL(6,4) NOT NULL DEFAULT 0` |
| `anomaly_score DECIMAL(6,4) NOT NULL DEFAULT 0` |
| `graph_risk DECIMAL(5,2) NOT NULL DEFAULT 0` |
| `rule_risk DECIMAL(5,2) NOT NULL DEFAULT 0` |
| `ml_risk DECIMAL(5,2) NOT NULL DEFAULT 0` |
| `final_score DECIMAL(5,2) NOT NULL` |
| `risk_level VARCHAR(10) NOT NULL` |
| `decision VARCHAR(25) NOT NULL` |
| `ai_recommended_action VARCHAR(25) NULL` |
| `indicators_json TEXT NULL` |
| `contributions_json TEXT NULL` |
| `policy_hits_json TEXT NULL` |
| `thresholds VARCHAR(40) NULL` |
| `model_version VARCHAR(60) NULL` |
| `model_status VARCHAR(20) NOT NULL` |
| `created_at DATETIME(3) NOT NULL` |

Foreign keys: `transaction_id` -> `transactions`

Indexes: `idx_far_level(risk_level)`, `idx_far_created(created_at)`

## fraud_cases

analyst investigation cases for transactions needing review.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `transaction_id BIGINT NOT NULL UNIQUE` |
| `status VARCHAR(15) NOT NULL` |
| `assigned_analyst_id BIGINT NULL` |
| `escalated BOOLEAN NOT NULL DEFAULT FALSE` |
| `investigated BOOLEAN NOT NULL DEFAULT FALSE` |
| `investigated_at DATETIME(3) NULL` |
| `resolution VARCHAR(255) NULL` |
| `created_at DATETIME(3) NOT NULL` |
| `resolved_at DATETIME(3) NULL` |

Foreign keys: `transaction_id` -> `transactions`, `assigned_analyst_id` -> `users`

Indexes: `idx_case_status(status)`

## case_notes

analyst notes attached to a case.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `case_id BIGINT NOT NULL` |
| `author_id BIGINT NOT NULL` |
| `note VARCHAR(1000) NOT NULL` |
| `created_at DATETIME(3) NOT NULL` |

Foreign keys: `case_id` -> `fraud_cases`, `author_id` -> `users`

## beneficiary_risk_profiles

TrustGraph beneficiary intelligence: risk profile per receiving wallet.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `wallet_id BIGINT NOT NULL UNIQUE` |
| `risk_score DECIMAL(5,2) NOT NULL DEFAULT 0` |
| `risk_level VARCHAR(20) NOT NULL DEFAULT 'NORMAL'` |
| `account_age_days INT NOT NULL DEFAULT 0` |
| `incoming_count INT NOT NULL DEFAULT 0` |
| `outgoing_count INT NOT NULL DEFAULT 0` |
| `suspicious_count INT NOT NULL DEFAULT 0` |
| `fraud_reports INT NOT NULL DEFAULT 0` |
| `flagged BOOLEAN NOT NULL DEFAULT FALSE` |
| `flag_reason VARCHAR(255) NULL` |
| `blocked BOOLEAN NOT NULL DEFAULT FALSE` |
| `graph_risk DECIMAL(5,2) NOT NULL DEFAULT 0` |
| `factors_json TEXT NULL` |
| `updated_at DATETIME(3) NOT NULL` |

Foreign keys: `wallet_id` -> `wallets`

Indexes: `idx_brp_level(risk_level)`

## notifications

in-app security notifications for customers.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `user_id BIGINT NOT NULL` |
| `type VARCHAR(40) NOT NULL` |
| `severity VARCHAR(10) NOT NULL` |
| `title VARCHAR(120) NOT NULL` |
| `message VARCHAR(500) NOT NULL` |
| `transaction_id BIGINT NULL` |
| `acknowledged BOOLEAN NOT NULL DEFAULT FALSE` |
| `created_at DATETIME(3) NOT NULL` |

Foreign keys: `user_id` -> `users`

Indexes: `idx_notif_user_created(user_id, created_at)`

## authentication_events

login / token / security events. No FK on user_id so history survives user changes.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `user_id BIGINT NULL` |
| `email VARCHAR(190) NULL` |
| `event_type VARCHAR(30) NOT NULL` |
| `success BOOLEAN NOT NULL` |
| `ip_address VARCHAR(45) NULL` |
| `user_agent VARCHAR(255) NULL` |
| `created_at DATETIME(3) NOT NULL` |

Indexes: `idx_ae_user_created(user_id, created_at)`, `idx_ae_type_created(event_type, created_at)`

## refresh_tokens

refresh tokens (SHA-256 hash only) with rotation families; doubles as the session list.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `user_id BIGINT NOT NULL` |
| `token_hash VARCHAR(64) NOT NULL UNIQUE` |
| `family_id VARCHAR(36) NOT NULL` |
| `expires_at DATETIME(3) NOT NULL` |
| `revoked BOOLEAN NOT NULL DEFAULT FALSE` |
| `ip_address VARCHAR(45) NULL` |
| `user_agent VARCHAR(255) NULL` |
| `created_at DATETIME(3) NOT NULL` |
| `last_used_at DATETIME(3) NULL` |

Foreign keys: `user_id` -> `users`

Indexes: `idx_rt_user(user_id)`, `idx_rt_family(family_id)`

## step_up_challenges

one-time step-up challenges (OTP stored only as HMAC hash).

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `transaction_id BIGINT NOT NULL` |
| `otp_hash VARCHAR(64) NOT NULL` |
| `expires_at DATETIME(3) NOT NULL` |
| `attempts INT NOT NULL DEFAULT 0` |
| `max_attempts INT NOT NULL DEFAULT 3` |
| `status VARCHAR(15) NOT NULL` |
| `created_at DATETIME(3) NOT NULL` |
| `verified_at DATETIME(3) NULL` |

Foreign keys: `transaction_id` -> `transactions`

Indexes: `idx_suc_tx(transaction_id)`

## audit_logs

append-only audit trail. No FK on actor_id on purpose (audit must never block or vanish).

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `actor_id BIGINT NULL` |
| `actor_email VARCHAR(190) NULL` |
| `actor_role VARCHAR(30) NULL` |
| `action VARCHAR(60) NOT NULL` |
| `entity_type VARCHAR(40) NULL` |
| `entity_id VARCHAR(40) NULL` |
| `details TEXT NULL` |
| `ip_address VARCHAR(45) NULL` |
| `created_at DATETIME(3) NOT NULL` |

Indexes: `idx_audit_created(created_at)`, `idx_audit_action(action)`, `idx_audit_actor(actor_id)`

## system_configurations

admin-editable runtime configuration (thresholds, AI-unavailable policy, limits).

| Column definition |
|---|
| `config_key VARCHAR(80) PRIMARY KEY` |
| `config_value VARCHAR(255) NOT NULL` |
| `updated_by VARCHAR(190) NULL` |
| `updated_at DATETIME(3) NOT NULL` |

## fraud_rules

admin-configurable policy rules that set a minimum decision ("floor") on top of the AI score.

| Column definition |
|---|
| `id BIGINT AUTO_INCREMENT PRIMARY KEY` |
| `code VARCHAR(40) NOT NULL UNIQUE` |
| `name VARCHAR(100) NOT NULL` |
| `description VARCHAR(255) NOT NULL` |
| `enabled BOOLEAN NOT NULL DEFAULT TRUE` |
| `threshold_value DECIMAL(15,2) NOT NULL DEFAULT 0` |
| `min_action VARCHAR(25) NOT NULL` |
| `updated_at DATETIME(3) NOT NULL` |
