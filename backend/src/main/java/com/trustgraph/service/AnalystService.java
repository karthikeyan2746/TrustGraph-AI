package com.trustgraph.service;

import com.trustgraph.audit.AuditService;
import com.trustgraph.beneficiary.BeneficiaryRiskService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.domain.TransactionStateMachine;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.fraud.GraphService;
import com.trustgraph.mapper.*;
import com.trustgraph.notification.NotificationService;
import com.trustgraph.repository.*;
import com.trustgraph.security.AuthPrincipal;
import com.trustgraph.transaction.SettlementService;
import com.trustgraph.validation.Sanitizer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalystService {
    private static final List<CaseStatus> ACTIVE = List.of(CaseStatus.OPEN, CaseStatus.IN_REVIEW, CaseStatus.ESCALATED);
    private static final List<CaseStatus> HISTORY = List.of(CaseStatus.APPROVED, CaseStatus.REJECTED, CaseStatus.CLOSED);

    private final FraudCaseRepository cases; private final CaseNoteRepository notes; private final TransactionRepository txRepo; private final FraudAnalysisRepository analyses;
    private final BeneficiaryRiskProfileRepository profiles; private final WalletRepository wallets; private final UserRepository users; private final SettlementService settlement;
    private final NotificationService notifications; private final AuditService audit; private final BeneficiaryRiskService riskService; private final GraphService graph;

    public AnalystService(FraudCaseRepository cases, CaseNoteRepository notes, TransactionRepository txRepo, FraudAnalysisRepository analyses, BeneficiaryRiskProfileRepository profiles,
                          WalletRepository wallets, UserRepository users, SettlementService settlement, NotificationService notifications, AuditService audit,
                          BeneficiaryRiskService riskService, GraphService graph) {
        this.cases = cases; this.notes = notes; this.txRepo = txRepo; this.analyses = analyses; this.profiles = profiles; this.wallets = wallets; this.users = users;
        this.settlement = settlement; this.notifications = notifications; this.audit = audit; this.riskService = riskService; this.graph = graph;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> list(String filter, String q, int page, int size) {
        List<CaseStatus> st = switch (filter == null ? "ACTIVE" : filter) {
            case "HISTORY" -> HISTORY;
            case "ALL" -> List.of(CaseStatus.values());
            case "ACTIVE" -> ACTIVE;
            default -> { try { yield List.of(CaseStatus.valueOf(filter)); } catch (IllegalArgumentException e) { yield ACTIVE; } }
        };
        Page<FraudCase> p = cases.search(st, q == null ? "" : q.trim(), PageRequest.of(page, Math.min(size, 100)));
        return PageResponse.of(p, this::summary);
    }

    Map<String, Object> summary(FraudCase c) {
        Transaction t = c.getTransaction();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId()); m.put("status", c.getStatus().name()); m.put("transactionId", t.getId()); m.put("reference", t.getReference()); m.put("transactionStatus", t.getStatus().name());
        m.put("customerAccount", graph.anon(t.getSenderWallet().getAccountNumber())); m.put("recipientAccount", graph.anon(t.getReceiverWallet().getAccountNumber()));
        m.put("customerMasked", Mappers.mask(t.getSenderWallet().getAccountNumber())); m.put("recipientMasked", Mappers.mask(t.getReceiverWallet().getAccountNumber()));
        m.put("amount", t.getAmount()); m.put("riskScore", t.getRiskScore()); m.put("riskLevel", t.getRiskLevel() == null ? null : t.getRiskLevel().name());
        m.put("escalated", c.isEscalated()); m.put("investigated", c.isInvestigated()); m.put("assignedTo", c.getAssignedAnalyst() == null ? null : c.getAssignedAnalyst().getFullName());
        m.put("createdAt", c.getCreatedAt()); m.put("resolvedAt", c.getResolvedAt()); m.put("resolution", c.getResolution()); m.put("transactionAt", t.getCreatedAt());
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> detail(Long id) {
        FraudCase c = cases.findById(id).orElseThrow(() -> ApiException.notFound("Case"));
        Transaction t = c.getTransaction();
        Map<String, Object> m = summary(c);
        FraudAnalysisResult r = analyses.findByTransactionId(t.getId()).orElse(null);
        m.put("analysis", r == null ? null : Mappers.analystAnalysis(r));
        Wallet rw = t.getReceiverWallet();
        BeneficiaryRiskProfile bp = profiles.findByWalletId(rw.getId()).orElse(null);
        Map<String, Object> prof = new LinkedHashMap<>();
        prof.put("walletRef", rw.getId());
        if (bp != null) {
            prof.put("score", bp.getRiskScore()); prof.put("level", bp.getRiskLevel().name()); prof.put("accountAgeDays", bp.getAccountAgeDays());
            prof.put("incoming", bp.getIncomingCount()); prof.put("outgoing", bp.getOutgoingCount()); prof.put("suspiciousCount", bp.getSuspiciousCount());
            prof.put("fraudReports", bp.getFraudReports()); prof.put("flagged", bp.isFlagged()); prof.put("flagReason", bp.getFlagReason()); prof.put("blocked", bp.isBlocked());
            prof.put("factors", Json.stringList(bp.getFactorsJson()));
        }
        m.put("recipientProfile", prof);
        Wallet sw = t.getSenderWallet();
        Map<String, Object> sender = new LinkedHashMap<>();
        sender.put("accountAgeDays", ChronoUnit.DAYS.between(t.getUser().getCreatedAt(), Instant.now()));
        sender.put("completedTransfers", txRepo.countOutgoing(sw.getId(), TxStatus.COMPLETED));
        sender.put("priorSuspicious", txRepo.countPriorSuspicious(sw.getId(), t.getId(), List.of(TxStatus.REVIEW_PENDING, TxStatus.BLOCKED, TxStatus.REJECTED)));
        m.put("sender", sender);
        List<Map<String, Object>> related = new ArrayList<>();
        for (Transaction x : txRepo.relatedTo(rw.getId(), PageRequest.of(0, 10))) {
            if (x.getId().equals(t.getId())) continue;
            boolean in = x.getReceiverWallet().getId().equals(rw.getId());
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("reference", x.getReference()); e.put("amount", x.getAmount()); e.put("status", x.getStatus().name()); e.put("riskLevel", x.getRiskLevel() == null ? null : x.getRiskLevel().name());
            e.put("direction", in ? "INCOMING" : "OUTGOING"); e.put("counterparty", graph.anon((in ? x.getSenderWallet() : x.getReceiverWallet()).getAccountNumber())); e.put("createdAt", x.getCreatedAt());
            related.add(e);
        }
        m.put("relatedActivity", related);
        GraphService.NodeRisk nr = graph.snapshot().nodes().get(rw.getAccountNumber());
        Map<String, Object> gi = new LinkedHashMap<>();
        gi.put("recipientGraphRisk", nr == null ? 0 : nr.score()); gi.put("reasons", nr == null ? List.of() : nr.reasons());
        List<Map<String, Object>> pats = new ArrayList<>();
        for (Map<String, Object> p : graph.snapshot().patterns()) {
            if (p.get("accounts") instanceof List<?> l && l.contains(rw.getAccountNumber())) pats.add(Map.of("type", p.get("type"), "size", l.size()));
        }
        gi.put("patterns", pats);
        m.put("graphIndicators", gi);
        List<Map<String, Object>> ns = new ArrayList<>();
        for (CaseNote n : notes.findByFraudCaseIdOrderByCreatedAtAsc(id)) ns.add(Map.of("id", n.getId(), "author", n.getAuthor().getFullName(), "text", n.getNote(), "createdAt", n.getCreatedAt()));
        m.put("notes", ns);
        return m;
    }

    @Transactional
    public Map<String, Object> approve(AuthPrincipal a, Long caseId, String note, String ip) {
        FraudCase c = openCase(caseId);
        Transaction tx = txRepo.lockById(c.getTransaction().getId()).orElseThrow();
        if (tx.getStatus() != TxStatus.REVIEW_PENDING) throw ApiException.conflict("INVALID_STATE", "Transaction is no longer awaiting review");
        c.setStatus(CaseStatus.APPROVED); c.setAssignedAnalyst(users.findById(a.userId()).orElseThrow()); c.setResolution(clean(note, "Approved by analyst"));
        c.setResolvedAt(Instant.now()); c.setInvestigated(true); if (c.getInvestigatedAt() == null) c.setInvestigatedAt(Instant.now());
        cases.save(c);
        TransactionStateMachine.require(tx.getStatus(), TxStatus.APPROVED);
        tx.setStatus(TxStatus.APPROVED); txRepo.save(tx);
        Transaction done = settlement.settle(tx.getId());   // fresh balance / account / evidence checks
        audit.log(a, "CASE_APPROVED", "CASE", caseId, tx.getReference() + " -> " + done.getStatus() + (note == null ? "" : " note=" + clean(note, "")), ip);
        if (done.getStatus() == TxStatus.COMPLETED)
            notifications.notify(done.getUser(), "REVIEW_APPROVED", "INFO", "Transfer approved", "Your transfer " + done.getReference() + " passed security review and was completed.", done.getId());
        return summary(c);
    }

    @Transactional
    public Map<String, Object> reject(AuthPrincipal a, Long caseId, String note, String ip) {
        FraudCase c = openCase(caseId);
        Transaction tx = txRepo.lockById(c.getTransaction().getId()).orElseThrow();
        if (tx.getStatus() != TxStatus.REVIEW_PENDING) throw ApiException.conflict("INVALID_STATE", "Transaction is no longer awaiting review");
        c.setStatus(CaseStatus.REJECTED); c.setAssignedAnalyst(users.findById(a.userId()).orElseThrow()); c.setResolution(clean(note, "Rejected by analyst"));
        c.setResolvedAt(Instant.now()); c.setInvestigated(true); if (c.getInvestigatedAt() == null) c.setInvestigatedAt(Instant.now());
        cases.save(c);
        TransactionStateMachine.require(tx.getStatus(), TxStatus.REJECTED);
        tx.setStatus(TxStatus.REJECTED); tx.setFailureReason("Rejected after security review"); txRepo.save(tx);   // no ledger entries are created
        graph.invalidate();
        audit.log(a, "CASE_REJECTED", "CASE", caseId, tx.getReference(), ip);
        notifications.notify(tx.getUser(), "REVIEW_REJECTED", "WARNING", "Transfer rejected", "Your transfer " + tx.getReference() + " was rejected after security review. No money was moved.", tx.getId());
        return summary(c);
    }

    @Transactional
    public Map<String, Object> addNote(AuthPrincipal a, Long caseId, String text, String ip) {
        FraudCase c = cases.findById(caseId).orElseThrow(() -> ApiException.notFound("Case"));
        CaseNote n = new CaseNote(); n.setFraudCase(c); n.setAuthor(users.findById(a.userId()).orElseThrow()); n.setNote(Sanitizer.clean(text));
        notes.save(n);
        if (c.getStatus() == CaseStatus.OPEN) { c.setStatus(CaseStatus.IN_REVIEW); cases.save(c); }
        audit.log(a, "CASE_NOTE_ADDED", "CASE", caseId, null, ip);
        return Map.of("id", n.getId(), "author", n.getAuthor().getFullName(), "text", n.getNote(), "createdAt", n.getCreatedAt());
    }

    @Transactional
    public Map<String, Object> markInvestigated(AuthPrincipal a, Long caseId, String ip) {
        FraudCase c = cases.findById(caseId).orElseThrow(() -> ApiException.notFound("Case"));
        c.setInvestigated(true); c.setInvestigatedAt(Instant.now());
        if (c.getStatus() == CaseStatus.OPEN) c.setStatus(CaseStatus.IN_REVIEW);
        cases.save(c);
        audit.log(a, "CASE_MARKED_INVESTIGATED", "CASE", caseId, null, ip);
        return summary(c);
    }

    @Transactional
    public Map<String, Object> escalate(AuthPrincipal a, Long caseId, String note, String ip) {
        FraudCase c = openCase(caseId);
        c.setEscalated(true); c.setStatus(CaseStatus.ESCALATED); cases.save(c);
        if (note != null && !note.isBlank()) { CaseNote n = new CaseNote(); n.setFraudCase(c); n.setAuthor(users.findById(a.userId()).orElseThrow()); n.setNote("Escalated: " + Sanitizer.clean(note)); notes.save(n); }
        audit.log(a, "CASE_ESCALATED", "CASE", caseId, null, ip);
        return summary(c);
    }

    @Transactional
    public Map<String, Object> flagBeneficiary(AuthPrincipal a, Long walletId, String reason, String ip) {
        Wallet w = wallets.findById(walletId).orElseThrow(() -> ApiException.notFound("Beneficiary"));
        BeneficiaryRiskProfile p = profiles.findByWalletId(walletId).orElseGet(() -> riskService.refresh(w));
        p.setFlagged(true); p.setFlagReason(Sanitizer.clean(reason)); profiles.save(p);
        graph.invalidate();
        p = riskService.refresh(w);
        audit.log(a, "BENEFICIARY_FLAGGED", "WALLET", walletId, Sanitizer.clean(reason), ip);
        return Map.of("walletRef", walletId, "level", p.getRiskLevel().name(), "score", p.getRiskScore(), "flagged", true);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> beneficiaryIntelligence() {
        List<Map<String, Object>> out = new ArrayList<>();
        profiles.findAll(Sort.by(Sort.Direction.DESC, "riskScore")).forEach(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("walletRef", p.getWallet().getId()); m.put("account", graph.anon(p.getWallet().getAccountNumber())); m.put("masked", Mappers.mask(p.getWallet().getAccountNumber()));
            m.put("score", p.getRiskScore()); m.put("level", p.getRiskLevel().name()); m.put("accountAgeDays", p.getAccountAgeDays()); m.put("incoming", p.getIncomingCount());
            m.put("outgoing", p.getOutgoingCount()); m.put("suspiciousCount", p.getSuspiciousCount()); m.put("fraudReports", p.getFraudReports());
            m.put("flagged", p.isFlagged()); m.put("blocked", p.isBlocked()); m.put("graphRisk", p.getGraphRisk()); m.put("factors", Json.stringList(p.getFactorsJson()));
            out.add(m);
        });
        return out;
    }

    private FraudCase openCase(Long id) {
        FraudCase c = cases.findById(id).orElseThrow(() -> ApiException.notFound("Case"));
        if (!ACTIVE.contains(c.getStatus())) throw ApiException.conflict("CASE_CLOSED", "This case has already been resolved");
        return c;
    }
    private static String clean(String s, String def) { String v = Sanitizer.clean(s); return v == null || v.isBlank() ? def : v; }
}
