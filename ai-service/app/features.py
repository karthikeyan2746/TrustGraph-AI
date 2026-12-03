"""Single source of truth for the feature schema shared with the Java backend.
Order matters: the model is trained and served with exactly this column order."""
FEATURES = [
    "amount", "avg_amount", "amount_deviation",
    "tx_count_5m", "tx_count_1h", "tx_count_24h",
    "is_new_beneficiary", "is_known_beneficiary",
    "is_new_device", "device_familiarity",
    "unusual_hour", "location_deviation_km",
    "prior_suspicious_count", "recipient_risk_score",
    "account_age_days", "failed_auth_attempts", "graph_risk_score",
]
