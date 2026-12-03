package com.trustgraph.domain;

import com.trustgraph.domain.Enums.TxStatus;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * CREATED -> RISK_ANALYSIS -> ALLOWED | STEP_UP_REQUIRED | REVIEW_PENDING | BLOCKED
 * ALLOWED -> COMPLETED; STEP_UP_REQUIRED -> STEP_UP_VERIFIED -> COMPLETED;
 * REVIEW_PENDING -> APPROVED -> COMPLETED | REJECTED. Only ALLOWED / STEP_UP_VERIFIED / APPROVED may settle.
 */
public final class TransactionStateMachine {
    private TransactionStateMachine() {}
    private static final Map<TxStatus, Set<TxStatus>> NEXT = new EnumMap<>(TxStatus.class);
    static {
        NEXT.put(TxStatus.CREATED, EnumSet.of(TxStatus.RISK_ANALYSIS, TxStatus.FAILED));
        NEXT.put(TxStatus.RISK_ANALYSIS, EnumSet.of(TxStatus.ALLOWED, TxStatus.STEP_UP_REQUIRED, TxStatus.REVIEW_PENDING, TxStatus.BLOCKED, TxStatus.FAILED));
        NEXT.put(TxStatus.ALLOWED, EnumSet.of(TxStatus.COMPLETED, TxStatus.FAILED));
        NEXT.put(TxStatus.STEP_UP_REQUIRED, EnumSet.of(TxStatus.STEP_UP_VERIFIED, TxStatus.FAILED));
        NEXT.put(TxStatus.STEP_UP_VERIFIED, EnumSet.of(TxStatus.COMPLETED, TxStatus.FAILED));
        NEXT.put(TxStatus.REVIEW_PENDING, EnumSet.of(TxStatus.APPROVED, TxStatus.REJECTED));
        NEXT.put(TxStatus.APPROVED, EnumSet.of(TxStatus.COMPLETED, TxStatus.FAILED));
        for (TxStatus t : new TxStatus[]{TxStatus.COMPLETED, TxStatus.BLOCKED, TxStatus.REJECTED, TxStatus.FAILED}) NEXT.put(t, EnumSet.noneOf(TxStatus.class));
    }
    public static boolean canTransition(TxStatus from, TxStatus to) { return NEXT.getOrDefault(from, Set.of()).contains(to); }
    public static void require(TxStatus from, TxStatus to) {
        if (!canTransition(from, to)) throw new IllegalStateException("Illegal transaction transition " + from + " -> " + to);
    }
    public static boolean isSettleable(TxStatus s) { return s == TxStatus.ALLOWED || s == TxStatus.STEP_UP_VERIFIED || s == TxStatus.APPROVED; }
    public static boolean isTerminal(TxStatus s) { return NEXT.get(s).isEmpty(); }
}
