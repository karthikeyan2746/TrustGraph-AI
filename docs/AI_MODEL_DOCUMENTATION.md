# AI / ML Model Documentation

> **All data is synthetic.** Reported metrics describe hold-out performance on the same synthetic generator and say nothing about real-world accuracy. Re-validate on representative, governed real data before any real deployment.

## Pipeline
1. `training/generate_dataset.py` - deterministic (seed 42) generator, 24,000 rows, 8 scenarios: normal (70%, incl. hard negatives such as occasional legitimate large payments), large unusual payments, suspicious beneficiary, rapid repeats, unusual device, suspicious recipient, account takeover, money-mule. 4% of fraud rows are made to look benign (label overlap).
2. **Leakage control**: train/test split is **by customer** (25% of customers held out entirely); `train_model.py` asserts no customer overlap. The Isolation Forest is fitted on *normal training rows only*.
3. `training/train_model.py` - XGBoost classifier (250 trees, depth 5, `scale_pos_weight`) + IsolationForest (200 trees); saves `artifacts/model.joblib` and `artifacts/metrics.json`.
4. `training/evaluate_model.py` - writes `artifacts/performance_report.md` (accuracy, precision, recall, F1, ROC-AUC, FPR, confusion matrix, per-scenario recall, feature importances).
5. The service loads the persisted artifact once at start-up; it never retrains per request.

Reproduce / retrain:
```bash
cd ai-service
pip install -r requirements.txt
python training/generate_dataset.py      # writes data/train.csv, data/test.csv
python training/train_model.py           # writes artifacts/model.joblib + metrics.json
python training/evaluate_model.py        # writes artifacts/performance_report.md
pytest -q tests
```
(With Docker, the image regenerates data and retrains at build time.)

## Features (17, identical in Java and Python)
`amount, avg_amount, amount_deviation, tx_count_5m, tx_count_1h, tx_count_24h, is_new_beneficiary, is_known_beneficiary, is_new_device, device_familiarity, unusual_hour, location_deviation_km, prior_suspicious_count, recipient_risk_score, account_age_days, failed_auth_attempts, graph_risk_score`.
`amount_deviation = (amount - avg) / max(0.5*avg, 1)`.

## Hybrid scoring
```
ML risk   = 100 * (0.75 * P_xgboost + 0.25 * anomaly)       anomaly = normalised IsolationForest score
Rule risk = capped sum of interpretable indicator points (0-100)
Graph risk= NetworkX node risk (0-100)
Final     = 0.65*ML + 0.20*Rule + 0.15*Graph                  -> 0-100
```
Bands (admin-configurable, validated `1 <= medium < high < critical <= 100`): 0-34 LOW/ALLOW, 35-59 MEDIUM/STEP_UP_REQUIRED, 60-79 HIGH/REVIEW_PENDING, 80-100 CRITICAL/BLOCKED. Thresholds are calibrated on the synthetic validation data only.

## Explainability
Each response lists human-readable `detected_indicators` (rule hits + XGBoost SHAP contributions, shown only when the underlying value is genuinely risky) and `feature_contributions` (native XGBoost `pred_contribs`). Customers see plain-language indicators; analysts also see component scores, SHAP bars and the raw feature vector.

## Graph analytics (NetworkX)
Directed weighted graph of transfers. Detects: circular transfers (cycles <= 4), fan-in (>= 4 distinct sources), fan-out, pass-through accounts (forward > 80% of inflow), high velocity, proximity to flagged accounts (1-2 hops), dense suspicious clusters. Output feeds the scoring `graph_risk_score`, beneficiary risk profiles and the analyst network view.

## Fallback behaviour
If `model.joblib` is missing/corrupt the service switches to rule-based scoring and labels every response `model_status = FALLBACK_RULES` with an explicit indicator; the backend records and displays this difference. If the service is unreachable the backend applies its own safety policy (`UNAVAILABLE`).

## Limitations
Synthetic, cleanly separable classes (metrics are optimistic); no concept-drift monitoring; no fairness evaluation; simulated location/device signals; graph limited to in-platform accounts.
