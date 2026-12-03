import os, hmac
from fastapi import FastAPI, Header, HTTPException, Depends
from app.schemas.models import ScoreRequest, BatchScoreRequest, ScoreResponse, GraphRequest
from app.services.scoring import Engine
from app.graph.analysis import analyze

docs_enabled = os.getenv("SWAGGER_ENABLED", "false").lower() == "true"
app = FastAPI(
    title="TrustGraph AI - Fraud Intelligence Service",
    version="1.0.0",
    docs_url="/docs" if docs_enabled else None,
    redoc_url="/redoc" if docs_enabled else None,
    openapi_url="/openapi.json" if docs_enabled else None,
)
engine = Engine()
INTERNAL_KEY = os.getenv("AI_INTERNAL_API_KEY", "").strip()
if not INTERNAL_KEY:
    raise RuntimeError("AI_INTERNAL_API_KEY must be configured")

def require_key(x_internal_key: str = Header(default="")):
    if not hmac.compare_digest(x_internal_key, INTERNAL_KEY):
        raise HTTPException(status_code=401, detail="invalid internal key")

@app.get("/health")
def health():
    return {"status": "UP", "model_status": engine.status, "model_version": engine.version}

@app.post("/api/v1/fraud/score", response_model=ScoreResponse, dependencies=[Depends(require_key)])
def score(req: ScoreRequest):
    return engine.score(req.features, req.transaction_ref, req.thresholds)

@app.post("/api/v1/fraud/batch-score", dependencies=[Depends(require_key)])
def batch(req: BatchScoreRequest):
    return {"results": [engine.score(i.features, i.transaction_ref, i.thresholds) for i in req.items]}

@app.post("/api/v1/graph/analyze", dependencies=[Depends(require_key)])
def graph(req: GraphRequest):
    return analyze([e.model_dump() for e in req.edges], req.flagged_accounts, req.focus_account)

@app.get("/api/v1/model/metrics", dependencies=[Depends(require_key)])
def metrics():
    return {"model_status": engine.status, "model_version": engine.version, "metrics": engine.metrics}
