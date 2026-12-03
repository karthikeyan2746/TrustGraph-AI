package com.trustgraph.fraud;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.entity.*;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.repository.*;
import com.trustgraph.security.Hashing;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/** Builds the platform transfer graph, delegates real NetworkX analysis to the AI service and caches the result briefly. */
@Service
public class GraphService {
    private static final Logger log = LoggerFactory.getLogger(GraphService.class);
    public record NodeRisk(double score, List<String> reasons) {}
    public record Snapshot(Map<String, NodeRisk> nodes, List<Map<String, Object>> patterns, boolean available, long at) {}

    private final TransactionRepository txRepo; private final BeneficiaryRiskProfileRepository profiles; private final WalletRepository wallets;
    private final AiClient ai; private final ObjectMapper om; private final String salt;
    private volatile Snapshot cache;

    public GraphService(TransactionRepository txRepo, BeneficiaryRiskProfileRepository profiles, WalletRepository wallets, AiClient ai,
                        ObjectMapper om, @Value("${trustgraph.otp.secret}") String salt) {
        this.txRepo = txRepo; this.profiles = profiles; this.wallets = wallets; this.ai = ai; this.om = om; this.salt = salt;
    }

    public String anon(String account) { return "ACC-" + Hashing.sha256Hex(account + "|" + salt).substring(0, 8).toUpperCase(); }
    public void invalidate() { cache = null; }

    public Snapshot snapshot() {
        Snapshot c = cache; long now = System.currentTimeMillis();
        if (c != null && now - c.at() < (c.available() ? 60_000 : 10_000)) return c;
        synchronized (this) {
            c = cache;
            if (c != null && now - c.at() < (c.available() ? 60_000 : 10_000)) return c;
            cache = rebuild();
            return cache;
        }
    }

    public double riskFor(String account) {
        NodeRisk n = snapshot().nodes().get(account);
        return n == null ? 0.0 : n.score();
    }

    private Snapshot rebuild() {
        long now = System.currentTimeMillis();
        List<Transaction> txs = txRepo.graphEdges(Instant.now().minus(60, ChronoUnit.DAYS), List.of(TxStatus.COMPLETED, TxStatus.REVIEW_PENDING, TxStatus.BLOCKED), PageRequest.of(0, 5000));
        if (txs.isEmpty()) return new Snapshot(Map.of(), List.of(), true, now);
        List<Map<String, Object>> edges = new ArrayList<>();
        for (Transaction t : txs) edges.add(Map.of("source", t.getSenderWallet().getAccountNumber(), "target", t.getReceiverWallet().getAccountNumber(), "amount", t.getAmount()));
        List<String> flagged = profiles.findByFlaggedTrueOrBlockedTrue().stream().map(p -> p.getWallet().getAccountNumber()).toList();
        try {
            JsonNode r = ai.graph(edges, flagged);
            Map<String, NodeRisk> nodes = new HashMap<>();
            for (JsonNode n : r.path("nodes")) {
                List<String> reasons = new ArrayList<>();
                n.path("reasons").forEach(x -> reasons.add(x.asText()));
                nodes.put(n.path("account").asText(), new NodeRisk(Math.max(0, Math.min(100, n.path("risk_score").asDouble())), reasons));
            }
            List<Map<String, Object>> patterns = new ArrayList<>();
            for (JsonNode p : r.path("patterns")) patterns.add(om.convertValue(p, Map.class));
            return new Snapshot(nodes, patterns, true, now);
        } catch (RuntimeException e) {
            log.warn("Graph analysis unavailable: {}", e.getMessage());
            return new Snapshot(Map.of(), List.of(), false, now);
        }
    }

    private static BeneficiaryRiskLevel levelFor(double risk) {
        return risk >= 60 ? BeneficiaryRiskLevel.SUSPICIOUS : risk >= 35 ? BeneficiaryRiskLevel.ELEVATED_RISK : BeneficiaryRiskLevel.NORMAL;
    }

