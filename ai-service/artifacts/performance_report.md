# TrustGraph AI - Model Performance Report

> Trained and evaluated on **synthetic** data only. Not validated on real-world transactions.

Model: `tg-xgb-iso-1.0`  |  test rows: 6005  |  customers in test never appear in training

| Metric | Value |
|---|---|
| Accuracy | 0.9893 |
| Precision | 0.9764 |
| Recall | 0.9891 |
| F1 | 0.9827 |
| ROC-AUC | 0.9997 |
| False-positive rate | 0.0106 |

Confusion matrix: TN=4119 FP=44 FN=20 TP=1822

## Recall per fraud scenario

| Scenario | Rows | Recall |
|---|---|---|
| account_takeover | 271 | 1.000 |
| large_unusual | 309 | 0.939 |
| money_mule | 245 | 1.000 |
| rapid_repeat | 235 | 1.000 |
| suspicious_beneficiary | 303 | 1.000 |
| suspicious_recipient | 244 | 1.000 |
| unusual_device | 235 | 0.996 |

## Top feature importances

- `amount_deviation`: 0.421
- `tx_count_1h`: 0.173
- `tx_count_5m`: 0.080
- `tx_count_24h`: 0.067
- `prior_suspicious_count`: 0.064
- `recipient_risk_score`: 0.055
- `location_deviation_km`: 0.034
- `is_known_beneficiary`: 0.029
