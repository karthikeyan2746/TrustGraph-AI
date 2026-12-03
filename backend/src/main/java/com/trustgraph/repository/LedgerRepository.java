package com.trustgraph.repository;

import com.trustgraph.entity.LedgerEntry;
import java.util.List;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface LedgerRepository extends JpaRepository<LedgerEntry, Long> {
    Page<LedgerEntry> findByWalletIdOrderByCreatedAtDesc(Long walletId, Pageable pageable);
    List<LedgerEntry> findByTransactionId(Long transactionId);
    boolean existsByTransactionId(Long transactionId);
}
