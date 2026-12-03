package com.trustgraph.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "beneficiaries") @Getter @Setter @NoArgsConstructor
public class Beneficiary {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "owner_id") private User owner;
    @ManyToOne(optional = false) @JoinColumn(name = "target_wallet_id") private Wallet targetWallet;
    private String nickname;
    private String status = "ACTIVE";
    private Instant createdAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
