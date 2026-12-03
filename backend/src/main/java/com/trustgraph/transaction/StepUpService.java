package com.trustgraph.transaction;

import com.trustgraph.audit.AuditService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.domain.OtpHasher;
import com.trustgraph.domain.TransactionStateMachine;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.notification.NotificationService;
import com.trustgraph.repository.*;
import com.trustgraph.security.AuthPrincipal;
import com.trustgraph.service.OtpDelivery;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Medium-risk step-up: random 6-digit OTP, only an HMAC hash is stored, expiry + attempt limit, single use. */
@Service
public class StepUpService {
    private final StepUpChallengeRepository challenges; private final TransactionRepository txRepo; private final SettlementService settlement;
    private final NotificationService notifications; private final AuditService audit; private final OtpDelivery delivery;
    private final String secret; private final long ttlSeconds; private final int maxAttempts;

    public StepUpService(StepUpChallengeRepository challenges, TransactionRepository txRepo, SettlementService settlement, NotificationService notifications,
                         AuditService audit, OtpDelivery delivery, @Value("${trustgraph.otp.secret}") String secret,
                         @Value("${trustgraph.otp.ttl-seconds}") long ttlSeconds, @Value("${trustgraph.otp.max-attempts}") int maxAttempts) {
        this.challenges = challenges; this.txRepo = txRepo; this.settlement = settlement; this.notifications = notifications; this.audit = audit;
        this.delivery = delivery; this.secret = secret; this.ttlSeconds = ttlSeconds; this.maxAttempts = maxAttempts;
    }

    @Transactional
    public void createChallenge(Transaction tx) {
        challenges.findByTransactionId(tx.getId()).stream().filter(c -> c.getStatus() == ChallengeStatus.PENDING).forEach(c -> c.setStatus(ChallengeStatus.SUPERSEDED));
        String otp = OtpHasher.generateOtp();
        StepUpChallenge c = new StepUpChallenge();
        c.setTransaction(tx); c.setOtpHash(OtpHasher.hash(otp, tx.getReference(), secret)); c.setExpiresAt(Instant.now().plusSeconds(ttlSeconds)); c.setMaxAttempts(maxAttempts);
        challenges.save(c);
        delivery.deliver(tx.getUser(), tx.getReference(), otp);
    }

    @Transactional
    public void resend(AuthPrincipal p, Long txId) {
        Transaction tx = owned(p, txId);
        if (tx.getStatus() != TxStatus.STEP_UP_REQUIRED) throw ApiException.conflict("NOT_AWAITING_VERIFICATION", "This transfer is not awaiting verification");
        if (challenges.countByTransactionId(txId) >= 3) throw ApiException.unprocessable("RESEND_LIMIT", "Resend limit reached");
        createChallenge(tx);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Transaction verify(AuthPrincipal p, Long txId, String otp) {
        owned(p, txId);
        Transaction tx = txRepo.lockById(txId).orElseThrow(() -> ApiException.notFound("Transaction"));
        if (tx.getStatus() != TxStatus.STEP_UP_REQUIRED) throw ApiException.conflict("NOT_AWAITING_VERIFICATION", "This transfer is not awaiting verification");
        StepUpChallenge c = challenges.findFirstByTransactionIdAndStatusOrderByIdDesc(txId, ChallengeStatus.PENDING)
                .orElseThrow(() -> ApiException.conflict("NO_ACTIVE_CHALLENGE", "No active verification code. Request a new one."));
        if (c.getExpiresAt().isBefore(Instant.now())) {
            c.setStatus(ChallengeStatus.EXPIRED); challenges.save(c);
            throw ApiException.badRequest("OTP_EXPIRED", "The verification code has expired. Request a new code.");
        }
        if (!OtpHasher.matches(otp, tx.getReference(), secret, c.getOtpHash())) {
            c.setAttempts(c.getAttempts() + 1);
            if (c.getAttempts() >= c.getMaxAttempts()) {
                c.setStatus(ChallengeStatus.FAILED); challenges.save(c);
                TransactionStateMachine.require(tx.getStatus(), TxStatus.FAILED);
                tx.setStatus(TxStatus.FAILED); tx.setFailureReason("Too many incorrect verification attempts"); txRepo.save(tx);
                notifications.notify(tx.getUser(), "STEP_UP_FAILED", "CRITICAL", "Verification failed", "Transfer " + tx.getReference() + " was cancelled after too many incorrect codes. If this was not you, change your password.", tx.getId());
                audit.log(p, "STEP_UP_FAILED", "TRANSACTION", txId, "max attempts", null);
                throw ApiException.unprocessable("TOO_MANY_ATTEMPTS", "Too many incorrect attempts. The transfer was cancelled.");
            }
            challenges.save(c);
            throw ApiException.badRequest("INVALID_OTP", "Incorrect code. " + (c.getMaxAttempts() - c.getAttempts()) + " attempt(s) remaining.");
        }
        c.setStatus(ChallengeStatus.VERIFIED); c.setVerifiedAt(Instant.now()); challenges.save(c);   // single use
        TransactionStateMachine.require(tx.getStatus(), TxStatus.STEP_UP_VERIFIED);
        tx.setStatus(TxStatus.STEP_UP_VERIFIED); txRepo.save(tx);
        audit.log(p, "STEP_UP_VERIFIED", "TRANSACTION", txId, null, null);
        return settlement.settle(txId);   // re-checks balance, account state and evidence
    }

    private Transaction owned(AuthPrincipal p, Long txId) {
        return txRepo.findById(txId).filter(t -> t.getUser().getId().equals(p.userId())).orElseThrow(() -> ApiException.notFound("Transaction"));
    }
}
