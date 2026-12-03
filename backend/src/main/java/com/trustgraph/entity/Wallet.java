package com.trustgraph.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "wallets") @Getter @Setter @NoArgsConstructor
public class Wallet {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(optional = false) @JoinColumn(name = "user_id") private User user;
    @Column(nullable = false, unique = true) private String accountNumber;
    @Column(nullable = false) private BigDecimal balance = BigDecimal.ZERO;
    private String currency = "INR";
    private Instant createdAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
