package com.trustgraph.fraud;

import com.fasterxml.jackson.databind.JsonNode;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.domain.RiskPolicy;
import com.trustgraph.domain.RiskPolicy.Thresholds;
import com.trustgraph.entity.*;
import com.trustgraph.mapper.Json;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.repository.FraudAnalysisRepository;
import com.trustgraph.service.SystemConfigService;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Java is authoritative: the AI response is validated (ranges, enums, formula, transaction ref) and the final decision is
 * recomputed here from the configured thresholds + policy rules. An unavailable/invalid AI response never means ALLOW.
 */
@Service
public class FraudDecisionService {
    private static final Logger log = LoggerFactory.getLogger(FraudDecisionService.class);
    public record AiOutcome(JsonNode node, String error) {}

    private final AiClient ai; private final SystemConfigService cfg; private final FraudAnalysisRepository repo;
    public FraudDecisionService(AiClient ai, SystemConfigService cfg, FraudAnalysisRepository repo) { this.ai = ai; this.cfg = cfg; this.repo = repo; }

    /** Network call: invoke OUTSIDE any database transaction. */
    public AiOutcome callAi(String ref, Map<String, Object> features, Thresholds t) {
        try {
            JsonNode n = ai.score(ref, features, t);
            if (n == null) throw new IllegalArgumentException("empty response");
            validate(n, ref);
            return new AiOutcome(n, null);
        } catch (AiClient.AiUnavailableException e) {
            log.warn("AI service unavailable for {}", ref);
            return new AiOutcome(null, "unavailable");
        } catch (IllegalArgumentException e) {
            log.warn("AI response rejected for {}: {}", ref, e.getMessage());
            return new AiOutcome(null, "invalid response");
        }
    }

    static void validate(JsonNode n, String ref) {
        num(n, "fraud_probability", 0, 1); num(n, "anomaly_score", 0, 1);
        double g = num(n, "graph_risk_score", 0, 100), r = num(n, "rule_risk_score", 0, 100), ml = num(n, "ml_risk_score", 0, 100), f = num(n, "final_risk_score", 0, 100);
        if (Math.abs(f - (0.65 * ml + 0.20 * r + 0.15 * g)) > 1.0) throw new IllegalArgumentException("score formula mismatch");
        oneOf(n, "recommended_action", "ALLOW", "STEP_UP_REQUIRED", "REVIEW_PENDING", "BLOCKED");
        oneOf(n, "risk_level", "LOW", "MEDIUM", "HIGH", "CRITICAL");
        oneOf(n, "model_status", "ML_BACKED", "FALLBACK_RULES");
        if (n.hasNonNull("transaction_ref") && !ref.equals(n.get("transaction_ref").asText())) throw new IllegalArgumentException("transaction ref mismatch");
        if (!n.path("detected_indicators").isArray()) throw new IllegalArgumentException("indicators missing");
    }
    private static double num(JsonNode n, String k, double lo, double hi) {
        JsonNode v = n.get(k);
        if (v == null || !v.isNumber()) throw new IllegalArgumentException(k + " missing");
        double d = v.asDouble();
        if (Double.isNaN(d) || d < lo || d > hi) throw new IllegalArgumentException(k + " out of range");
        return d;
    }
    private static void oneOf(JsonNode n, String k, String... allowed) {
        String v = n.path(k).asText("");
        if (!Arrays.asList(allowed).contains(v)) throw new IllegalArgumentException(k + " invalid");
    }

    @Transactional
    public FraudAnalysisResult analyzeAndStore(Transaction tx, Map<String, Object> features, AiOutcome out, RuleEngine.RuleResult rules, Thresholds t) {
        FraudAnalysisResult r = new FraudAnalysisResult();
        r.setTransaction(tx); r.setFeaturesJson(Json.write(features)); r.setThresholds(t.toString());
        List<String> indicators = new ArrayList<>();
        double score; Decision scoreDecision;
        if (out.node() != null) {
            JsonNode n = out.node();
            r.setFraudProbability(Mappers.bd(n.get("fraud_probability").asDouble()).setScale(4, java.math.RoundingMode.HALF_UP));
            r.setAnomalyScore(Mappers.bd(n.get("anomaly_score").asDouble()).setScale(4, java.math.RoundingMode.HALF_UP));
            r.setGraphRisk(Mappers.bd(n.get("graph_risk_score").asDouble())); r.setRuleRisk(Mappers.bd(n.get("rule_risk_score").asDouble()));
            r.setMlRisk(Mappers.bd(n.get("ml_risk_score").asDouble()));
            r.setAiRecommendedAction(n.get("recommended_action").asText()); r.setModelVersion(n.path("model_version").asText(null)); r.setModelStatus(n.get("model_status").asText());
            n.get("detected_indicators").forEach(x -> indicators.add(x.asText()));
            r.setContributionsJson(n.path("feature_contributions").toString());
            score = n.get("final_risk_score").asDouble();
            scoreDecision = RiskPolicy.decide(score, t);
            if (!scoreDecision.name().equals(r.getAiRecommendedAction())) log.info("Authoritative decision {} differs from AI suggestion {}", scoreDecision, r.getAiRecommendedAction());
        } else {
            r.setModelStatus("UNAVAILABLE"); r.setContributionsJson("[]");
            scoreDecision = cfg.unavailableAction();
            score = RiskPolicy.representativeScore(scoreDecision, t);
            indicators.add("Fraud analysis service unavailable - safety policy applied (" + scoreDecision + ")");
        }
        Decision decision = RiskPolicy.strictest(scoreDecision, rules.floor());
        if (decision != scoreDecision) score = Math.max(score, RiskPolicy.representativeScore(decision, t));
        indicators.addAll(rules.hits());
        r.setFinalScore(Mappers.bd(Math.min(100, score))); r.setDecision(decision); r.setRiskLevel(RiskPolicy.levelOf(decision));
        r.setIndicatorsJson(Json.write(indicators)); r.setPolicyHitsJson(Json.write(rules.hits()));
        return repo.save(r);
    }
}
