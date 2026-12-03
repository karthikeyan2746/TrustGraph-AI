package com.trustgraph.domain;

import static org.junit.jupiter.api.Assertions.*;

import com.trustgraph.domain.Enums.*;
import org.junit.jupiter.api.Test;

class DomainLogicTest {
    @Test void thresholdsMapScoresToDecisions() {
        var t = RiskPolicy.Thresholds.defaults();
        assertEquals(Decision.ALLOW, RiskPolicy.decide(34.9, t));
        assertEquals(Decision.STEP_UP_REQUIRED, RiskPolicy.decide(35, t));
        assertEquals(Decision.REVIEW_PENDING, RiskPolicy.decide(60, t));
        assertEquals(Decision.BLOCKED, RiskPolicy.decide(80, t));
    }
    @Test void overlappingThresholdsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RiskPolicy.Thresholds(50, 40, 90));
        assertThrows(IllegalArgumentException.class, () -> new RiskPolicy.Thresholds(35, 60, 101));
        assertThrows(IllegalArgumentException.class, () -> new RiskPolicy.Thresholds(0, 60, 80));
    }
    @Test void mostRestrictiveDecisionWins() {
        assertEquals(Decision.BLOCKED, RiskPolicy.strictest(Decision.BLOCKED, Decision.ALLOW));
        assertEquals(Decision.REVIEW_PENDING, RiskPolicy.strictest(Decision.STEP_UP_REQUIRED, Decision.REVIEW_PENDING));
    }
    @Test void stateMachineForbidsBypassingFraudDecisions() {
        assertFalse(TransactionStateMachine.canTransition(TxStatus.REVIEW_PENDING, TxStatus.COMPLETED));
        assertFalse(TransactionStateMachine.canTransition(TxStatus.BLOCKED, TxStatus.COMPLETED));
        assertFalse(TransactionStateMachine.canTransition(TxStatus.STEP_UP_REQUIRED, TxStatus.COMPLETED));
        assertFalse(TransactionStateMachine.canTransition(TxStatus.CREATED, TxStatus.COMPLETED));
        assertTrue(TransactionStateMachine.canTransition(TxStatus.APPROVED, TxStatus.COMPLETED));
        assertThrows(IllegalStateException.class, () -> TransactionStateMachine.require(TxStatus.REJECTED, TxStatus.APPROVED));
    }
    @Test void onlyAuthorisedStatesCanSettle() {
        assertTrue(TransactionStateMachine.isSettleable(TxStatus.ALLOWED));
        assertTrue(TransactionStateMachine.isSettleable(TxStatus.STEP_UP_VERIFIED));
        assertTrue(TransactionStateMachine.isSettleable(TxStatus.APPROVED));
        assertFalse(TransactionStateMachine.isSettleable(TxStatus.REVIEW_PENDING));
        assertFalse(TransactionStateMachine.isSettleable(TxStatus.BLOCKED));
    }
    @Test void otpIsHashedAndVerifiedInConstantTime() {
        String otp = OtpHasher.generateOtp();
        assertTrue(otp.matches("^[0-9]{6}$"));
        String h = OtpHasher.hash(otp, "TXN-1", "secret");
        assertNotEquals(otp, h);
        assertTrue(OtpHasher.matches(otp, "TXN-1", "secret", h));
        assertFalse(OtpHasher.matches(otp, "TXN-2", "secret", h));
        assertFalse(OtpHasher.matches("12345", "TXN-1", "secret", h));
    }
    @Test void haversineDistances() {
        assertEquals(0.0, GeoUtil.distanceKm("Coimbatore", "Coimbatore"), 0.001);
        double d = GeoUtil.distanceKm("Coimbatore", "Mumbai");
        assertTrue(d > 900 && d < 1100);
    }
}
