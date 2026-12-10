FROM python:3.13-slim
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
RUN apt-get update && apt-get install -y --no-install-recommends libgomp1 && rm -rf /var/lib/apt/lists/* && useradd -r -u 1001 trustgraph
WORKDIR /srv
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY training ./training
COPY app/features.py ./app/features.py
# Reproducible: regenerate synthetic data and retrain at build time so the artifact matches the installed library versions.
RUN mkdir -p data artifacts && python training/generate_dataset.py && python training/train_model.py && rm -f data/*.csv
COPY app ./app
RUN chown -R trustgraph /srv
USER trustgraph
EXPOSE 8000
HEALTHCHECK --interval=15s --timeout=5s --retries=10 CMD python -c "import urllib.request,sys; sys.exit(0 if urllib.request.urlopen('http://localhost:8000/health').status==200 else 1)"
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
