package com.trustgraph.transaction;

import com.trustgraph.audit.AuditService;
import com.trustgraph.beneficiary.BeneficiaryRiskService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.domain.RiskPolicy.Thresholds;
import com.trustgraph.domain.TransactionStateMachine;
import com.trustgraph.dto.Dtos.TransferRequest;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.fraud.*;
import com.trustgraph.notification.NotificationService;
import com.trustgraph.repository.*;
import com.trustgraph.security.AuthPrincipal;
import com.trustgraph.security.ClientContext;
import com.trustgraph.service.DeviceService;
import com.trustgraph.service.SystemConfigService;
import com.trustgraph.validation.Sanitizer;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Orchestrates: create (CREATED) -> analyse (RISK_ANALYSIS) -> [AI call outside DB tx] -> decide.
 * Each phase is its own DB transaction so the slow network call never holds locks or connections.
 */
@Service
public class TransferService {
    static final List<TxStatus> RESERVING = List.of(TxStatus.ALLOWED, TxStatus.STEP_UP_REQUIRED, TxStatus.STEP_UP_VERIFIED, TxStatus.REVIEW_PENDING, TxStatus.APPROVED);
    static final List<TxStatus> COUNTED = List.of(TxStatus.COMPLETED, TxStatus.ALLOWED, TxStatus.STEP_UP_REQUIRED, TxStatus.STEP_UP_VERIFIED, TxStatus.REVIEW_PENDING, TxStatus.APPROVED);
    private static final SecureRandom RNG = new SecureRandom();
    record Prepared(Map<String, Object> features, Thresholds thresholds, RuleEngine.RuleResult rules, String reference) {}

    private final TransactionRepository txRepo; private final WalletRepository walletRepo; private final BeneficiaryRepository benRepo; private final UserRepository userRepo;
    private final DeviceService deviceService; private final FeatureExtractor extractor; private final RuleEngine ruleEngine; private final FraudDecisionService fraud;
    private final SystemConfigService cfg; private final SettlementService settlement; private final StepUpService stepUp; private final FraudCaseRepository cases;
    private final NotificationService notifications; private final AuditService audit; private final BeneficiaryRiskService riskService; private final TransactionTemplate tt;

    public TransferService(TransactionRepository txRepo, WalletRepository walletRepo, BeneficiaryRepository benRepo, UserRepository userRepo, DeviceService deviceService,
                           FeatureExtractor extractor, RuleEngine ruleEngine, FraudDecisionService fraud, SystemConfigService cfg, SettlementService settlement,
                           StepUpService stepUp, FraudCaseRepository cases, NotificationService notifications, AuditService audit,
                           BeneficiaryRiskService riskService, TransactionTemplate tt) {
        this.txRepo = txRepo; this.walletRepo = walletRepo; this.benRepo = benRepo; this.userRepo = userRepo; this.deviceService = deviceService; this.extractor = extractor;
        this.ruleEngine = ruleEngine; this.fraud = fraud; this.cfg = cfg; this.settlement = settlement; this.stepUp = stepUp; this.cases = cases;
        this.notifications = notifications; this.audit = audit; this.riskService = riskService; this.tt = tt;
    }

    public TransferOutcome transfer(AuthPrincipal p, TransferRequest req, ClientContext ctx) {
        User user = userRepo.findById(p.userId()).orElseThrow(() -> ApiException.notFound("User"));
        if (user.isTransfersDisabled()) throw ApiException.forbidden("TRANSFERS_DISABLED", "Transfers are temporarily disabled on your account. Re-enable them in the Security Centre.");
        Optional<Transaction> existing = txRepo.findByUserIdAndIdempotencyKey(user.getId(), req.idempotencyKey());
        if (existing.isPresent()) return replay(existing.get(), req);

        Long txId;
        try {
            txId = tt.execute(s -> create(user, req, ctx, p));
        } catch (DataIntegrityViolationException e) {   // concurrent duplicate with the same idempotency key
            Optional<Transaction> dup = txRepo.findByUserIdAndIdempotencyKey(user.getId(), req.idempotencyKey());
            if (dup.isPresent()) return replay(dup.get(), req);
            throw e;
        }
        Prepared prepared = tt.execute(s -> prepare(txId, ctx));
        FraudDecisionService.AiOutcome outcome = fraud.callAi(prepared.reference(), prepared.features(), prepared.thresholds());   // no DB tx held
        Transaction result = tt.execute(s -> decide(txId, prepared, outcome, p, ctx));
        return new TransferOutcome(result, false);
    }

    private TransferOutcome replay(Transaction t, TransferRequest req) {
        boolean same = t.getBeneficiary() != null && t.getBeneficiary().getId().equals(req.beneficiaryId()) && t.getAmount().compareTo(req.amount()) == 0;
        if (!same) throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED", "This idempotency key was already used for a different transfer");
        if ((t.getStatus() == TxStatus.CREATED || t.getStatus() == TxStatus.RISK_ANALYSIS) && t.getCreatedAt().isBefore(Instant.now().minus(2, ChronoUnit.MINUTES))) {
            t.setStatus(TxStatus.FAILED); t.setFailureReason("Processing was interrupted"); txRepo.save(t);
        }
        return new TransferOutcome(t, true);
    }

