package com.trustgraph.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.trustgraph.audit.AuditService;
import com.trustgraph.beneficiary.BeneficiaryRiskService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.fraud.GraphService;
import com.trustgraph.notification.NotificationService;
import com.trustgraph.repository.*;
import com.trustgraph.security.AuthPrincipal;
import com.trustgraph.transaction.SettlementService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AnalystServiceTest {
    @Mock FraudCaseRepository cases; @Mock CaseNoteRepository notes; @Mock TransactionRepository txRepo; @Mock FraudAnalysisRepository analyses; @Mock BeneficiaryRiskProfileRepository profiles;
    @Mock WalletRepository wallets; @Mock UserRepository users; @Mock SettlementService settlement; @Mock NotificationService notifications; @Mock AuditService audit;
    @Mock BeneficiaryRiskService riskService; @Mock GraphService graph;
    AnalystService svc; FraudCase c; Transaction tx; AuthPrincipal analyst = new AuthPrincipal(9L, "an@x", "FRAUD_ANALYST");

    @BeforeEach void setUp() {
        svc = new AnalystService(cases, notes, txRepo, analyses, profiles, wallets, users, settlement, notifications, audit, riskService, graph);
        User cust = new User(); cust.setId(1L); Wallet w1 = new Wallet(); w1.setId(1L); w1.setAccountNumber("TG0000000001"); Wallet w2 = new Wallet(); w2.setId(2L); w2.setAccountNumber("TG0000000002");
        tx = new Transaction(); tx.setId(5L); tx.setReference("TXN-5"); tx.setUser(cust); tx.setSenderWallet(w1); tx.setReceiverWallet(w2); tx.setAmount(new BigDecimal("45000.00")); tx.setStatus(TxStatus.REVIEW_PENDING); tx.setCreatedAt(Instant.now());
        c = new FraudCase(); c.setId(4L); c.setTransaction(tx); c.setStatus(CaseStatus.OPEN); c.setCreatedAt(Instant.now());
        when(cases.findById(4L)).thenReturn(Optional.of(c)); when(txRepo.lockById(5L)).thenReturn(Optional.of(tx));
        User a = new User(); a.setId(9L); a.setFullName("Analyst"); when(users.findById(9L)).thenReturn(Optional.of(a));
        when(graph.anon(any())).thenReturn("ACC-X");
        when(settlement.settle(5L)).thenAnswer(i -> { tx.setStatus(TxStatus.COMPLETED); return tx; });
    }

    @Test void approvalTriggersFreshSettlementAndAudit() {
        svc.approve(analyst, 4L, "ok", "127.0.0.1");
        assertEquals(CaseStatus.APPROVED, c.getStatus()); verify(settlement).settle(5L);
        verify(audit).log(eq(analyst), eq("CASE_APPROVED"), any(), any(), any(), any());
    }
    @Test void approvalSetsApprovedStateBeforeSettlementEvidenceCheck() {
        svc.approve(analyst, 4L, null, "ip");
        InOrder o = inOrder(cases, settlement); o.verify(cases).save(c); o.verify(settlement).settle(5L);
    }
    @Test void rejectionNeverTouchesTheLedger() {
        svc.reject(analyst, 4L, "fraud", "ip");
        assertEquals(CaseStatus.REJECTED, c.getStatus()); assertEquals(TxStatus.REJECTED, tx.getStatus());
        verify(settlement, never()).settle(any());
    }
    @Test void resolvedCaseCannotBeDecidedAgain() {
        c.setStatus(CaseStatus.APPROVED);
        assertThrows(ApiException.class, () -> svc.approve(analyst, 4L, null, "ip")); assertThrows(ApiException.class, () -> svc.reject(analyst, 4L, null, "ip"));
    }
    @Test void cannotApproveTransactionNoLongerPending() {
        tx.setStatus(TxStatus.BLOCKED);
        assertThrows(ApiException.class, () -> svc.approve(analyst, 4L, null, "ip")); verify(settlement, never()).settle(any());
    }
    @Test void escalationAndInvestigationAreAudited() {
        svc.escalate(analyst, 4L, "needs senior review", "ip"); assertTrue(c.isEscalated()); assertEquals(CaseStatus.ESCALATED, c.getStatus());
        svc.markInvestigated(analyst, 4L, "ip"); assertTrue(c.isInvestigated());
        verify(audit, atLeast(2)).log(eq(analyst), any(), any(), any(), any(), any());
    }
}
