@echo off
if "%AI_INTERNAL_API_KEY%"=="" (echo Set AI_INTERNAL_API_KEY before starting the AI service. & exit /b 1)
cd /d "%~dp0\..\ai-service"
if not exist .venv python -m venv .venv
call .venv\Scripts\activate.bat
pip install -q -r requirements.txt
if not exist artifacts\model.joblib (python training\generate_dataset.py && python training\train_model.py)
uvicorn app.main:app --host 127.0.0.1 --port 8000
