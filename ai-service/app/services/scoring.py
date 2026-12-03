"""Hybrid scoring: Final = ML*0.65 + Rules*0.20 + Graph*0.15 (all 0-100).
ML risk = 100 * (0.75*XGBoost probability + 0.25*IsolationForest anomaly)."""
import json, pathlib
import joblib, numpy as np, pandas as pd, xgboost as xgb
from app.features import FEATURES

ART = pathlib.Path(__file__).resolve().parents[2] / "artifacts"
W_ML, W_RULE, W_GRAPH = 0.65, 0.20, 0.15
DEFAULT_T = (35.0, 60.0, 80.0)
TEXT = {
    "amount_deviation": "Unusual transaction amount compared with your normal behaviour",
    "amount": "Large transaction amount",
    "is_new_beneficiary": "Newly added beneficiary",
    "is_new_device": "Previously unseen device",
    "device_familiarity": "Low device familiarity",
    "tx_count_5m": "Unusual transaction velocity (last 5 minutes)",
    "tx_count_1h": "Unusual transaction velocity (last hour)",
    "tx_count_24h": "High number of transactions in 24 hours",
    "unusual_hour": "Unusual transaction time",
    "location_deviation_km": "Location differs from usual",
    "prior_suspicious_count": "Previous suspicious transaction history",
    "recipient_risk_score": "Recipient has an elevated risk profile",
    "graph_risk_score": "Recipient is linked to suspicious account networks",
    "failed_auth_attempts": "Recent failed authentication attempts",
    "account_age_days": "Very new account",
}

# A SHAP contribution only becomes a customer-visible indicator when the raw value is genuinely risky
# (prevents misleading text such as "very new account" for a 400-day-old account).
GUARD = {
    "amount": lambda v: v >= 50000, "amount_deviation": lambda v: v > 2, "tx_count_5m": lambda v: v >= 2, "tx_count_1h": lambda v: v >= 3,
    "tx_count_24h": lambda v: v >= 8, "is_new_beneficiary": lambda v: v == 1, "is_new_device": lambda v: v == 1, "device_familiarity": lambda v: v < 0.5,
    "unusual_hour": lambda v: v == 1, "location_deviation_km": lambda v: v > 100, "prior_suspicious_count": lambda v: v >= 1,
    "recipient_risk_score": lambda v: v >= 30, "graph_risk_score": lambda v: v >= 30, "failed_auth_attempts": lambda v: v >= 1,
    "account_age_days": lambda v: v < 30,
}


class Engine:
    def __init__(self, art_dir=ART):
        self.bundle, self.metrics = None, None
        try:
            self.bundle = joblib.load(pathlib.Path(art_dir) / "model.joblib")
            assert self.bundle["features"] == FEATURES, "feature schema mismatch"
            self.metrics = json.loads((pathlib.Path(art_dir) / "metrics.json").read_text())
        except Exception as e:  # missing/corrupt model => documented rule fallback
            self.bundle = None; self.load_error = str(e)

    @property
    def status(self): return "ML_BACKED" if self.bundle else "FALLBACK_RULES"
    @property
    def version(self): return self.bundle["version"] if self.bundle else "rules-fallback-1.0"

    @staticmethod
    def rule_risk(f):
        ind, pts = [], 0.0
        def hit(c, p, t):
            nonlocal pts
            if c: pts += p; ind.append(t)
        hit(f.amount_deviation > 4, 25, TEXT["amount_deviation"])
        hit(f.is_new_beneficiary and f.amount_deviation > 1, 20, "Large transfer to a newly added beneficiary")
        hit(f.is_new_beneficiary and not (f.amount_deviation > 1), 6, TEXT["is_new_beneficiary"])
        hit(f.is_new_device, 18, TEXT["is_new_device"])
        hit(f.tx_count_5m >= 3 or f.tx_count_1h >= 6, 22, "Unusual transaction velocity")
        hit(f.unusual_hour, 8, TEXT["unusual_hour"])
        hit(f.location_deviation_km > 200, 12, TEXT["location_deviation_km"])
        hit(f.prior_suspicious_count > 0, 12, TEXT["prior_suspicious_count"])
        hit(f.recipient_risk_score >= 50, 25, "Recipient has a suspicious transaction history")
        hit(f.failed_auth_attempts >= 2, 14, TEXT["failed_auth_attempts"])
        hit(f.account_age_days < 14, 6, TEXT["account_age_days"])
        hit(f.graph_risk_score >= 50, 18, TEXT["graph_risk_score"])
        return min(100.0, pts), ind

    def _ml(self, f):
        X = pd.DataFrame([f.model_dump()])[FEATURES]
        b = self.bundle
        p = float(b["clf"].predict_proba(X)[0, 1])
        raw = float(-b["iso"].score_samples(X)[0])
        anom = float(np.clip((raw - b["iso_lo"]) / max(b["iso_hi"] - b["iso_lo"], 1e-9), 0, 1))
        contrib = b["clf"].get_booster().predict(xgb.DMatrix(X), pred_contribs=True)[0][:-1]
        top = sorted(zip(FEATURES, contrib, X.iloc[0].tolist()), key=lambda t: -t[1])
        top = [{"feature": n, "contribution": round(float(c), 3), "value": float(v)} for n, c, v in top if c > 0.15][:6]
        return p, anom, top

    def score(self, f, ref=None, thresholds=None):
        rule, rule_ind = self.rule_risk(f)
        graph = float(f.graph_risk_score)
        if self.bundle:
            p, anom, top = self._ml(f)
            ml = 100 * (0.75 * p + 0.25 * anom)
            ind = [TEXT[c["feature"]] for c in top if c["feature"] in TEXT and GUARD.get(c["feature"], lambda v: False)(c["value"])]
            ind = list(dict.fromkeys(rule_ind + ind))
        else:   # fallback: rules only, conservatively weighted; clearly labelled
            p, anom, top = rule / 100, 0.0, []
            ml = rule; ind = rule_ind + ["ML model unavailable - rule-based fallback decision"]
        final = float(np.clip(W_ML * ml + W_RULE * rule + W_GRAPH * graph, 0, 100))
        m, h, c = (thresholds.medium, thresholds.high, thresholds.critical) if thresholds else DEFAULT_T
        level, action = (("CRITICAL", "BLOCKED") if final >= c else ("HIGH", "REVIEW_PENDING") if final >= h
                         else ("MEDIUM", "STEP_UP_REQUIRED") if final >= m else ("LOW", "ALLOW"))
        return dict(transaction_ref=ref, fraud_probability=round(p, 4), anomaly_score=round(anom, 4),
                    graph_risk_score=round(graph, 2), rule_risk_score=round(rule, 2), ml_risk_score=round(ml, 2),
                    final_risk_score=round(final, 2), risk_level=level, recommended_action=action,
                    detected_indicators=ind if level != "LOW" else ind[:3], feature_contributions=top,
                    model_version=self.version, model_status=self.status)
