package com.trustgraph.fraud;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.domain.RiskPolicy.Thresholds;
import com.trustgraph.entity.*;
import com.trustgraph.repository.FraudAnalysisRepository;
import com.trustgraph.service.SystemConfigService;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FraudDecisionServiceTest {
    @Mock AiClient ai; @Mock SystemConfigService cfg; @Mock FraudAnalysisRepository repo;
    final ObjectMapper om = new ObjectMapper();
    final Thresholds T = Thresholds.defaults();
    FraudDecisionService svc; Transaction tx;

    @BeforeEach void setUp() {
        svc = new FraudDecisionService(ai, cfg, repo);
        when(cfg.unavailableAction()).thenReturn(Decision.REVIEW_PENDING);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        tx = new Transaction(); tx.setId(1L); tx.setReference("TXN-1");
    }
    JsonNode resp(double ml, double rule, double graph, String action) throws Exception {
        double f = 0.65 * ml + 0.20 * rule + 0.15 * graph;
        return om.readTree(String.format(Locale.ROOT, "{\"transaction_ref\":\"TXN-1\",\"fraud_probability\":0.5,\"anomaly_score\":0.2,\"graph_risk_score\":%f,\"rule_risk_score\":%f,\"ml_risk_score\":%f,"
            + "\"final_risk_score\":%f,\"risk_level\":\"LOW\",\"recommended_action\":\"%s\",\"detected_indicators\":[\"Newly added beneficiary\"],\"feature_contributions\":[],\"model_version\":\"v1\",\"model_status\":\"ML_BACKED\"}", graph, rule, ml, f, action));
    }
    RuleEngine.RuleResult none() { return new RuleEngine.RuleResult(Decision.ALLOW, List.of()); }

    @Test void lowScoreIsAllowed() throws Exception {
        when(ai.score(any(), any(), any())).thenReturn(resp(5, 5, 0, "ALLOW"));
        var out = svc.callAi("TXN-1", Map.of(), T);
        var r = svc.analyzeAndStore(tx, Map.of(), out, none(), T);
        assertEquals(Decision.ALLOW, r.getDecision()); assertEquals("ML_BACKED", r.getModelStatus());
    }
    @Test void backendRecomputesDecisionAndIgnoresAiSuggestion() throws Exception {
        when(ai.score(any(), any(), any())).thenReturn(resp(100, 100, 100, "ALLOW"));   // AI "recommends" ALLOW with score 100
        var r = svc.analyzeAndStore(tx, Map.of(), svc.callAi("TXN-1", Map.of(), T), none(), T);
        assertEquals(Decision.BLOCKED, r.getDecision()); assertEquals(RiskLevel.CRITICAL, r.getRiskLevel());
    }
    @Test void policyRuleFloorRaisesDecisionEvenForLowScore() throws Exception {
        when(ai.score(any(), any(), any())).thenReturn(resp(2, 2, 0, "ALLOW"));
        var rules = new RuleEngine.RuleResult(Decision.BLOCKED, List.of("Policy rule: Blocked recipient"));
        var r = svc.analyzeAndStore(tx, Map.of(), svc.callAi("TXN-1", Map.of(), T), rules, T);
        assertEquals(Decision.BLOCKED, r.getDecision());
        assertTrue(r.getFinalScore().doubleValue() >= 80);   // score kept consistent with level
    }
    @Test void unavailableAiNeverMeansAllow() {
        when(ai.score(any(), any(), any())).thenThrow(new AiClient.AiUnavailableException("down", null));
        var out = svc.callAi("TXN-1", Map.of(), T);
        assertNull(out.node());
        var r = svc.analyzeAndStore(tx, Map.of(), out, none(), T);
        assertEquals(Decision.REVIEW_PENDING, r.getDecision()); assertEquals("UNAVAILABLE", r.getModelStatus());
    }
    @Test void outOfRangeResponseIsRejected() throws Exception {
        JsonNode bad = om.readTree("{\"fraud_probability\":0.5,\"anomaly_score\":0.2,\"graph_risk_score\":0,\"rule_risk_score\":0,\"ml_risk_score\":0,\"final_risk_score\":150,\"risk_level\":\"LOW\",\"recommended_action\":\"ALLOW\",\"detected_indicators\":[],\"model_status\":\"ML_BACKED\"}");
        when(ai.score(any(), any(), any())).thenReturn(bad);
        assertNull(svc.callAi("TXN-1", Map.of(), T).node());
    }
    @Test void formulaMismatchIsRejected() throws Exception {
        JsonNode n = resp(90, 90, 90, "BLOCKED");
        ((com.fasterxml.jackson.databind.node.ObjectNode) n).put("final_risk_score", 5.0);   // tampered
        when(ai.score(any(), any(), any())).thenReturn(n);
        assertNull(svc.callAi("TXN-1", Map.of(), T).node());
    }
    @Test void transactionRefMismatchIsRejected() throws Exception {
        when(ai.score(any(), any(), any())).thenReturn(resp(5, 5, 0, "ALLOW"));
        assertNull(svc.callAi("TXN-OTHER", Map.of(), T).node());
    }
    @Test void unknownActionIsRejected() throws Exception {
        when(ai.score(any(), any(), any())).thenReturn(resp(5, 5, 0, "APPROVE_EVERYTHING"));
        assertNull(svc.callAi("TXN-1", Map.of(), T).node());
    }
}
