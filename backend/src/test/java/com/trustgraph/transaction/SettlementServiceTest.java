package com.trustgraph.transaction;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.trustgraph.audit.AuditService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.fraud.GraphService;
import com.trustgraph.notification.NotificationService;
import com.trustgraph.repository.*;
import com.trustgraph.service.DeviceService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SettlementServiceTest {
    @Mock TransactionRepository txRepo; @Mock WalletRepository walletRepo; @Mock LedgerRepository ledger; @Mock FraudAnalysisRepository analyses;
    @Mock FraudCaseRepository cases; @Mock StepUpChallengeRepository challenges; @Mock BeneficiaryRiskProfileRepository profiles;
    @Mock NotificationService notifications; @Mock AuditService audit; @Mock GraphService graph; @Mock DeviceService devices; @Mock EntityManager em;
    SettlementService svc; Wallet a, b; User sender, receiver; Transaction tx;

    @BeforeEach void setUp() {
        svc = new SettlementService(txRepo, walletRepo, ledger, analyses, cases, challenges, profiles, notifications, audit, graph, devices);
        ReflectionTestUtils.setField(svc, "em", em);
        sender = user(1L); receiver = user(2L);
        a = wallet(10L, sender, "100000.00"); b = wallet(20L, receiver, "0.00");
        when(walletRepo.findById(10L)).thenReturn(Optional.of(a)); when(walletRepo.findById(20L)).thenReturn(Optional.of(b));
        tx = new Transaction(); tx.setId(5L); tx.setReference("TXN-5"); tx.setUser(sender); tx.setSenderWallet(a); tx.setReceiverWallet(b); tx.setAmount(new BigDecimal("5000.00"));
        when(txRepo.lockById(5L)).thenReturn(Optional.of(tx));
        when(profiles.findByWalletId(any())).thenReturn(Optional.empty());
    }
    static User user(Long id) { User u = new User(); u.setId(id); u.setEmail("u" + id + "@x"); u.setStatus("ACTIVE"); Role r = new Role(); r.setName("CUSTOMER"); u.setRole(r); return u; }
    static Wallet wallet(Long id, User u, String bal) { Wallet w = new Wallet(); w.setId(id); w.setUser(u); w.setBalance(new BigDecimal(bal)); w.setAccountNumber("TG000000000" + id); return w; }
    void analysis(Decision d) { FraudAnalysisResult r = new FraudAnalysisResult(); r.setDecision(d); when(analyses.findByTransactionId(5L)).thenReturn(Optional.of(r)); }

    @Test void allowedTransferCreatesBalancedLedgerAndMovesMoney() {
        analysis(Decision.ALLOW); tx.setStatus(TxStatus.ALLOWED);
        Transaction done = svc.settle(5L);
        assertEquals(TxStatus.COMPLETED, done.getStatus());
        assertEquals(new BigDecimal("95000.00"), a.getBalance()); assertEquals(new BigDecimal("5000.00"), b.getBalance());
        ArgumentCaptor<LedgerEntry> cap = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledger, times(2)).save(cap.capture());
        BigDecimal debit = BigDecimal.ZERO, credit = BigDecimal.ZERO;
        for (LedgerEntry e : cap.getAllValues()) { if (e.getEntryType() == EntryType.DEBIT) debit = debit.add(e.getAmount()); else credit = credit.add(e.getAmount()); }
        assertEquals(0, debit.compareTo(credit)); assertEquals(0, debit.compareTo(new BigDecimal("5000.00")));
    }
    @Test void insufficientBalanceAtSettlementFailsWithoutLedgerOrBalanceChange() {
        analysis(Decision.ALLOW); tx.setStatus(TxStatus.ALLOWED); a.setBalance(new BigDecimal("1000.00"));
        Transaction done = svc.settle(5L);
        assertEquals(TxStatus.FAILED, done.getStatus());
        verify(ledger, never()).save(any());
        assertEquals(new BigDecimal("1000.00"), a.getBalance()); assertEquals(new BigDecimal("0.00"), b.getBalance());
    }
    @Test void reviewPendingCannotBeSettledDirectly() {
        analysis(Decision.REVIEW_PENDING); tx.setStatus(TxStatus.REVIEW_PENDING);
        assertThrows(ApiException.class, () -> svc.settle(5L));
        verify(ledger, never()).save(any());
    }
    @Test void blockedAndRejectedCannotSettle() {
        for (TxStatus s : new TxStatus[]{TxStatus.BLOCKED, TxStatus.REJECTED, TxStatus.STEP_UP_REQUIRED, TxStatus.FAILED}) {
            tx.setStatus(s); assertThrows(ApiException.class, () -> svc.settle(5L));
        }
        verify(ledger, never()).save(any());
    }
    @Test void approvedWithoutApprovedCaseIsRefused() {
        analysis(Decision.REVIEW_PENDING); tx.setStatus(TxStatus.APPROVED);
        when(cases.findByTransactionId(5L)).thenReturn(Optional.empty());
        assertThrows(ApiException.class, () -> svc.settle(5L));
        verify(ledger, never()).save(any());
    }
    @Test void approvedWithApprovedCaseSettlesAfterFreshBalanceCheck() {
        analysis(Decision.REVIEW_PENDING); tx.setStatus(TxStatus.APPROVED);
        FraudCase c = new FraudCase(); c.setStatus(CaseStatus.APPROVED); when(cases.findByTransactionId(5L)).thenReturn(Optional.of(c));
        assertEquals(TxStatus.COMPLETED, svc.settle(5L).getStatus());
    }
    @Test void stepUpVerifiedRequiresVerifiedChallenge() {
        analysis(Decision.STEP_UP_REQUIRED); tx.setStatus(TxStatus.STEP_UP_VERIFIED);
        when(challenges.findByTransactionId(5L)).thenReturn(List.of());
        assertThrows(ApiException.class, () -> svc.settle(5L));
        StepUpChallenge ch = new StepUpChallenge(); ch.setStatus(ChallengeStatus.VERIFIED); when(challenges.findByTransactionId(5L)).thenReturn(List.of(ch));
        assertEquals(TxStatus.COMPLETED, svc.settle(5L).getStatus());
    }
    @Test void disabledTransfersAreRecheckedAtSettlement() {
        analysis(Decision.ALLOW); tx.setStatus(TxStatus.ALLOWED); sender.setTransfersDisabled(true);
        assertEquals(TxStatus.FAILED, svc.settle(5L).getStatus());
        verify(ledger, never()).save(any());
    }
    @Test void blockedRecipientIsRecheckedAtSettlement() {
        analysis(Decision.ALLOW); tx.setStatus(TxStatus.ALLOWED);
        BeneficiaryRiskProfile p = new BeneficiaryRiskProfile(); p.setBlocked(true); when(profiles.findByWalletId(20L)).thenReturn(Optional.of(p));
        assertEquals(TxStatus.FAILED, svc.settle(5L).getStatus());
    }
    @Test void settlingTwiceDoesNotDoubleSpend() {
        analysis(Decision.ALLOW); tx.setStatus(TxStatus.ALLOWED);
        svc.settle(5L); svc.settle(5L);
        verify(ledger, times(2)).save(any());   // 2 entries total, not 4
        assertEquals(new BigDecimal("95000.00"), a.getBalance());
    }
}
