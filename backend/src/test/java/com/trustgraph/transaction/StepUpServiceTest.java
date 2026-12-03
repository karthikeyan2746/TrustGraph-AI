package com.trustgraph.transaction;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.trustgraph.audit.AuditService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.notification.NotificationService;
import com.trustgraph.repository.*;
import com.trustgraph.security.AuthPrincipal;
import com.trustgraph.service.OtpDelivery;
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
class StepUpServiceTest {
    @Mock StepUpChallengeRepository challenges; @Mock TransactionRepository txRepo; @Mock SettlementService settlement; @Mock NotificationService notifications;
    @Mock AuditService audit; @Mock OtpDelivery delivery;
    StepUpService svc; Transaction tx; AuthPrincipal p = new AuthPrincipal(1L, "a@x", "CUSTOMER"); StepUpChallenge saved; String otp;

    @BeforeEach void setUp() {
        svc = new StepUpService(challenges, txRepo, settlement, notifications, audit, delivery, "secret", 300, 3);
        User u = new User(); u.setId(1L);
        tx = new Transaction(); tx.setId(7L); tx.setReference("TXN-7"); tx.setUser(u); tx.setStatus(TxStatus.STEP_UP_REQUIRED);
        when(txRepo.findById(7L)).thenReturn(Optional.of(tx)); when(txRepo.lockById(7L)).thenReturn(Optional.of(tx));
        when(challenges.findByTransactionId(7L)).thenReturn(List.of());
        when(challenges.save(any())).thenAnswer(i -> { saved = i.getArgument(0); return saved; });
        svc.createChallenge(tx);
        ArgumentCaptor<String> cap = ArgumentCaptor.forClass(String.class);
        verify(delivery).deliver(any(), eq("TXN-7"), cap.capture());
        otp = cap.getValue();
        when(challenges.findFirstByTransactionIdAndStatusOrderByIdDesc(7L, ChallengeStatus.PENDING)).thenReturn(Optional.of(saved));
        when(settlement.settle(7L)).thenAnswer(i -> { tx.setStatus(TxStatus.COMPLETED); return tx; });
    }
    String wrong() { return otp.equals("000000") ? "111111" : "000000"; }

    @Test void otpIsStoredOnlyAsHash() { assertNotEquals(otp, saved.getOtpHash()); assertEquals(64, saved.getOtpHash().length()); }
    @Test void correctOtpVerifiesAndSettles() {
        Transaction t = svc.verify(p, 7L, otp);
        assertEquals(TxStatus.COMPLETED, t.getStatus()); assertEquals(ChallengeStatus.VERIFIED, saved.getStatus());
        verify(settlement).settle(7L);
    }
    @Test void wrongOtpCountsAttemptsAndDoesNotSettle() {
        assertThrows(ApiException.class, () -> svc.verify(p, 7L, wrong()));
        assertEquals(1, saved.getAttempts()); verify(settlement, never()).settle(any());
    }
    @Test void attemptLimitCancelsTransfer() {
        for (int i = 0; i < 3; i++) assertThrows(ApiException.class, () -> svc.verify(p, 7L, wrong()));
        assertEquals(TxStatus.FAILED, tx.getStatus()); assertEquals(ChallengeStatus.FAILED, saved.getStatus());
        verify(settlement, never()).settle(any());
    }
    @Test void expiredOtpIsRejected() {
        saved.setExpiresAt(Instant.now().minusSeconds(5));
        ApiException e = assertThrows(ApiException.class, () -> svc.verify(p, 7L, otp));
        assertEquals("OTP_EXPIRED", e.getCode()); assertEquals(ChallengeStatus.EXPIRED, saved.getStatus());
    }
    @Test void otpCannotBeReused() {
        svc.verify(p, 7L, otp);
        when(challenges.findFirstByTransactionIdAndStatusOrderByIdDesc(7L, ChallengeStatus.PENDING)).thenReturn(Optional.empty());
        assertThrows(ApiException.class, () -> svc.verify(p, 7L, otp));
    }
    @Test void otherUsersCannotVerify() {
        assertThrows(ApiException.class, () -> svc.verify(new AuthPrincipal(99L, "x@x", "CUSTOMER"), 7L, otp));
    }
}
