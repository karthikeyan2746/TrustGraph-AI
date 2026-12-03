"""Deterministic synthetic fraud dataset generator (>=20,000 rows).
Scenarios: normal, large unusual payment, suspicious beneficiary, rapid repeats,
unusual device, suspicious recipient, account takeover, money-mule pattern.
Labels come from the generating scenario (not from a rule on the features), and
train/test are split by *customer* to avoid leakage."""
import argparse, sys, pathlib
import numpy as np, pandas as pd
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from app.features import FEATURES

SCENARIOS = ["normal", "large_unusual", "suspicious_beneficiary", "rapid_repeat",
             "unusual_device", "suspicious_recipient", "account_takeover", "money_mule"]

def _row(rng, s, cust):
    avg = float(cust["avg"])
    r = dict(avg_amount=avg, account_age_days=cust["age"], failed_auth_attempts=0,
             is_new_beneficiary=0, is_new_device=0, unusual_hour=int(rng.random() < 0.06),
             location_deviation_km=abs(rng.normal(8, 10)), prior_suspicious_count=0,
             recipient_risk_score=abs(rng.normal(8, 6)), graph_risk_score=abs(rng.normal(6, 6)),
             tx_count_5m=int(rng.poisson(0.1)), tx_count_1h=int(rng.poisson(0.4)),
             tx_count_24h=int(rng.poisson(1.5)))
    amt = max(50.0, rng.lognormal(np.log(avg), 0.5))
    fraud = 1
    if s == "normal":
        fraud = 0
        r["is_new_beneficiary"] = int(rng.random() < 0.08)
        r["is_new_device"] = int(rng.random() < 0.03)
        if rng.random() < 0.04: amt *= rng.uniform(3, 6)   # hard negatives
    elif s == "large_unusual":
        amt = avg * rng.uniform(5, 18); r["unusual_hour"] = int(rng.random() < 0.4)
        r["is_new_beneficiary"] = int(rng.random() < 0.4)
    elif s == "suspicious_beneficiary":
        r["is_new_beneficiary"] = 1; amt = avg * rng.uniform(2, 10)
        r["recipient_risk_score"] = rng.uniform(35, 85)
    elif s == "rapid_repeat":
        r["tx_count_5m"] = int(rng.integers(3, 9)); r["tx_count_1h"] = r["tx_count_5m"] + int(rng.integers(1, 8))
        r["tx_count_24h"] = r["tx_count_1h"] + int(rng.integers(0, 10)); amt = avg * rng.uniform(1, 4)
    elif s == "unusual_device":
        r["is_new_device"] = 1; r["location_deviation_km"] = rng.uniform(200, 2500)
        amt = avg * rng.uniform(2, 9)
    elif s == "suspicious_recipient":
        r["recipient_risk_score"] = rng.uniform(55, 100); r["prior_suspicious_count"] = int(rng.integers(1, 6))
        r["graph_risk_score"] = rng.uniform(40, 95); amt = avg * rng.uniform(1, 7)
    elif s == "account_takeover":
        r["is_new_device"] = 1; r["failed_auth_attempts"] = int(rng.integers(2, 8))
        r["is_new_beneficiary"] = 1; r["unusual_hour"] = int(rng.random() < 0.7)
        r["location_deviation_km"] = rng.uniform(300, 4000); amt = avg * rng.uniform(4, 20)
    elif s == "money_mule":
        r["graph_risk_score"] = rng.uniform(60, 100); r["recipient_risk_score"] = rng.uniform(45, 95)
        r["is_new_beneficiary"] = int(rng.random() < 0.6); r["tx_count_1h"] = int(rng.integers(2, 10))
        r["tx_count_24h"] = r["tx_count_1h"] + int(rng.integers(0, 8)); amt = avg * rng.uniform(2, 8)
    if fraud and rng.random() < 0.04:   # label overlap: some fraud looks benign
        r.update(is_new_device=0, is_new_beneficiary=0, graph_risk_score=5.0, recipient_risk_score=5.0)
    r["amount"] = round(float(amt), 2)
    r["amount_deviation"] = (r["amount"] - avg) / max(avg * 0.5, 1.0)
    r["is_known_beneficiary"] = 1 - r["is_new_beneficiary"]
    r["device_familiarity"] = float(np.clip((0.1 if r["is_new_device"] else 0.9) + rng.normal(0, 0.07), 0, 1))
    r["is_fraud"] = fraud; r["scenario"] = s
    return r

def generate(n=24000, seed=42):
    rng = np.random.default_rng(seed)
    n_cust = 1500
    custs = [{"avg": rng.lognormal(np.log(1800), 0.6), "age": int(rng.integers(5, 1500))} for _ in range(n_cust)]
    probs = [0.70, 0.05, 0.05, 0.04, 0.04, 0.04, 0.04, 0.04]
    rows = []
    for _ in range(n):
        ci = int(rng.integers(0, n_cust)); s = rng.choice(SCENARIOS, p=probs)
        row = _row(rng, s, custs[ci]); row["customer_id"] = ci; rows.append(row)
    return pd.DataFrame(rows)

def main():
    ap = argparse.ArgumentParser(); ap.add_argument("--n", type=int, default=24000)
    ap.add_argument("--seed", type=int, default=42); ap.add_argument("--out", default="data")
    a = ap.parse_args(); df = generate(a.n, a.seed)
    custs = np.array(sorted(df.customer_id.unique())); rng = np.random.default_rng(a.seed)
    test_c = set(rng.choice(custs, size=int(len(custs) * 0.25), replace=False))
    mask = df.customer_id.isin(test_c)
    out = pathlib.Path(a.out); out.mkdir(exist_ok=True)
    cols = FEATURES + ["is_fraud", "scenario", "customer_id"]
    df[~mask][cols].to_csv(out / "train.csv", index=False)
    df[mask][cols].to_csv(out / "test.csv", index=False)
    print(f"rows={len(df)} train={(~mask).sum()} test={mask.sum()} fraud_rate={df.is_fraud.mean():.3f}")

if __name__ == "__main__":
    main()
