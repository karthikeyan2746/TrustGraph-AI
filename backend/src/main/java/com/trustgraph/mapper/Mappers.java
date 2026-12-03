package com.trustgraph.mapper;

import com.trustgraph.domain.Enums.*;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.entity.*;
import java.math.BigDecimal;
import java.util.*;

/** Entity -> DTO conversions. Account numbers are always masked outside the owner's own wallet view. */
public final class Mappers {
    private Mappers() {}

    public static String mask(String acc) {
        if (acc == null || acc.length() < 6) return "****";
        return acc.substring(0, 2) + "******" + acc.substring(acc.length() - 4);
    }
    public static String displayName(User u) {
        String[] p = u.getFullName().trim().split("\\s+");
        return p.length == 1 ? p[0] : p[0] + " " + Character.toUpperCase(p[p.length - 1].charAt(0)) + ".";
    }
    public static UserDto user(User u, String accountNumber) {
        return new UserDto(u.getId(), u.getEmail(), u.getFullName(), u.getRole().getName(), u.getStatus(), u.getHomeCity(),
                u.isTransfersDisabled(), u.getCreatedAt(), accountNumber);
    }

    public static String statusMessage(Transaction t) {
        return switch (t.getStatus()) {
            case COMPLETED -> "Transfer completed successfully (simulated funds).";
            case CREATED, RISK_ANALYSIS -> "Your transfer is being checked by TrustGraph AI.";
            case ALLOWED, STEP_UP_VERIFIED, APPROVED -> "Transfer authorised; completing now.";
            case STEP_UP_REQUIRED -> "Additional verification is required to continue this transfer.";
            case REVIEW_PENDING -> "Your transfer is under security review. You will be notified of the outcome.";
            case BLOCKED -> "This transfer was blocked to protect your account. If this was not you, report it from the Security Centre.";
            case REJECTED -> "This transfer was rejected after security review. No money was moved.";
            case FAILED -> t.getFailureReason() != null ? t.getFailureReason() : "Transfer could not be completed. No money was moved.";
        };
    }

    /** Customer-facing transaction view relative to the viewer's wallet. */
    public static TransactionDto tx(Transaction t, Long viewerWalletId, boolean duplicate) {
        boolean outgoing = t.getSenderWallet().getId().equals(viewerWalletId);
        Wallet other = outgoing ? t.getReceiverWallet() : t.getSenderWallet();
        String name = outgoing && t.getBeneficiary() != null ? t.getBeneficiary().getNickname() : displayName(other.getUser());
        return new TransactionDto(t.getId(), t.getReference(), outgoing ? "OUTGOING" : "INCOMING", name, mask(other.getAccountNumber()),
                t.getAmount(), t.getNote(), t.getStatus().name(), outgoing ? t.getRiskScore() : null,
                outgoing && t.getRiskLevel() != null ? t.getRiskLevel().name() : null,
                outgoing && t.getDecision() != null ? t.getDecision().name() : null,
                statusMessage(t), outgoing ? t.getFailureReason() : null, duplicate, true, t.getCreatedAt(), t.getCompletedAt());
    }

    public static List<String> customerIndicators(List<String> raw) {
        List<String> out = new ArrayList<>();
        for (String s : raw) {
            String l = s.toLowerCase();
            String v;
            if (l.contains("network") || l.contains("flagged") || l.contains("suspicious transaction history") || l.contains("risk profile")) v = "The recipient account needs extra caution";
            else if (l.startsWith("policy rule: ")) v = s.substring(13);
            else v = s;
            if (!out.contains(v)) out.add(v);
        }
        return out;
    }

    public static String recommendation(Decision d) {
        return switch (d) {
            case ALLOW -> "No action needed.";
            case STEP_UP_REQUIRED -> "Enter the verification code to confirm this transfer.";
            case REVIEW_PENDING -> "A fraud analyst is reviewing this transfer. No action is needed from you.";
            case BLOCKED -> "Transfer blocked. If you did not initiate it, change your password and report it from the Security Centre.";
        };
    }

    public static RiskDto customerRisk(Transaction t, FraudAnalysisResult r) {
        return new RiskDto(t.getId(), t.getReference(), r.getFinalScore(), r.getRiskLevel().name(), r.getDecision().name(),
                customerIndicators(Json.stringList(r.getIndicatorsJson())), recommendation(r.getDecision()), r.getModelStatus(), r.getCreatedAt(),
                "Risk analysis of SIMULATED demo transactions. Scores come from a model trained on synthetic data.");
    }

    public static Map<String, Object> analystAnalysis(FraudAnalysisResult r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("finalScore", r.getFinalScore()); m.put("riskLevel", r.getRiskLevel().name()); m.put("decision", r.getDecision().name());
        m.put("mlRisk", r.getMlRisk()); m.put("ruleRisk", r.getRuleRisk()); m.put("graphRisk", r.getGraphRisk());
        m.put("fraudProbability", r.getFraudProbability()); m.put("anomalyScore", r.getAnomalyScore());
        m.put("aiRecommendedAction", r.getAiRecommendedAction()); m.put("indicators", Json.stringList(r.getIndicatorsJson()));
        m.put("contributions", Json.mapList(r.getContributionsJson())); m.put("policyHits", Json.stringList(r.getPolicyHitsJson()));
        m.put("features", Json.map(r.getFeaturesJson())); m.put("thresholds", r.getThresholds());
        m.put("modelVersion", r.getModelVersion()); m.put("modelStatus", r.getModelStatus()); m.put("analysedAt", r.getCreatedAt());
        m.put("formula", "Final = 0.65 x ML + 0.20 x Rules + 0.15 x Graph");
        return m;
    }

    public static NotificationDto notification(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getSeverity(), n.getTitle(), n.getMessage(), n.getTransactionId(), n.isAcknowledged(), n.getCreatedAt());
    }
    public static BigDecimal bd(double v) { return BigDecimal.valueOf(v).setScale(2, java.math.RoundingMode.HALF_UP); }
}
