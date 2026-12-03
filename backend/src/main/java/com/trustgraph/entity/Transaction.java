package com.trustgraph.entity;

import com.trustgraph.domain.Enums.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "transactions") @Getter @Setter @NoArgsConstructor
public class Transaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private String reference;
    @ManyToOne(optional = false) @JoinColumn(name = "user_id") private User user;
    private String idempotencyKey;
    @ManyToOne(optional = false) @JoinColumn(name = "sender_wallet_id") private Wallet senderWallet;
    @ManyToOne(optional = false) @JoinColumn(name = "receiver_wallet_id") private Wallet receiverWallet;
    @ManyToOne @JoinColumn(name = "beneficiary_id") private Beneficiary beneficiary;
    @Column(nullable = false) private BigDecimal amount;
    private String note;
    @Enumerated(EnumType.STRING) private TxStatus status;
    @ManyToOne @JoinColumn(name = "device_id") private Device device;
    private String ipAddress;
    private String simLocation;
    private BigDecimal riskScore;
    @Enumerated(EnumType.STRING) private RiskLevel riskLevel;
    @Enumerated(EnumType.STRING) private Decision decision;
    private String failureReason;
    private boolean reportedSuspicious;
    private boolean seedData;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant completedAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
