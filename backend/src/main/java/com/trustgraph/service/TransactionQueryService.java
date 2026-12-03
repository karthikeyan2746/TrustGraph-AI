package com.trustgraph.service;

import com.trustgraph.audit.AuditService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.repository.*;
import com.trustgraph.security.AuthPrincipal;
import com.trustgraph.validation.Sanitizer;
import java.util.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Customer-side transaction reads with object-level authorisation (a customer only ever sees own transactions). */
@Service
public class TransactionQueryService {
    private final TransactionRepository txRepo; private final WalletService walletService; private final FraudAnalysisRepository analyses;
    private final LedgerRepository ledger; private final AuditService audit; private final BeneficiaryRiskProfileRepository profiles;
    private final com.trustgraph.beneficiary.BeneficiaryRiskService riskService; private final com.trustgraph.fraud.GraphService graph;
    private final com.trustgraph.notification.NotificationService notifications;

    public TransactionQueryService(TransactionRepository txRepo, WalletService walletService, FraudAnalysisRepository analyses, LedgerRepository ledger, AuditService audit,
                                   BeneficiaryRiskProfileRepository profiles, com.trustgraph.beneficiary.BeneficiaryRiskService riskService, com.trustgraph.fraud.GraphService graph,
                                   com.trustgraph.notification.NotificationService notifications) {
        this.txRepo = txRepo; this.walletService = walletService; this.analyses = analyses; this.ledger = ledger; this.audit = audit; this.profiles = profiles;
        this.riskService = riskService; this.graph = graph; this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionDto> list(Long userId, String status, String q, int page, int size) {
        Wallet w = walletService.walletOf(userId);
        TxStatus st = null;
        if (status != null && !status.isBlank()) { try { st = TxStatus.valueOf(status); } catch (IllegalArgumentException e) { throw ApiException.badRequest("BAD_STATUS", "Unknown status filter"); } }
        return PageResponse.of(txRepo.history(w.getId(), st, q == null ? "" : q.trim(), TxStatus.COMPLETED, PageRequest.of(page, Math.min(size, 100), org.springframework.data.domain.Sort.by("createdAt").descending())),
                t -> Mappers.tx(t, w.getId(), false));
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> pending(Long userId) {
        Wallet w = walletService.walletOf(userId);
        return txRepo.pendingFor(w.getId(), List.of(TxStatus.STEP_UP_REQUIRED, TxStatus.REVIEW_PENDING)).stream().map(t -> Mappers.tx(t, w.getId(), false)).toList();
    }

    public Transaction visible(Long userId, Long txId) {
        Wallet w = walletService.walletOf(userId);
        Transaction t = txRepo.findById(txId).orElseThrow(() -> ApiException.notFound("Transaction"));
        boolean mine = t.getSenderWallet().getId().equals(w.getId()) || (t.getReceiverWallet().getId().equals(w.getId()) && t.getStatus() == TxStatus.COMPLETED);
        if (!mine) throw ApiException.notFound("Transaction");   // do not reveal existence
        return t;
    }

    @Transactional(readOnly = true)
    public TransactionDto get(Long userId, Long txId) { Wallet w = walletService.walletOf(userId); return Mappers.tx(visible(userId, txId), w.getId(), false); }

    @Transactional(readOnly = true)
    public RiskDto risk(Long userId, Long txId) {
        Transaction t = visible(userId, txId);
        if (!t.getUser().getId().equals(userId)) throw ApiException.notFound("Risk analysis");
        FraudAnalysisResult r = analyses.findByTransactionId(txId).orElseThrow(() -> ApiException.notFound("Risk analysis"));
        return Mappers.customerRisk(t, r);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> receipt(Long userId, Long txId) {
        Wallet w = walletService.walletOf(userId);
        Transaction t = visible(userId, txId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("transaction", Mappers.tx(t, w.getId(), false));
        m.put("ledger", ledger.findByTransactionId(txId).stream().filter(e -> e.getWallet().getId().equals(w.getId()))
                .map(e -> new LedgerEntryDto(e.getId(), txId, t.getReference(), e.getEntryType().name(), e.getAmount(), e.getBalanceAfter(), e.getCreatedAt())).toList());
        m.put("notice", "SIMULATED demo transaction receipt - not a real financial document.");
        return m;
    }

    /** Customer reports one of their own outgoing transfers as suspicious; feeds beneficiary intelligence. */
    @Transactional
    public void report(AuthPrincipal p, ReportTransactionRequest r, String ip) {
        Transaction t = txRepo.findById(r.transactionId()).filter(x -> x.getUser().getId().equals(p.userId())).orElseThrow(() -> ApiException.notFound("Transaction"));
        t.setReportedSuspicious(true); txRepo.save(t);
        riskService.refresh(t.getReceiverWallet());
        graph.invalidate();
        audit.log(p, "TRANSACTION_REPORTED", "TRANSACTION", t.getId(), Sanitizer.clean(r.reason()), ip);
        notifications.notify(t.getUser(), "REPORT_RECEIVED", "INFO", "Report received", "Thanks. Your report for " + t.getReference() + " was recorded and will inform our fraud analysts.", t.getId());
    }
}
