"""Train XGBoost classifier + IsolationForest (fit on NORMAL train rows only),
evaluate on held-out customers, persist artifacts and a metrics report."""
import json, sys, pathlib, datetime
import joblib, numpy as np, pandas as pd
from sklearn.ensemble import IsolationForest
from sklearn.metrics import (accuracy_score, precision_score, recall_score, f1_score,
                             roc_auc_score, confusion_matrix)
from xgboost import XGBClassifier
ROOT = pathlib.Path(__file__).resolve().parents[1]; sys.path.insert(0, str(ROOT))
from app.features import FEATURES

def main():
    tr = pd.read_csv(ROOT / "data/train.csv"); te = pd.read_csv(ROOT / "data/test.csv")
    assert not set(tr.customer_id) & set(te.customer_id), "customer leakage"
    Xtr, ytr, Xte, yte = tr[FEATURES], tr.is_fraud, te[FEATURES], te.is_fraud
    clf = XGBClassifier(n_estimators=250, max_depth=5, learning_rate=0.08, subsample=0.9,
                        colsample_bytree=0.9, eval_metric="logloss", random_state=42,
                        scale_pos_weight=float((ytr == 0).sum() / (ytr == 1).sum()) ** 0.5)
    clf.fit(Xtr, ytr)
    iso = IsolationForest(n_estimators=200, contamination=0.03, random_state=42).fit(Xtr[ytr == 0])
    raw = -iso.score_samples(Xtr[ytr == 0]); lo, hi = float(np.percentile(raw, 5)), float(np.percentile(raw, 99.5))
    p = clf.predict_proba(Xte)[:, 1]; pred = (p >= 0.5).astype(int)
    tn, fp, fn, tp = confusion_matrix(yte, pred).ravel()
    metrics = dict(accuracy=accuracy_score(yte, pred), precision=precision_score(yte, pred),
                   recall=recall_score(yte, pred), f1=f1_score(yte, pred), roc_auc=roc_auc_score(yte, p),
                   false_positive_rate=fp / (fp + tn),
                   confusion_matrix=dict(tn=int(tn), fp=int(fp), fn=int(fn), tp=int(tp)),
                   train_rows=len(tr), test_rows=len(te),
                   trained_at=datetime.datetime.now(datetime.timezone.utc).isoformat(),
                   data_note="Synthetic data only; NOT validated on real-world transactions.")
    metrics = {k: (float(v) if isinstance(v, np.floating) else v) for k, v in metrics.items()}
    art = ROOT / "artifacts"; art.mkdir(exist_ok=True)
    joblib.dump({"clf": clf, "iso": iso, "iso_lo": lo, "iso_hi": hi, "features": FEATURES,
                 "version": "tg-xgb-iso-1.0"}, art / "model.joblib")
    (art / "metrics.json").write_text(json.dumps(metrics, indent=2))
    print(json.dumps(metrics, indent=2))

if __name__ == "__main__":
    main()
