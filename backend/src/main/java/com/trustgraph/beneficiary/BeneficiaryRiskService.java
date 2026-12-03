package com.trustgraph.beneficiary;

import com.trustgraph.domain.Enums.*;
import com.trustgraph.entity.*;
import com.trustgraph.fraud.GraphService;
import com.trustgraph.mapper.Json;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.repository.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** TrustGraph beneficiary intelligence: transparent risk score (0-100) and level per receiving wallet. */
@Service
public class BeneficiaryRiskService {
    static final List<TxStatus> BAD = List.of(TxStatus.REVIEW_PENDING, TxStatus.BLOCKED, TxStatus.REJECTED);
    private final BeneficiaryRiskProfileRepository profiles; private final TransactionRepository txRepo; private final GraphService graph;

    public BeneficiaryRiskService(BeneficiaryRiskProfileRepository profiles, TransactionRepository txRepo, GraphService graph) {
        this.profiles = profiles; this.txRepo = txRepo; this.graph = graph;
    }

    @Transactional
    public BeneficiaryRiskProfile ensure(Wallet w) {
        Optional<BeneficiaryRiskProfile> p = profiles.findByWalletId(w.getId());
        if (p.isPresent() && p.get().getUpdatedAt() != null && p.get().getUpdatedAt().isAfter(Instant.now().minus(5, ChronoUnit.MINUTES))) return p.get();
        return refresh(w);
    }

    @Transactional
    public BeneficiaryRiskProfile refresh(Wallet w) {
        BeneficiaryRiskProfile p = profiles.findByWalletId(w.getId()).orElseGet(() -> { BeneficiaryRiskProfile n = new BeneficiaryRiskProfile(); n.setWallet(w); return n; });
        int age = (int) ChronoUnit.DAYS.between(w.getCreatedAt() == null ? Instant.now() : w.getCreatedAt(), Instant.now());
        int in = (int) txRepo.countIncoming(w.getId(), TxStatus.COMPLETED), out = (int) txRepo.countOutgoing(w.getId(), TxStatus.COMPLETED);
        int bad = (int) txRepo.countIncomingBad(w.getId(), BAD), reports = (int) txRepo.countReportedAgainst(w.getId());
        long in24 = txRepo.countIncomingSince(w.getId(), Instant.now().minus(24, ChronoUnit.HOURS), TxStatus.COMPLETED);
        double g = graph.riskFor(w.getAccountNumber());
        double score = 0; List<String> factors = new ArrayList<>();
        if (age < 7) { score += 20; factors.add("Account created less than 7 days ago"); } else if (age < 30) { score += 10; factors.add("Account is less than 30 days old"); }
        if (bad > 0) { score += Math.min(40, bad * 10); factors.add(bad + " incoming transfer(s) held, rejected or blocked"); }
        if (reports > 0) { score += Math.min(40, reports * 20); factors.add(reports + " customer fraud report(s)"); }
        if (p.isFlagged()) { score += 50; factors.add("Flagged by a fraud analyst"); }
        if (g > 0) { score += g * 0.30; if (g >= 40) factors.add("Connected to suspicious account network"); }
        if (in24 >= 8) { score += 10; factors.add("Unusual incoming transfer frequency"); }
        if (p.isFlagged()) score = Math.max(score, 60);
        score = Math.min(100, score);
        BeneficiaryRiskLevel level = p.isBlocked() ? BeneficiaryRiskLevel.BLOCKED : score >= 60 ? BeneficiaryRiskLevel.SUSPICIOUS : score >= 35 ? BeneficiaryRiskLevel.ELEVATED_RISK
                : (score < 10 && in >= 5 && age >= 30 && bad == 0 && reports == 0) ? BeneficiaryRiskLevel.TRUSTED : BeneficiaryRiskLevel.NORMAL;
        p.setRiskScore(Mappers.bd(score)); p.setRiskLevel(level); p.setAccountAgeDays(age); p.setIncomingCount(in); p.setOutgoingCount(out);
        p.setSuspiciousCount(bad); p.setFraudReports(reports); p.setGraphRisk(Mappers.bd(g)); p.setFactorsJson(Json.write(factors));
        return profiles.save(p);
    }

    /** Customer-safe warnings (no internal scores or rule details). */
    public List<String> warnings(BeneficiaryRiskProfile p) {
        List<String> w = new ArrayList<>();
        switch (p.getRiskLevel()) {
            case BLOCKED -> w.add("This account has been blocked for your protection. Transfers are not possible.");
            case SUSPICIOUS -> w.add("This account shows suspicious activity on TrustGraph. Do not send money unless you are certain you trust the recipient.");
            case ELEVATED_RISK -> w.add("This account has an elevated risk profile. Extra verification may be required.");
            default -> { }
        }
        if (p.getAccountAgeDays() < 7 && p.getRiskLevel() != BeneficiaryRiskLevel.BLOCKED) w.add("This is a very new account.");
        return w;
    }
}
