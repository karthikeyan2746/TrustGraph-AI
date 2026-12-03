-- TrustGraph AI schema. All money is SIMULATED demo data (INR).

-- Purpose: role catalogue for RBAC (CUSTOMER, FRAUD_ANALYST, ADMIN).
CREATE TABLE roles (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(30) NOT NULL UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: all platform users; password stored only as BCrypt hash.
CREATE TABLE users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(190) NOT NULL UNIQUE,
  full_name VARCHAR(120) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role_id BIGINT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  home_city VARCHAR(40) NOT NULL DEFAULT 'Coimbatore',
  failed_login_count INT NOT NULL DEFAULT 0,
  locked_until DATETIME(3) NULL,
  transfers_disabled BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME(3) NOT NULL,
  updated_at DATETIME(3) NOT NULL,
  CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(id),
  INDEX idx_users_role (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: simulated wallet per customer. Balance can never go negative.
CREATE TABLE wallets (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL UNIQUE,
  account_number VARCHAR(20) NOT NULL UNIQUE,
  balance DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  currency VARCHAR(3) NOT NULL DEFAULT 'INR',
  created_at DATETIME(3) NOT NULL,
  CONSTRAINT fk_wallet_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT chk_wallet_balance CHECK (balance >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: saved payees of a customer (each points to an in-platform wallet).
CREATE TABLE beneficiaries (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  owner_id BIGINT NOT NULL,
  target_wallet_id BIGINT NOT NULL,
  nickname VARCHAR(60) NOT NULL,
  status VARCHAR(15) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(3) NOT NULL,
  CONSTRAINT fk_ben_owner FOREIGN KEY (owner_id) REFERENCES users(id),
  CONSTRAINT fk_ben_wallet FOREIGN KEY (target_wallet_id) REFERENCES wallets(id),
  UNIQUE KEY uq_ben_owner_wallet (owner_id, target_wallet_id),
  INDEX idx_ben_wallet (target_wallet_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: devices seen for a user (fingerprint stored only as SHA-256 hash).
CREATE TABLE devices (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  fingerprint_hash VARCHAR(64) NOT NULL,
  label VARCHAR(160) NOT NULL,
  first_seen DATETIME(3) NOT NULL,
  last_seen DATETIME(3) NOT NULL,
  use_count INT NOT NULL DEFAULT 0,
  CONSTRAINT fk_dev_user FOREIGN KEY (user_id) REFERENCES users(id),
  UNIQUE KEY uq_dev_user_fp (user_id, fingerprint_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: every transfer attempt and its lifecycle state (state machine in backend).
CREATE TABLE transactions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  reference VARCHAR(30) NOT NULL UNIQUE,
  user_id BIGINT NOT NULL,
  idempotency_key VARCHAR(80) NOT NULL,
  sender_wallet_id BIGINT NOT NULL,
  receiver_wallet_id BIGINT NOT NULL,
  beneficiary_id BIGINT NULL,
  amount DECIMAL(15,2) NOT NULL,
  note VARCHAR(140) NULL,
  status VARCHAR(25) NOT NULL,
  device_id BIGINT NULL,
  ip_address VARCHAR(45) NULL,
  sim_location VARCHAR(40) NULL,
  risk_score DECIMAL(5,2) NULL,
  risk_level VARCHAR(10) NULL,
  decision VARCHAR(25) NULL,
  failure_reason VARCHAR(200) NULL,
  reported_suspicious BOOLEAN NOT NULL DEFAULT FALSE,
  seed_data BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME(3) NOT NULL,
  updated_at DATETIME(3) NOT NULL,
  completed_at DATETIME(3) NULL,
  CONSTRAINT fk_tx_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_tx_sender FOREIGN KEY (sender_wallet_id) REFERENCES wallets(id),
  CONSTRAINT fk_tx_receiver FOREIGN KEY (receiver_wallet_id) REFERENCES wallets(id),
  CONSTRAINT fk_tx_ben FOREIGN KEY (beneficiary_id) REFERENCES beneficiaries(id),
  CONSTRAINT fk_tx_device FOREIGN KEY (device_id) REFERENCES devices(id),
  CONSTRAINT chk_tx_amount CHECK (amount > 0),
  UNIQUE KEY uq_tx_idem (user_id, idempotency_key),
  INDEX idx_tx_sender_created (sender_wallet_id, created_at),
  INDEX idx_tx_receiver_created (receiver_wallet_id, created_at),
  INDEX idx_tx_status (status),
  INDEX idx_tx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: double-entry ledger. At most one DEBIT and one CREDIT per transaction.
CREATE TABLE wallet_ledger_entries (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  transaction_id BIGINT NOT NULL,
  wallet_id BIGINT NOT NULL,
  entry_type VARCHAR(6) NOT NULL,
  amount DECIMAL(15,2) NOT NULL,
  balance_after DECIMAL(15,2) NOT NULL,
  created_at DATETIME(3) NOT NULL,
  CONSTRAINT fk_led_tx FOREIGN KEY (transaction_id) REFERENCES transactions(id),
  CONSTRAINT fk_led_wallet FOREIGN KEY (wallet_id) REFERENCES wallets(id),
  CONSTRAINT chk_led_amount CHECK (amount > 0),
  UNIQUE KEY uq_led_tx_type (transaction_id, entry_type),
  INDEX idx_led_wallet_created (wallet_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: result of the hybrid fraud analysis per transaction (explainability record).
CREATE TABLE fraud_analysis_results (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  transaction_id BIGINT NOT NULL UNIQUE,
  features_json TEXT NULL,
  fraud_probability DECIMAL(6,4) NOT NULL DEFAULT 0,
  anomaly_score DECIMAL(6,4) NOT NULL DEFAULT 0,
  graph_risk DECIMAL(5,2) NOT NULL DEFAULT 0,
  rule_risk DECIMAL(5,2) NOT NULL DEFAULT 0,
  ml_risk DECIMAL(5,2) NOT NULL DEFAULT 0,
  final_score DECIMAL(5,2) NOT NULL,
  risk_level VARCHAR(10) NOT NULL,
  decision VARCHAR(25) NOT NULL,
  ai_recommended_action VARCHAR(25) NULL,
  indicators_json TEXT NULL,
  contributions_json TEXT NULL,
  policy_hits_json TEXT NULL,
  thresholds VARCHAR(40) NULL,
  model_version VARCHAR(60) NULL,
  model_status VARCHAR(20) NOT NULL,
  created_at DATETIME(3) NOT NULL,
  CONSTRAINT fk_far_tx FOREIGN KEY (transaction_id) REFERENCES transactions(id),
  INDEX idx_far_level (risk_level),
  INDEX idx_far_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: analyst investigation cases for transactions needing review.
CREATE TABLE fraud_cases (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  transaction_id BIGINT NOT NULL UNIQUE,
  status VARCHAR(15) NOT NULL,
  assigned_analyst_id BIGINT NULL,
  escalated BOOLEAN NOT NULL DEFAULT FALSE,
  investigated BOOLEAN NOT NULL DEFAULT FALSE,
  investigated_at DATETIME(3) NULL,
  resolution VARCHAR(255) NULL,
  created_at DATETIME(3) NOT NULL,
  resolved_at DATETIME(3) NULL,
  CONSTRAINT fk_case_tx FOREIGN KEY (transaction_id) REFERENCES transactions(id),
  CONSTRAINT fk_case_analyst FOREIGN KEY (assigned_analyst_id) REFERENCES users(id),
  INDEX idx_case_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: analyst notes attached to a case.
CREATE TABLE case_notes (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  case_id BIGINT NOT NULL,
  author_id BIGINT NOT NULL,
  note VARCHAR(1000) NOT NULL,
  created_at DATETIME(3) NOT NULL,
  CONSTRAINT fk_note_case FOREIGN KEY (case_id) REFERENCES fraud_cases(id),
  CONSTRAINT fk_note_author FOREIGN KEY (author_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: TrustGraph beneficiary intelligence: risk profile per receiving wallet.
CREATE TABLE beneficiary_risk_profiles (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  wallet_id BIGINT NOT NULL UNIQUE,
  risk_score DECIMAL(5,2) NOT NULL DEFAULT 0,
  risk_level VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
  account_age_days INT NOT NULL DEFAULT 0,
  incoming_count INT NOT NULL DEFAULT 0,
  outgoing_count INT NOT NULL DEFAULT 0,
  suspicious_count INT NOT NULL DEFAULT 0,
  fraud_reports INT NOT NULL DEFAULT 0,
  flagged BOOLEAN NOT NULL DEFAULT FALSE,
  flag_reason VARCHAR(255) NULL,
  blocked BOOLEAN NOT NULL DEFAULT FALSE,
  graph_risk DECIMAL(5,2) NOT NULL DEFAULT 0,
  factors_json TEXT NULL,
  updated_at DATETIME(3) NOT NULL,
  CONSTRAINT fk_brp_wallet FOREIGN KEY (wallet_id) REFERENCES wallets(id),
  INDEX idx_brp_level (risk_level)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: in-app security notifications for customers.
CREATE TABLE notifications (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  type VARCHAR(40) NOT NULL,
  severity VARCHAR(10) NOT NULL,
  title VARCHAR(120) NOT NULL,
  message VARCHAR(500) NOT NULL,
  transaction_id BIGINT NULL,
  acknowledged BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME(3) NOT NULL,
  CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES users(id),
  INDEX idx_notif_user_created (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: login / token / security events. No FK on user_id so history survives user changes.
CREATE TABLE authentication_events (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NULL,
  email VARCHAR(190) NULL,
  event_type VARCHAR(30) NOT NULL,
  success BOOLEAN NOT NULL,
  ip_address VARCHAR(45) NULL,
  user_agent VARCHAR(255) NULL,
  created_at DATETIME(3) NOT NULL,
  INDEX idx_ae_user_created (user_id, created_at),
  INDEX idx_ae_type_created (event_type, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: refresh tokens (SHA-256 hash only) with rotation families; doubles as the session list.
CREATE TABLE refresh_tokens (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  token_hash VARCHAR(64) NOT NULL UNIQUE,
  family_id VARCHAR(36) NOT NULL,
  expires_at DATETIME(3) NOT NULL,
  revoked BOOLEAN NOT NULL DEFAULT FALSE,
  ip_address VARCHAR(45) NULL,
  user_agent VARCHAR(255) NULL,
  created_at DATETIME(3) NOT NULL,
  last_used_at DATETIME(3) NULL,
  CONSTRAINT fk_rt_user FOREIGN KEY (user_id) REFERENCES users(id),
  INDEX idx_rt_user (user_id),
  INDEX idx_rt_family (family_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: one-time step-up challenges (OTP stored only as HMAC hash).
CREATE TABLE step_up_challenges (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  transaction_id BIGINT NOT NULL,
  otp_hash VARCHAR(64) NOT NULL,
  expires_at DATETIME(3) NOT NULL,
  attempts INT NOT NULL DEFAULT 0,
  max_attempts INT NOT NULL DEFAULT 3,
  status VARCHAR(15) NOT NULL,
  created_at DATETIME(3) NOT NULL,
  verified_at DATETIME(3) NULL,
  CONSTRAINT fk_suc_tx FOREIGN KEY (transaction_id) REFERENCES transactions(id),
  INDEX idx_suc_tx (transaction_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: append-only audit trail. No FK on actor_id on purpose (audit must never block or vanish).
CREATE TABLE audit_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  actor_id BIGINT NULL,
  actor_email VARCHAR(190) NULL,
  actor_role VARCHAR(30) NULL,
  action VARCHAR(60) NOT NULL,
  entity_type VARCHAR(40) NULL,
  entity_id VARCHAR(40) NULL,
  details TEXT NULL,
  ip_address VARCHAR(45) NULL,
  created_at DATETIME(3) NOT NULL,
  INDEX idx_audit_created (created_at),
  INDEX idx_audit_action (action),
  INDEX idx_audit_actor (actor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: admin-editable runtime configuration (thresholds, AI-unavailable policy, limits).
CREATE TABLE system_configurations (
  config_key VARCHAR(80) PRIMARY KEY,
  config_value VARCHAR(255) NOT NULL,
  updated_by VARCHAR(190) NULL,
  updated_at DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Purpose: admin-configurable policy rules that set a minimum decision ("floor") on top of the AI score.
CREATE TABLE fraud_rules (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(40) NOT NULL UNIQUE,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(255) NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  threshold_value DECIMAL(15,2) NOT NULL DEFAULT 0,
  min_action VARCHAR(25) NOT NULL,
  updated_at DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
