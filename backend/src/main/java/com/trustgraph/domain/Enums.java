package com.trustgraph.domain;

/** Framework-free domain enums. */
public final class Enums {
    private Enums() {}
    public enum TxStatus { CREATED, RISK_ANALYSIS, ALLOWED, STEP_UP_REQUIRED, STEP_UP_VERIFIED, REVIEW_PENDING, APPROVED, BLOCKED, REJECTED, COMPLETED, FAILED }
    /** Ordinal order == severity order (used for "most restrictive wins"). */
    public enum Decision { ALLOW, STEP_UP_REQUIRED, REVIEW_PENDING, BLOCKED }
    public enum RiskLevel { LOW, MEDIUM, HIGH, CRITICAL }
    public enum EntryType { DEBIT, CREDIT }
    public enum CaseStatus { OPEN, IN_REVIEW, APPROVED, REJECTED, ESCALATED, CLOSED }
    public enum BeneficiaryRiskLevel { TRUSTED, NORMAL, ELEVATED_RISK, SUSPICIOUS, BLOCKED }
    public enum ChallengeStatus { PENDING, VERIFIED, FAILED, EXPIRED, SUPERSEDED }
}
