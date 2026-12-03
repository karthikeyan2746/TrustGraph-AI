package com.trustgraph.entity;

import com.trustgraph.domain.Enums.Decision;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "fraud_rules") @Getter @Setter @NoArgsConstructor
public class FraudRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private String code;
    private String name;
    private String description;
    private boolean enabled = true;
    private BigDecimal thresholdValue = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING) private Decision minAction;
    private Instant updatedAt;
}
