package com.trustgraph.transaction;

import com.trustgraph.audit.AuditService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.domain.TransactionStateMachine;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.fraud.GraphService;
import com.trustgraph.notification.NotificationService;
import com.trustgraph.repository.*;
import com.trustgraph.security.SecurityUtil;
import com.trustgraph.service.DeviceService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The ONLY code path that moves money. It re-verifies authorisation evidence and policy conditions at settlement time,
 * locks both wallets in id order (deadlock-free), and writes balanced DEBIT/CREDIT ledger entries atomically.
 */
@Service
public class SettlementService {
    @PersistenceContext private EntityManager em;
    private final TransactionRepository txRepo; private final WalletRepository walletRepo; private final LedgerRepository ledger;
    private final FraudAnalysisRepository analyses; private final FraudCaseRepository cases; private final StepUpChallengeRepository challenges;
    private final BeneficiaryRiskProfileRepository profiles; private final NotificationService notifications; private final AuditService audit;
    private final GraphService graph; private final DeviceService devices;

    public SettlementService(TransactionRepository txRepo, WalletRepository walletRepo, LedgerRepository ledger, FraudAnalysisRepository analyses,
                             FraudCaseRepository cases, StepUpChallengeRepository challenges, BeneficiaryRiskProfileRepository profiles,
                             NotificationService notifications, AuditService audit, GraphService graph, DeviceService devices) {
        this.txRepo = txRepo; this.walletRepo = walletRepo; this.ledger = ledger; this.analyses = analyses; this.cases = cases; this.challenges = challenges;
        this.profiles = profiles; this.notifications = notifications; this.audit = audit; this.graph = graph; this.devices = devices;
    }

    @Transactional
    public Transaction settle(Long txId) {
        Transaction tx = txRepo.lockById(txId).orElseThrow(() -> ApiException.notFound("Transaction"));
        if (tx.getStatus() == TxStatus.COMPLETED) return tx;   // idempotent
        if (!TransactionStateMachine.isSettleable(tx.getStatus()))
            throw ApiException.conflict("NOT_AUTHORISED", "Transaction is not authorised for settlement (status " + tx.getStatus() + ")");
        String problem = evidenceProblem(tx);
        if (problem != null) throw ApiException.conflict("AUTHORISATION_EVIDENCE_MISSING", problem);

        User sender = tx.getUser();
        if (!sender.isActive()) return fail(tx, "Account is not active");
        if (sender.isTransfersDisabled()) return fail(tx, "Transfers are disabled on this account");
        if (profiles.findByWalletId(tx.getReceiverWallet().getId()).map(BeneficiaryRiskProfile::isBlocked).orElse(false)) return fail(tx, "Recipient account is blocked");

        Long a = tx.getSenderWallet().getId(), b = tx.getReceiverWallet().getId();
        Wallet w1 = lock(Math.min(a, b)), w2 = lock(Math.max(a, b));
        Wallet from = a.equals(w1.getId()) ? w1 : w2, to = from == w1 ? w2 : w1;
        BigDecimal amt = tx.getAmount();
        if (from.getBalance().compareTo(amt) < 0) return fail(tx, "Insufficient balance at settlement");

        from.setBalance(from.getBalance().subtract(amt)); to.setBalance(to.getBalance().add(amt));
        walletRepo.save(from); walletRepo.save(to);
        entry(tx, from, EntryType.DEBIT, amt, from.getBalance());
        entry(tx, to, EntryType.CREDIT, amt, to.getBalance());
        TransactionStateMachine.require(tx.getStatus(), TxStatus.COMPLETED);
        tx.setStatus(TxStatus.COMPLETED); tx.setCompletedAt(Instant.now());
        txRepo.save(tx);
        devices.incrementUse(tx.getDevice());
        graph.invalidate();
        notifications.notify(sender, "TRANSFER_COMPLETED", "INFO", "Transfer completed", "Your simulated transfer " + tx.getReference() + " of INR " + amt + " was completed.", tx.getId());
        notifications.notify(to.getUser(), "FUNDS_RECEIVED", "INFO", "Funds received", "You received a simulated transfer of INR " + amt + " (" + tx.getReference() + ").", tx.getId());
        audit.log(SecurityUtil.currentOrNull(), "TRANSFER_COMPLETED", "TRANSACTION", tx.getId(), tx.getReference() + " amount=" + amt, null);
        return tx;
    }

    /** Authorisation evidence that must exist for the status being settled (cannot be bypassed by calling settle directly). */
    private String evidenceProblem(Transaction tx) {
        FraudAnalysisResult res = analyses.findByTransactionId(tx.getId()).orElse(null);
        if (res == null) return "No fraud analysis exists for this transaction";
        switch (tx.getStatus()) {
            case ALLOWED:
                return res.getDecision() == Decision.ALLOW ? null : "Fraud decision does not permit automatic settlement";
            case STEP_UP_VERIFIED:
                boolean verified = challenges.findByTransactionId(tx.getId()).stream().anyMatch(c -> c.getStatus() == ChallengeStatus.VERIFIED);
                return res.getDecision() == Decision.STEP_UP_REQUIRED && verified ? null : "Step-up verification evidence missing";
            case APPROVED:
                boolean approved = cases.findByTransactionId(tx.getId()).map(c -> c.getStatus() == CaseStatus.APPROVED).orElse(false);
                return res.getDecision() == Decision.REVIEW_PENDING && approved ? null : "Analyst approval evidence missing";
            default:
                return "Status is not settleable";
        }
    }

    private Wallet lock(Long id) {
        Wallet w = walletRepo.findById(id).orElseThrow(() -> ApiException.notFound("Wallet"));
        em.refresh(w, LockModeType.PESSIMISTIC_WRITE);   // re-read the latest committed balance under row lock
        return w;
    }

    private void entry(Transaction tx, Wallet w, EntryType type, BigDecimal amt, BigDecimal after) {
        LedgerEntry e = new LedgerEntry();
        e.setTransaction(tx); e.setWallet(w); e.setEntryType(type); e.setAmount(amt); e.setBalanceAfter(after);
        ledger.save(e);
    }

    private Transaction fail(Transaction tx, String reason) {
        TransactionStateMachine.require(tx.getStatus(), TxStatus.FAILED);
        tx.setStatus(TxStatus.FAILED); tx.setFailureReason(reason);
        txRepo.save(tx);
        notifications.notify(tx.getUser(), "TRANSFER_FAILED", "WARNING", "Transfer not completed", "Transfer " + tx.getReference() + " could not be completed: " + reason + ". No money was moved.", tx.getId());
        audit.log(SecurityUtil.currentOrNull(), "TRANSFER_FAILED", "TRANSACTION", tx.getId(), reason, null);
        return tx;
    }
}