    /** Analyst/admin view: anonymised identifiers, masked accounts, full graph signals. */
    public GraphDto platformGraph() {
        Snapshot s = snapshot();
        List<Map.Entry<String, NodeRisk>> sorted = new ArrayList<>(s.nodes().entrySet());
        sorted.sort((a, b) -> Double.compare(b.getValue().score(), a.getValue().score()));
        List<Map.Entry<String, NodeRisk>> kept = sorted.size() > 200 ? sorted.subList(0, 200) : sorted;
        Set<String> keep = new HashSet<>();
        List<GraphNodeDto> nodes = new ArrayList<>();
        for (Map.Entry<String, NodeRisk> e : kept) {
            String acc = e.getKey(); keep.add(acc);
            Map<String, Object> details = new LinkedHashMap<>();
            BeneficiaryRiskLevel lvl = levelFor(e.getValue().score());
            Optional<Wallet> w = wallets.findByAccountNumber(acc);
            if (w.isPresent()) {
                Optional<BeneficiaryRiskProfile> p = profiles.findByWalletId(w.get().getId());
                details.put("walletRef", w.get().getId());
                if (p.isPresent()) {
                    BeneficiaryRiskProfile bp = p.get(); lvl = bp.getRiskLevel();
                    details.put("profileScore", bp.getRiskScore()); details.put("accountAgeDays", bp.getAccountAgeDays());
                    details.put("incoming", bp.getIncomingCount()); details.put("outgoing", bp.getOutgoingCount());
                    details.put("suspiciousCount", bp.getSuspiciousCount()); details.put("fraudReports", bp.getFraudReports());
                    details.put("flagged", bp.isFlagged()); details.put("blocked", bp.isBlocked());
                }
            }
            nodes.add(new GraphNodeDto(anon(acc), anon(acc), Mappers.mask(acc), Math.round(e.getValue().score() * 10) / 10.0, lvl.name(), false, e.getValue().reasons(), details));
        }
        List<GraphEdgeDto> edges = new ArrayList<>();
        Map<String, GraphEdgeDto> agg = new LinkedHashMap<>();
        for (Transaction t : txRepo.graphEdges(Instant.now().minus(60, ChronoUnit.DAYS), List.of(TxStatus.COMPLETED, TxStatus.REVIEW_PENDING, TxStatus.BLOCKED), PageRequest.of(0, 5000))) {
            String a = t.getSenderWallet().getAccountNumber(), b = t.getReceiverWallet().getAccountNumber();
            if (!keep.contains(a) || !keep.contains(b)) continue;
            boolean susp = t.getStatus() != TxStatus.COMPLETED || s.nodes().getOrDefault(a, new NodeRisk(0, List.of())).score() >= 60 || s.nodes().getOrDefault(b, new NodeRisk(0, List.of())).score() >= 60;
            String k = a + ">" + b;
            GraphEdgeDto prev = agg.get(k);
            agg.put(k, prev == null ? new GraphEdgeDto(anon(a), anon(b), t.getAmount(), 1, susp)
                    : new GraphEdgeDto(prev.source(), prev.target(), prev.amount().add(t.getAmount()), prev.count() + 1, prev.suspicious() || susp));
        }
        edges.addAll(agg.values());
        List<Map<String, Object>> patterns = new ArrayList<>();
        for (Map<String, Object> p : s.patterns()) {
            Map<String, Object> q = new LinkedHashMap<>(p);
            Object accs = p.get("accounts");
            if (accs instanceof List<?> l) q.put("accounts", l.stream().map(x -> anon(String.valueOf(x))).toList());
            patterns.add(q);
        }
        return new GraphDto(nodes, edges, patterns);
    }

    /** Customer view: own account + own beneficiaries/counterparties only; risk shown as a level band. */
    public GraphDto egoGraph(User user, Wallet mine, List<Beneficiary> beneficiaries) {
        Map<Long, GraphNodeDto> nodes = new LinkedHashMap<>();
        nodes.put(mine.getId(), new GraphNodeDto("me", "You", Mappers.mask(mine.getAccountNumber()), 0, "NORMAL", true, List.of(), Map.of()));
        Map<Long, String> labels = new HashMap<>();
        for (Beneficiary b : beneficiaries) {
            Wallet w = b.getTargetWallet();
            BeneficiaryRiskLevel lvl = profiles.findByWalletId(w.getId()).map(BeneficiaryRiskProfile::getRiskLevel).orElse(BeneficiaryRiskLevel.NORMAL);
            labels.put(w.getId(), b.getNickname());
            nodes.put(w.getId(), new GraphNodeDto("w" + w.getId(), b.getNickname(), Mappers.mask(w.getAccountNumber()), band(lvl), lvl.name(), false, List.of(),
                    Map.of("riskLevel", lvl.name(), "beneficiary", true)));
        }
        Map<String, GraphEdgeDto> agg = new LinkedHashMap<>();
        for (Transaction t : txRepo.relatedTo(mine.getId(), PageRequest.of(0, 300))) {
            boolean out = t.getSenderWallet().getId().equals(mine.getId());
            if (!out && t.getStatus() != TxStatus.COMPLETED) continue;
            if (t.getStatus() == TxStatus.FAILED) continue;
            Wallet other = out ? t.getReceiverWallet() : t.getSenderWallet();
            nodes.computeIfAbsent(other.getId(), id -> {
                BeneficiaryRiskLevel lvl = profiles.findByWalletId(id).map(BeneficiaryRiskProfile::getRiskLevel).orElse(BeneficiaryRiskLevel.NORMAL);
                return new GraphNodeDto("w" + id, "Account " + anon(other.getAccountNumber()), Mappers.mask(other.getAccountNumber()), band(lvl), lvl.name(), false, List.of(), Map.of("riskLevel", lvl.name()));
            });
            boolean susp = t.getStatus() == TxStatus.BLOCKED || t.getStatus() == TxStatus.REVIEW_PENDING || t.getStatus() == TxStatus.REJECTED;
            String k = (out ? "o" : "i") + other.getId();
            GraphEdgeDto p = agg.get(k);
            String s = out ? "me" : "w" + other.getId(), d = out ? "w" + other.getId() : "me";
            agg.put(k, p == null ? new GraphEdgeDto(s, d, t.getAmount(), 1, susp) : new GraphEdgeDto(s, d, p.amount().add(t.getAmount()), p.count() + 1, p.suspicious() || susp));
        }
        return new GraphDto(new ArrayList<>(nodes.values()), new ArrayList<>(agg.values()), List.of());
    }

    private static double band(BeneficiaryRiskLevel l) {
        return switch (l) { case TRUSTED -> 5; case NORMAL -> 20; case ELEVATED_RISK -> 45; case SUSPICIOUS -> 75; case BLOCKED -> 95; };
    }
}
