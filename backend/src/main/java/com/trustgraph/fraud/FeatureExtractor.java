package com.trustgraph.fraud;

import com.trustgraph.domain.Enums.*;
import com.trustgraph.domain.GeoUtil;
import com.trustgraph.entity.*;
import com.trustgraph.repository.*;
import com.trustgraph.security.ClientContext;
import com.trustgraph.service.DeviceService.DeviceInfo;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Builds the 17-feature vector. Names/units MUST match ai-service/app/features.py and the training data. */
@Component
public class FeatureExtractor {
    static final List<TxStatus> BAD = List.of(TxStatus.REVIEW_PENDING, TxStatus.BLOCKED, TxStatus.REJECTED);
    private static final double DEFAULT_AVG = 2000.0;   // used when the customer has no completed history
    private final TransactionRepository txRepo; private final AuthEventRepository events; private final GraphService graph;

    public FeatureExtractor(TransactionRepository txRepo, AuthEventRepository events, GraphService graph) { this.txRepo = txRepo; this.events = events; this.graph = graph; }

    public Map<String, Object> extract(Transaction tx, Beneficiary ben, DeviceInfo dev, ClientContext ctx, BeneficiaryRiskProfile recipient) {
        Instant now = Instant.now();
        Long wid = tx.getSenderWallet().getId(); User user = tx.getUser();
        double amount = tx.getAmount().doubleValue();
        Double avgObj = txRepo.averageCompleted(wid, now.minus(90, ChronoUnit.DAYS), TxStatus.COMPLETED);
        double avg = avgObj == null || avgObj <= 0 ? DEFAULT_AVG : avgObj;
        boolean fresh = ben != null && ben.getCreatedAt().isAfter(now.minus(24, ChronoUnit.HOURS))
                && txRepo.countCompletedBetween(wid, tx.getReceiverWallet().getId(), TxStatus.COMPLETED) == 0;
        int hour = ZonedDateTime.now(ZoneId.of("Asia/Kolkata")).getHour();
        String sim = GeoUtil.isKnown(ctx.simLocation()) ? ctx.simLocation() : user.getHomeCity();
        int ageDays = (int) ChronoUnit.DAYS.between(user.getCreatedAt(), now);
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("amount", amount);
        f.put("avg_amount", avg);
        f.put("amount_deviation", Math.max(-100.0, Math.min(10000.0, (amount - avg) / Math.max(avg * 0.5, 1.0))));   // clamped to the AI schema range
        f.put("tx_count_5m", (int) txRepo.countAttemptsSince(wid, now.minus(5, ChronoUnit.MINUTES), tx.getId()));
        f.put("tx_count_1h", (int) txRepo.countAttemptsSince(wid, now.minus(1, ChronoUnit.HOURS), tx.getId()));
        f.put("tx_count_24h", (int) txRepo.countAttemptsSince(wid, now.minus(24, ChronoUnit.HOURS), tx.getId()));
        f.put("is_new_beneficiary", fresh ? 1 : 0);
        f.put("is_known_beneficiary", fresh ? 0 : 1);
        f.put("is_new_device", dev.isNew() ? 1 : 0);
        f.put("device_familiarity", dev.familiarity());
        f.put("unusual_hour", hour < 5 ? 1 : 0);
        f.put("location_deviation_km", GeoUtil.distanceKm(user.getHomeCity(), sim));
        f.put("prior_suspicious_count", (int) txRepo.countPriorSuspicious(wid, tx.getId(), BAD));
        f.put("recipient_risk_score", recipient.getRiskScore().doubleValue());
        f.put("account_age_days", Math.max(0, ageDays));
        f.put("failed_auth_attempts", (int) events.countByUserIdAndEventTypeAndCreatedAtAfter(user.getId(), "LOGIN_FAILURE", now.minus(1, ChronoUnit.HOURS)));
        f.put("graph_risk_score", Math.max(recipient.getGraphRisk().doubleValue(), graph.riskFor(tx.getReceiverWallet().getAccountNumber())));
        return f;
    }
}
