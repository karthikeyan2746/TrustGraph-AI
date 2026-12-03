import os
import pytest
from fastapi.testclient import TestClient

TEST_INTERNAL_KEY = "test-only-internal-key"
os.environ["AI_INTERNAL_API_KEY"] = TEST_INTERNAL_KEY
os.environ["SWAGGER_ENABLED"] = "false"

from app.main import app
from app.services.scoring import Engine
from app.schemas.models import TransactionFeatures
c = TestClient(app, headers={"X-Internal-Key": TEST_INTERNAL_KEY})
BASE = dict(amount=1000, avg_amount=1200, amount_deviation=-0.3, device_familiarity=0.95, account_age_days=400)
def S(**kw): return c.post("/api/v1/fraud/score", json={"features": {**BASE, **kw}}).json()

def test_health_ml_backed():
    assert c.get("/health").json()["model_status"] == "ML_BACKED"
def test_internal_api_key_is_required():
    unauthenticated = TestClient(app)
    assert unauthenticated.post("/api/v1/fraud/score", json={"features": BASE}).status_code == 401
    assert unauthenticated.post("/api/v1/fraud/score", json={"features": BASE}, headers={"X-Internal-Key": "wrong"}).status_code == 401
def test_api_docs_are_disabled_by_default():
    assert c.get("/docs").status_code == 404
    assert c.get("/openapi.json").status_code == 404
def test_A_normal_low_allow():
    r = S(); assert r["risk_level"] == "LOW" and r["recommended_action"] == "ALLOW" and r["model_status"] == "ML_BACKED"
def test_B_unusual_amount_raises_risk():
    assert S(amount=45000, amount_deviation=70)["final_risk_score"] > S()["final_risk_score"] + 15
def test_C_new_beneficiary_large():
    r = S(amount=30000, amount_deviation=50, is_new_beneficiary=1, is_known_beneficiary=0)
    assert r["recommended_action"] != "ALLOW" and any("beneficiary" in i.lower() for i in r["detected_indicators"])
def test_D_suspicious_device():
    r = S(is_new_device=1, device_familiarity=0.1, location_deviation_km=900, amount=8000, amount_deviation=8)
    assert r["final_risk_score"] > S()["final_risk_score"] and any("device" in i.lower() for i in r["detected_indicators"])
def test_E_velocity():
    r = S(tx_count_5m=6, tx_count_1h=9, tx_count_24h=15, amount=3000, amount_deviation=2)
    assert r["final_risk_score"] > 35 and any("velocity" in i.lower() for i in r["detected_indicators"])
def test_F_suspicious_recipient_and_takeover_critical():
    r = S(amount=45000, amount_deviation=70, is_new_beneficiary=1, is_known_beneficiary=0, is_new_device=1,
          device_familiarity=0.1, unusual_hour=1, failed_auth_attempts=4, recipient_risk_score=85,
          prior_suspicious_count=3, graph_risk_score=90, location_deviation_km=1500)
    assert r["risk_level"] == "CRITICAL" and r["recommended_action"] == "BLOCKED" and len(r["detected_indicators"]) >= 4
def test_score_formula_and_range():
    r = S(recipient_risk_score=60, graph_risk_score=70)
    exp = 0.65 * r["ml_risk_score"] + 0.20 * r["rule_risk_score"] + 0.15 * r["graph_risk_score"]
    assert abs(r["final_risk_score"] - exp) < 0.02 and 0 <= r["final_risk_score"] <= 100
def test_custom_thresholds_and_invalid():
    r = c.post("/api/v1/fraud/score", json={"features": {**BASE, "is_new_device": 1}, "thresholds": {"medium": 1, "high": 98, "critical": 99}}).json()
    assert r["recommended_action"] == "STEP_UP_REQUIRED"
    assert c.post("/api/v1/fraud/score", json={"features": BASE, "thresholds": {"medium": 70, "high": 60, "critical": 80}}).status_code == 422
def test_validation_rejects_bad_input():
    assert c.post("/api/v1/fraud/score", json={"features": {**BASE, "amount": -5}}).status_code == 422
    assert c.post("/api/v1/fraud/score", json={"features": {**BASE, "is_new_device": 7}}).status_code == 422
def test_fallback_is_labelled_not_silent(tmp_path):
    e = Engine(art_dir=tmp_path); r = e.score(TransactionFeatures(**BASE, is_new_device=1, recipient_risk_score=80))
    assert r["model_status"] == "FALLBACK_RULES" and any("fallback" in i.lower() for i in r["detected_indicators"])
def test_batch_and_metrics():
    r = c.post("/api/v1/fraud/batch-score", json={"items": [{"features": BASE}, {"features": BASE}]}).json()
    assert len(r["results"]) == 2
    m = c.get("/api/v1/model/metrics").json()["metrics"]; assert m["roc_auc"] > 0.9
def test_graph_cycle_fanin_flagged():
    E = lambda s, t, a=100: {"source": s, "target": t, "amount": a}
    edges = [E("A", "B"), E("B", "C"), E("C", "A")] + [E(f"S{i}", "MULE", 500) for i in range(5)] + [E("MULE", "OUT", 2400), E("BAD", "V1")]
    r = c.post("/api/v1/graph/analyze", json={"edges": edges, "flagged_accounts": ["BAD"], "focus_account": "MULE"}).json()
    types = {p["type"] for p in r["patterns"]}
    assert {"CIRCULAR_TRANSFER", "FAN_IN", "PASS_THROUGH"} <= types
    nodes = {n["account"]: n["risk_score"] for n in r["nodes"]}
    assert nodes["BAD"] >= 70 and nodes["V1"] > 0 and nodes["MULE"] >= 50
def test_graph_empty():
    assert c.post("/api/v1/graph/analyze", json={"edges": []}).json()["nodes"] == []

def test_indicators_are_not_misleading():
    r = S(amount=45000, amount_deviation=70, is_new_beneficiary=1, is_known_beneficiary=0, account_age_days=400)
    assert "Very new account" not in r["detected_indicators"]
    assert "Low device familiarity" not in r["detected_indicators"]   # familiarity is 0.95 in BASE
