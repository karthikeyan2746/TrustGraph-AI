package com.trustgraph.service;

import com.trustgraph.domain.Enums.*;
import com.trustgraph.entity.Transaction;
import com.trustgraph.repository.*;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Aggregates real transaction data for charts (shared by analyst and admin dashboards). */
@Service
public class AnalyticsService {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private final TransactionRepository txRepo; private final FraudCaseRepository cases;
    public AnalyticsService(TransactionRepository txRepo, FraudCaseRepository cases) { this.txRepo = txRepo; this.cases = cases; }

    @Transactional(readOnly = true)
    public Map<String, Object> overview(int days) {
        List<Transaction> txs = txRepo.since(Instant.now().minus(days, ChronoUnit.DAYS));
        LocalDate today = LocalDate.now(IST);
        TreeMap<LocalDate, long[]> cnt = new TreeMap<>(); TreeMap<LocalDate, BigDecimal> vol = new TreeMap<>();
        for (int i = days - 1; i >= 0; i--) { cnt.put(today.minusDays(i), new long[4]); vol.put(today.minusDays(i), BigDecimal.ZERO); }
        long analysed = 0, suspicious = 0, blocked = 0, completed = 0; BigDecimal volume = BigDecimal.ZERO;
        Map<String, Long> risk = new LinkedHashMap<>(); for (RiskLevel l : RiskLevel.values()) risk.put(l.name(), 0L);
        String[] labels = {"< 1k", "1k-5k", "5k-10k", "10k-25k", "25k-50k", "> 50k"}; long[] buckets = new long[6];
        Map<String, Long> status = new TreeMap<>();
        for (Transaction t : txs) {
            LocalDate d = t.getCreatedAt().atZone(IST).toLocalDate();
            long[] c = cnt.get(d); if (c == null) continue;
            boolean susp = t.getDecision() != null && t.getDecision() != Decision.ALLOW;
            c[0]++; if (susp) c[2]++; else c[1]++; if (t.getStatus() == TxStatus.BLOCKED) c[3]++;
            if (t.getRiskScore() != null) analysed++;
            if (susp) suspicious++;
            if (t.getStatus() == TxStatus.BLOCKED) blocked++;
            if (t.getStatus() == TxStatus.COMPLETED) { completed++; volume = volume.add(t.getAmount()); vol.merge(d, t.getAmount(), BigDecimal::add); }
            if (t.getRiskLevel() != null) risk.merge(t.getRiskLevel().name(), 1L, Long::sum);
            double a = t.getAmount().doubleValue();
            buckets[a < 1000 ? 0 : a < 5000 ? 1 : a < 10000 ? 2 : a < 25000 ? 3 : a <= 50000 ? 4 : 5]++;
            status.merge(t.getStatus().name(), 1L, Long::sum);
        }
        List<Map<String, Object>> daily = new ArrayList<>();
        cnt.forEach((d, c) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", d.toString()); m.put("total", c[0]); m.put("normal", c[1]); m.put("suspicious", c[2]); m.put("blocked", c[3]);
            m.put("volume", vol.get(d)); m.put("suspiciousRate", c[0] == 0 ? 0 : Math.round(c[2] * 1000.0 / c[0]) / 10.0);
            daily.add(m);
        });
        List<Map<String, Object>> dist = new ArrayList<>(); risk.forEach((k, v) -> dist.add(Map.of("level", k, "count", v)));
        List<Map<String, Object>> amounts = new ArrayList<>(); for (int i = 0; i < 6; i++) amounts.add(Map.of("bucket", labels[i], "count", buckets[i]));
        List<Map<String, Object>> st = new ArrayList<>(); status.forEach((k, v) -> st.add(Map.of("status", k, "count", v)));
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("analysed", analysed); totals.put("suspicious", suspicious); totals.put("blocked", blocked); totals.put("completed", completed);
        totals.put("volume", volume); totals.put("pendingReview", cases.countByStatusIn(List.of(CaseStatus.OPEN, CaseStatus.IN_REVIEW, CaseStatus.ESCALATED)));
        totals.put("transactions", (long) txs.size());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", days); out.put("totals", totals); out.put("daily", daily); out.put("riskDistribution", dist); out.put("amountDistribution", amounts); out.put("statusBreakdown", st);
        return out;
    }
}
