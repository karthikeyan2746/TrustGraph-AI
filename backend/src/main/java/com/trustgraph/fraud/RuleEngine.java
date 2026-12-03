package com.trustgraph.fraud;

import com.trustgraph.domain.Enums.Decision;
import com.trustgraph.domain.RiskPolicy;
import com.trustgraph.entity.*;
import com.trustgraph.repository.FraudRuleRepository;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Component;

/** Admin-configurable policy rules. Each matching rule sets a minimum decision ("floor") on top of the AI score. */
@Component
public class RuleEngine {
    public record RuleResult(Decision floor, List<String> hits) {}
    private final FraudRuleRepository rules;
    public RuleEngine(FraudRuleRepository rules) { this.rules = rules; }

    public RuleResult evaluate(Transaction tx, Map<String, Object> f, BeneficiaryRiskProfile recipient, BigDecimal dailyTotalIncludingThis) {
        Decision floor = Decision.ALLOW; List<String> hits = new ArrayList<>();
        for (FraudRule r : rules.findByEnabledTrue()) {
            double thr = r.getThresholdValue().doubleValue();
            boolean hit = switch (r.getCode()) {
                case "MAX_SINGLE_TRANSFER" -> tx.getAmount().doubleValue() > thr;
                case "NEW_BENEFICIARY_LARGE" -> num(f, "is_new_beneficiary") == 1 && tx.getAmount().doubleValue() >= thr;
                case "VELOCITY_5M" -> num(f, "tx_count_5m") + 1 >= thr;
                case "DAILY_LIMIT" -> dailyTotalIncludingThis.doubleValue() > thr;
                case "HIGH_RECIPIENT_RISK" -> num(f, "recipient_risk_score") >= thr;
                case "BLOCKED_BENEFICIARY" -> recipient.isBlocked();
                default -> false;
            };
            if (hit) { floor = RiskPolicy.strictest(floor, r.getMinAction()); hits.add("Policy rule: " + r.getName()); }
        }
        return new RuleResult(floor, hits);
    }
    private static double num(Map<String, Object> m, String k) { Object v = m.get(k); return v instanceof Number n ? n.doubleValue() : 0; }
}
