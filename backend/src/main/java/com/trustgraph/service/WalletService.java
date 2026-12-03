package com.trustgraph.service;

import com.trustgraph.domain.Enums.*;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.repository.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService {
    static final List<TxStatus> RESERVING = List.of(TxStatus.ALLOWED, TxStatus.STEP_UP_REQUIRED, TxStatus.STEP_UP_VERIFIED, TxStatus.REVIEW_PENDING, TxStatus.APPROVED);
    private final WalletRepository wallets; private final TransactionRepository txRepo; private final LedgerRepository ledger;
    public WalletService(WalletRepository wallets, TransactionRepository txRepo, LedgerRepository ledger) { this.wallets = wallets; this.txRepo = txRepo; this.ledger = ledger; }

    public Wallet walletOf(Long userId) { return wallets.findByUserId(userId).orElseThrow(() -> ApiException.notFound("Wallet")); }

    @Transactional(readOnly = true)
    public WalletDto view(Long userId) {
        Wallet w = walletOf(userId);
        BigDecimal reserved = txRepo.sumByStatuses(w.getId(), RESERVING);
        return new WalletDto(w.getAccountNumber(), Mappers.mask(w.getAccountNumber()), w.getBalance(), w.getBalance().subtract(reserved), reserved, w.getCurrency(),
                "SIMULATED demo wallet. No real money, bank or UPI infrastructure is involved.");
    }

    @Transactional(readOnly = true)
    public PageResponse<LedgerEntryDto> ledger(Long userId, int page, int size) {
        Wallet w = walletOf(userId);
        return PageResponse.of(ledger.findByWalletIdOrderByCreatedAtDesc(w.getId(), PageRequest.of(page, Math.min(size, 100))),
                e -> new LedgerEntryDto(e.getId(), e.getTransaction().getId(), e.getTransaction().getReference(), e.getEntryType().name(), e.getAmount(), e.getBalanceAfter(), e.getCreatedAt()));
    }
}
