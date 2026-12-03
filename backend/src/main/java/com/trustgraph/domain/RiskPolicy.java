package com.trustgraph.domain;

import com.trustgraph.domain.Enums.Decision;
import com.trustgraph.domain.Enums.RiskLevel;

/** Maps a 0-100 risk score to a level/decision using configurable, validated thresholds. */
public final class RiskPolicy {
    private RiskPolicy() {}

    /** medium = first score that is MEDIUM; high = first HIGH; critical = first CRITICAL. */
    public record Thresholds(int medium, int high, int critical) {
        public Thresholds {
            if (medium < 1 || !(medium < high) || !(high < critical) || critical > 100) {
                throw new IllegalArgumentException("Thresholds must satisfy 1 <= medium < high < critical <= 100");
            }
        }
        public static Thresholds defaults() { return new Thresholds(35, 60, 80); }
        @Override public String toString() { return medium + "/" + high + "/" + critical; }
    }

    public static Decision decide(double score, Thresholds t) {
        if (score >= t.critical()) return Decision.BLOCKED;
        if (score >= t.high()) return Decision.REVIEW_PENDING;
        if (score >= t.medium()) return Decision.STEP_UP_REQUIRED;
        return Decision.ALLOW;
    }

    public static RiskLevel levelOf(Decision d) {
        return switch (d) {
            case ALLOW -> RiskLevel.LOW;
            case STEP_UP_REQUIRED -> RiskLevel.MEDIUM;
            case REVIEW_PENDING -> RiskLevel.HIGH;
            case BLOCKED -> RiskLevel.CRITICAL;
        };
    }

    /** Most restrictive decision wins. */
    public static Decision strictest(Decision a, Decision b) { return a.ordinal() >= b.ordinal() ? a : b; }

    /** Neutral representative score for a decision when no model score exists (policy fallback). */
    public static double representativeScore(Decision d, Thresholds t) {
        return switch (d) { case ALLOW -> 0; case STEP_UP_REQUIRED -> t.medium(); case REVIEW_PENDING -> t.high(); case BLOCKED -> t.critical(); };
    }
}
