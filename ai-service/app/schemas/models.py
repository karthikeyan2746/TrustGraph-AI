from typing import List, Optional, Literal
from pydantic import BaseModel, Field, model_validator

class Thresholds(BaseModel):
    medium: float = Field(35, ge=1, le=99)
    high: float = Field(60, ge=1, le=99)
    critical: float = Field(80, ge=1, le=100)
    @model_validator(mode="after")
    def ordered(self):
        if not (0 < self.medium < self.high < self.critical <= 100):
            raise ValueError("thresholds must satisfy 0 < medium < high < critical <= 100")
        return self

class TransactionFeatures(BaseModel):
    amount: float = Field(..., gt=0, le=10_000_000)
    avg_amount: float = Field(..., ge=0, le=10_000_000)
    amount_deviation: float = Field(0, ge=-100, le=10_000)
    tx_count_5m: int = Field(0, ge=0, le=1000)
    tx_count_1h: int = Field(0, ge=0, le=5000)
    tx_count_24h: int = Field(0, ge=0, le=20000)
    is_new_beneficiary: int = Field(0, ge=0, le=1)
    is_known_beneficiary: int = Field(1, ge=0, le=1)
    is_new_device: int = Field(0, ge=0, le=1)
    device_familiarity: float = Field(1, ge=0, le=1)
    unusual_hour: int = Field(0, ge=0, le=1)
    location_deviation_km: float = Field(0, ge=0, le=20000)
    prior_suspicious_count: int = Field(0, ge=0, le=10000)
    recipient_risk_score: float = Field(0, ge=0, le=100)
    account_age_days: int = Field(0, ge=0, le=100000)
    failed_auth_attempts: int = Field(0, ge=0, le=1000)
    graph_risk_score: float = Field(0, ge=0, le=100)

class ScoreRequest(BaseModel):
    transaction_ref: Optional[str] = Field(None, max_length=64)
    features: TransactionFeatures
    thresholds: Optional[Thresholds] = None

class BatchScoreRequest(BaseModel):
    items: List[ScoreRequest] = Field(..., min_length=1, max_length=500)

class ScoreResponse(BaseModel):
    transaction_ref: Optional[str]
    fraud_probability: float
    anomaly_score: float
    graph_risk_score: float
    rule_risk_score: float
    ml_risk_score: float
    final_risk_score: float
    risk_level: Literal["LOW", "MEDIUM", "HIGH", "CRITICAL"]
    recommended_action: Literal["ALLOW", "STEP_UP_REQUIRED", "REVIEW_PENDING", "BLOCKED"]
    detected_indicators: List[str]
    feature_contributions: List[dict]
    model_version: str
    model_status: Literal["ML_BACKED", "FALLBACK_RULES"]

class Edge(BaseModel):
    source: str = Field(..., max_length=64)
    target: str = Field(..., max_length=64)
    amount: float = Field(..., ge=0)
    timestamp: Optional[float] = None

class GraphRequest(BaseModel):
    edges: List[Edge] = Field(..., max_length=20000)
    flagged_accounts: List[str] = []
    focus_account: Optional[str] = None
