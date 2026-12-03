package com.trustgraph.transaction;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.trustgraph.audit.AuditService;
import com.trustgraph.beneficiary.BeneficiaryRiskService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.domain.RiskPolicy.Thresholds;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TransferServiceTest {
    @Mock TransactionRepository txRepo; @Mock WalletRepository walletRepo; @Mock BeneficiaryRepository benRepo; @Mock UserRepository userRepo; @Mock DeviceService deviceService;
    @Mock FeatureExtractor extractor; @Mock RuleEngine ruleEngine; @Mock FraudDecisionService fraud; @Mock SystemConfigService cfg; @Mock SettlementService settlement;
    @Mock StepUpService stepUp; @Mock FraudCaseRepository cases; @Mock NotificationService notifications; @Mock AuditService audit; @Mock BeneficiaryRiskService riskService;
    @Mock TransactionTemplate tt;
    Transaction lastTx;
    TransferService svc; User user; Wallet mine, theirs; Beneficiary ben; AuthPrincipal p; ClientContext ctx = new ClientContext("127.0.0.1", "JUnit", "dev1", null);

    @BeforeEach @SuppressWarnings("unchecked") void setUp() {
        svc = new TransferService(txRepo, walletRepo, benRepo, userRepo, deviceService, extractor, ruleEngine, fraud, cfg, settlement, stepUp, cases, notifications, audit, riskService, tt);
        when(tt.execute(any())).thenAnswer(i -> ((TransactionCallback<Object>) i.getArgument(0)).doInTransaction(null));
        user = new User(); user.setId(1L); user.setCreatedAt(Instant.now());
        mine = new Wallet(); mine.setId(10L); mine.setBalance(new BigDecimal("1000.00")); mine.setUser(user); mine.setAccountNumber("TG0000000010");
        User other = new User(); other.setId(2L);
        theirs = new Wallet(); theirs.setId(20L); theirs.setUser(other); theirs.setAccountNumber("TG0000000020");
        ben = new Beneficiary(); ben.setId(3L); ben.setOwner(user); ben.setTargetWallet(theirs); ben.setStatus("ACTIVE"); ben.setCreatedAt(Instant.now());
        p = new AuthPrincipal(1L, "a@x", "CUSTOMER");
        when(userRepo.findById(1L)).thenReturn(Optional.of(user)); when(walletRepo.findByUserId(1L)).thenReturn(Optional.of(mine));
        when(benRepo.findByIdAndOwnerId(3L, 1L)).thenReturn(Optional.of(ben));
        when(txRepo.findByUserIdAndIdempotencyKey(any(), any())).thenReturn(Optional.empty());
        when(txRepo.sumByStatuses(any(), any())).thenReturn(BigDecimal.ZERO);
        when(cfg.maxTransfer()).thenReturn(new BigDecimal("500000")); when(cfg.thresholds()).thenReturn(Thresholds.defaults());
        when(txRepo.saveAndFlush(any())).thenAnswer(i -> { lastTx = i.getArgument(0); lastTx.setId(99L); return lastTx; });
        when(txRepo.save(any())).thenAnswer(i -> i.getArgument(0));
    }
    TransferRequest req(String amt, String key) { return new TransferRequest(3L, new BigDecimal(amt), "test", key); }

    @Test void insufficientBalanceIsRejectedWithNoTransactionOrLedger() {
        ApiException e = assertThrows(ApiException.class, () -> svc.transfer(p, req("5000.00", "key-00000001"), ctx));
        assertEquals("INSUFFICIENT_BALANCE", e.getCode());
        verify(txRepo, never()).saveAndFlush(any()); verify(settlement, never()).settle(any());
        assertEquals(new BigDecimal("1000.00"), mine.getBalance());
    }
    @Test void reservedFundsReduceAvailableBalance() {
        when(txRepo.sumByStatuses(any(), any())).thenReturn(new BigDecimal("800.00"));
        assertThrows(ApiException.class, () -> svc.transfer(p, req("500.00", "key-00000002"), ctx));
    }
    @Test void duplicateIdempotencyKeyReturnsPreviousResultWithoutNewTransfer() {
        Transaction prev = new Transaction(); prev.setId(50L); prev.setBeneficiary(ben); prev.setAmount(new BigDecimal("100.00")); prev.setStatus(TxStatus.COMPLETED); prev.setCreatedAt(Instant.now());
        when(txRepo.findByUserIdAndIdempotencyKey(1L, "key-00000003")).thenReturn(Optional.of(prev));
        TransferOutcome o = svc.transfer(p, req("100.00", "key-00000003"), ctx);
        assertTrue(o.duplicate()); assertSame(prev, o.transaction());
        verify(tt, never()).execute(any()); verify(settlement, never()).settle(any());
    }
    @Test void reusingKeyForDifferentTransferIsRefused() {
        Transaction prev = new Transaction(); prev.setBeneficiary(ben); prev.setAmount(new BigDecimal("100.00")); prev.setStatus(TxStatus.COMPLETED); prev.setCreatedAt(Instant.now());
        when(txRepo.findByUserIdAndIdempotencyKey(1L, "key-00000004")).thenReturn(Optional.of(prev));
        assertEquals("IDEMPOTENCY_KEY_REUSED", assertThrows(ApiException.class, () -> svc.transfer(p, req("999.00", "key-00000004"), ctx)).getCode());
    }
    @Test void disabledTransfersAreRefused() {
        user.setTransfersDisabled(true);
        assertEquals("TRANSFERS_DISABLED", assertThrows(ApiException.class, () -> svc.transfer(p, req("10.00", "key-00000005"), ctx)).getCode());
    }
    @Test void unknownBeneficiaryOfAnotherUserIsNotFound() {
        when(benRepo.findByIdAndOwnerId(3L, 1L)).thenReturn(Optional.empty());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class, () -> svc.transfer(p, req("10.00", "key-00000006"), ctx)).getCode());
    }

    /** Wires the post-create phases; returns the decision-phase result for a given fraud decision. */
    TransferOutcome run(Decision d) {
        DeviceService.DeviceInfo di = new DeviceService.DeviceInfo(null, false, 1.0, "h");
        BeneficiaryRiskProfile prof = new BeneficiaryRiskProfile(); prof.setRiskScore(BigDecimal.ZERO); prof.setGraphRisk(BigDecimal.ZERO);
        when(txRepo.findById(99L)).thenAnswer(i -> Optional.of(lastTx));
        when(deviceService.observe(any(), any())).thenReturn(di); when(riskService.refresh(any())).thenReturn(prof);
        when(extractor.extract(any(), any(), any(), any(), any())).thenReturn(new HashMap<>());
        when(txRepo.sumSince(any(), any(), any(), any())).thenReturn(BigDecimal.ZERO);
        when(ruleEngine.evaluate(any(), any(), any(), any())).thenReturn(new RuleEngine.RuleResult(Decision.ALLOW, List.of()));
        FraudDecisionService.AiOutcome out = new FraudDecisionService.AiOutcome(null, "unavailable");
        when(fraud.callAi(any(), any(), any())).thenReturn(out);
        FraudAnalysisResult r = new FraudAnalysisResult(); r.setDecision(d); r.setRiskLevel(RiskLevel.HIGH); r.setFinalScore(new BigDecimal("65.00"));
        when(fraud.analyzeAndStore(any(), any(), any(), any(), any())).thenReturn(r);
        when(settlement.settle(99L)).thenAnswer(i -> { lastTx.setStatus(TxStatus.COMPLETED); return lastTx; });
        return svc.transfer(p, req("100.00", "key-0000000" + d.ordinal()), ctx);
    }

    @Test void reviewPendingCreatesCaseAndNeverSettles() {
        TransferOutcome o = run(Decision.REVIEW_PENDING);
        assertEquals(TxStatus.REVIEW_PENDING, o.transaction().getStatus());
        verify(cases).save(any()); verify(settlement, never()).settle(any());
    }
    @Test void blockedNeverSettles() {
        TransferOutcome o = run(Decision.BLOCKED);
        assertEquals(TxStatus.BLOCKED, o.transaction().getStatus()); verify(settlement, never()).settle(any());
    }
    @Test void stepUpCreatesChallengeAndNeverSettlesYet() {
        TransferOutcome o = run(Decision.STEP_UP_REQUIRED);
        assertEquals(TxStatus.STEP_UP_REQUIRED, o.transaction().getStatus());
        verify(stepUp).createChallenge(any()); verify(settlement, never()).settle(any());
    }
    @Test void allowSettlesThroughSettlementService() {
        TransferOutcome o = run(Decision.ALLOW);
        assertEquals(TxStatus.COMPLETED, o.transaction().getStatus()); verify(settlement).settle(99L);
    }
}
