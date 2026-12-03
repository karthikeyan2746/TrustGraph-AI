package com.trustgraph.entity;

import com.trustgraph.domain.Enums.EntryType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "wallet_ledger_entries") @Getter @Setter @NoArgsConstructor
public class LedgerEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "transaction_id") private Transaction transaction;
    @ManyToOne(optional = false) @JoinColumn(name = "wallet_id") private Wallet wallet;
    @Enumerated(EnumType.STRING) private EntryType entryType;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private Instant createdAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