    private Long create(User user, TransferRequest req, ClientContext ctx, AuthPrincipal p) {
        Beneficiary ben = benRepo.findByIdAndOwnerId(req.beneficiaryId(), user.getId()).filter(b -> "ACTIVE".equals(b.getStatus())).orElseThrow(() -> ApiException.notFound("Beneficiary"));
        Wallet sender = walletRepo.findByUserId(user.getId()).orElseThrow(() -> ApiException.notFound("Wallet"));
        Wallet receiver = ben.getTargetWallet();
        if (receiver.getId().equals(sender.getId())) throw ApiException.badRequest("SELF_TRANSFER", "You cannot transfer to your own account");
        BigDecimal amount = req.amount().setScale(2, java.math.RoundingMode.UNNECESSARY);
        if (amount.compareTo(cfg.maxTransfer()) > 0) throw ApiException.unprocessable("AMOUNT_LIMIT", "Amount exceeds the maximum single transfer limit");
        BigDecimal reserved = txRepo.sumByStatuses(sender.getId(), RESERVING);
        BigDecimal available = sender.getBalance().subtract(reserved);
        if (amount.compareTo(available) > 0) {
            audit.log(p, "TRANSFER_REJECTED_INSUFFICIENT_BALANCE", "WALLET", sender.getId(), "amount=" + amount, ctx.ip());
            throw ApiException.unprocessable("INSUFFICIENT_BALANCE", "Insufficient available balance");
        }
        Transaction t = new Transaction();
        t.setReference(newReference()); t.setUser(user); t.setIdempotencyKey(req.idempotencyKey()); t.setSenderWallet(sender); t.setReceiverWallet(receiver);
        t.setBeneficiary(ben); t.setAmount(amount); t.setNote(Sanitizer.clean(req.note())); t.setStatus(TxStatus.CREATED); t.setIpAddress(ctx.ip());
        t.setSimLocation(ctx.simLocation());
        t = txRepo.saveAndFlush(t);
        audit.log(p, "TRANSFER_INITIATED", "TRANSACTION", t.getId(), t.getReference() + " amount=" + amount, ctx.ip());
        return t.getId();
    }

    private Prepared prepare(Long txId, ClientContext ctx) {
        Transaction tx = txRepo.findById(txId).orElseThrow();
        TransactionStateMachine.require(tx.getStatus(), TxStatus.RISK_ANALYSIS);
        tx.setStatus(TxStatus.RISK_ANALYSIS);
        DeviceService.DeviceInfo di = deviceService.observe(tx.getUser(), ctx);
        tx.setDevice(di.device());
        BeneficiaryRiskProfile profile = riskService.refresh(tx.getReceiverWallet());
        Map<String, Object> features = extractor.extract(tx, tx.getBeneficiary(), di, ctx, profile);
        BigDecimal daily = txRepo.sumSince(tx.getSenderWallet().getId(), Instant.now().minus(24, ChronoUnit.HOURS), tx.getId(), COUNTED).add(tx.getAmount());
        RuleEngine.RuleResult rules = ruleEngine.evaluate(tx, features, profile, daily);
        txRepo.save(tx);
        return new Prepared(features, cfg.thresholds(), rules, tx.getReference());
    }

    private Transaction decide(Long txId, Prepared pr, FraudDecisionService.AiOutcome outcome, AuthPrincipal p, ClientContext ctx) {
        Transaction tx = txRepo.findById(txId).orElseThrow();
        FraudAnalysisResult res = fraud.analyzeAndStore(tx, pr.features(), outcome, pr.rules(), pr.thresholds());
        tx.setRiskScore(res.getFinalScore()); tx.setRiskLevel(res.getRiskLevel()); tx.setDecision(res.getDecision());
        User user = tx.getUser();
        String amt = "INR " + tx.getAmount().toPlainString();
        switch (res.getDecision()) {
            case ALLOW -> {
                move(tx, TxStatus.ALLOWED);
                tx = settlement.settle(txId);
            }
            case STEP_UP_REQUIRED -> {
                move(tx, TxStatus.STEP_UP_REQUIRED);
                stepUp.createChallenge(tx);
                notifications.notify(user, "STEP_UP_REQUIRED", "WARNING", "Verification required",
                        "TrustGraph AI detected an unusual transfer attempt of " + amt + ". Additional verification is required.", tx.getId());
            }
            case REVIEW_PENDING -> {
                move(tx, TxStatus.REVIEW_PENDING);
                FraudCase c = new FraudCase(); c.setTransaction(tx); c.setStatus(CaseStatus.OPEN);
                cases.save(c);
                notifications.notify(user, "REVIEW_PENDING", "WARNING", "Transfer under review",
                        "Your transfer of " + amt + " is being reviewed by our fraud team. You will be notified of the outcome.", tx.getId());
            }
            case BLOCKED -> {
                move(tx, TxStatus.BLOCKED);
                tx.setFailureReason("Blocked by fraud policy");
                txRepo.save(tx);
                notifications.notify(user, "TRANSFER_BLOCKED", "CRITICAL", "Transfer blocked",
                        "TrustGraph AI blocked a transfer of " + amt + " to protect your account. If this was not you, change your password and report it.", tx.getId());
            }
        }
        audit.log(p, "FRAUD_DECISION", "TRANSACTION", tx.getId(), "score=" + res.getFinalScore() + " decision=" + res.getDecision() + " model=" + res.getModelStatus(), ctx.ip());
        return tx;
    }

    private void move(Transaction tx, TxStatus to) {
        TransactionStateMachine.require(tx.getStatus(), to);
        tx.setStatus(to);
        txRepo.save(tx);
    }

    static String newReference() {
        String d = DateTimeFormatter.ofPattern("yyMMdd").withZone(ZoneId.of("Asia/Kolkata")).format(Instant.now());
        StringBuilder sb = new StringBuilder("TXN-" + d + "-");
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        for (int i = 0; i < 8; i++) sb.append(alphabet.charAt(RNG.nextInt(alphabet.length())));
        return sb.toString();
    }
}
