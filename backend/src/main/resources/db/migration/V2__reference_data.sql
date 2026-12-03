INSERT INTO roles (name) VALUES ('CUSTOMER'), ('FRAUD_ANALYST'), ('ADMIN');

INSERT INTO system_configurations (config_key, config_value, updated_by, updated_at) VALUES
 ('threshold.medium', '35', 'system', NOW(3)),
 ('threshold.high', '60', 'system', NOW(3)),
 ('threshold.critical', '80', 'system', NOW(3)),
 ('ai.unavailable.action', 'REVIEW_PENDING', 'system', NOW(3)),
 ('transfer.max.amount', '500000', 'system', NOW(3));

INSERT INTO fraud_rules (code, name, description, enabled, threshold_value, min_action, updated_at) VALUES
 ('MAX_SINGLE_TRANSFER', 'Maximum single transfer', 'Transfers above this amount (INR) require analyst review', TRUE, 50000.00, 'REVIEW_PENDING', NOW(3)),
 ('NEW_BENEFICIARY_LARGE', 'Large transfer to new beneficiary', 'Transfers at or above this amount to a beneficiary added in the last 24h need step-up', TRUE, 10000.00, 'STEP_UP_REQUIRED', NOW(3)),
 ('VELOCITY_5M', 'Rapid repeated transfers', 'Transfers in 5 minutes (including current) at or above this count need review', TRUE, 4.00, 'REVIEW_PENDING', NOW(3)),
 ('DAILY_LIMIT', 'Daily outgoing limit', 'Total outgoing value in 24h above this amount (INR) needs review', TRUE, 100000.00, 'REVIEW_PENDING', NOW(3)),
 ('HIGH_RECIPIENT_RISK', 'High-risk recipient', 'Recipient risk score at or above this value needs step-up', TRUE, 60.00, 'STEP_UP_REQUIRED', NOW(3)),
 ('BLOCKED_BENEFICIARY', 'Blocked recipient', 'Transfers to administratively blocked accounts are always blocked', TRUE, 0.00, 'BLOCKED', NOW(3));
