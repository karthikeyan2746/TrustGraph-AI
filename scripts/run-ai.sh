#!/usr/bin/env bash
# Run the AI service without Docker (Python 3.11+).
# Set AI_INTERNAL_API_KEY to the same secret used by the backend.
set -euo pipefail
: "${AI_INTERNAL_API_KEY:?Set AI_INTERNAL_API_KEY before starting the AI service}"
cd "$(dirname "$0")/../ai-service"
[ -d .venv ] || python3 -m venv .venv
. .venv/bin/activate
pip install -q -r requirements.txt
[ -f artifacts/model.joblib ] || { python training/generate_dataset.py && python training/train_model.py; }
exec uvicorn app.main:app --host 127.0.0.1 --port 8000
