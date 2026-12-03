"""Re-evaluate the persisted model on data/test.csv and write artifacts/performance_report.md.
Includes accuracy, precision, recall, F1, ROC-AUC, false-positive rate, confusion matrix and per-scenario recall."""
import json, pathlib, sys
import joblib, pandas as pd
from sklearn.metrics import accuracy_score, confusion_matrix, f1_score, precision_score, recall_score, roc_auc_score
ROOT = pathlib.Path(__file__).resolve().parents[1]; sys.path.insert(0, str(ROOT))
from app.features import FEATURES

def main():
    b = joblib.load(ROOT / "artifacts/model.joblib"); te = pd.read_csv(ROOT / "data/test.csv")
    p = b["clf"].predict_proba(te[FEATURES])[:, 1]; pred = (p >= 0.5).astype(int); y = te.is_fraud
    tn, fp, fn, tp = confusion_matrix(y, pred).ravel()
    lines = ["# TrustGraph AI - Model Performance Report", "",
             "> Trained and evaluated on **synthetic** data only. Not validated on real-world transactions.", "",
             f"Model: `{b['version']}`  |  test rows: {len(te)}  |  customers in test never appear in training", "",
             "| Metric | Value |", "|---|---|",
             f"| Accuracy | {accuracy_score(y, pred):.4f} |", f"| Precision | {precision_score(y, pred):.4f} |", f"| Recall | {recall_score(y, pred):.4f} |",
             f"| F1 | {f1_score(y, pred):.4f} |", f"| ROC-AUC | {roc_auc_score(y, p):.4f} |", f"| False-positive rate | {fp / (fp + tn):.4f} |", "",
             f"Confusion matrix: TN={tn} FP={fp} FN={fn} TP={tp}", "", "## Recall per fraud scenario", "", "| Scenario | Rows | Recall |", "|---|---|---|"]
    for s, g in te[te.is_fraud == 1].groupby("scenario"):
        lines.append(f"| {s} | {len(g)} | {(pred[g.index] == 1).mean():.3f} |")
    imp = sorted(zip(FEATURES, b["clf"].feature_importances_), key=lambda t: -t[1])[:8]
    lines += ["", "## Top feature importances", ""] + [f"- `{n}`: {v:.3f}" for n, v in imp]
    out = ROOT / "artifacts/performance_report.md"; out.write_text("\n".join(lines) + "\n"); print(out.read_text())

if __name__ == "__main__":
    main()
