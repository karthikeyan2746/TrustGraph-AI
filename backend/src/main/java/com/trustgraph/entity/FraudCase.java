package com.trustgraph.entity;

import com.trustgraph.domain.Enums.CaseStatus;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "fraud_cases") @Getter @Setter @NoArgsConstructor
public class FraudCase {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(optional = false) @JoinColumn(name = "transaction_id") private Transaction transaction;
    @Enumerated(EnumType.STRING) private CaseStatus status = CaseStatus.OPEN;
    @ManyToOne @JoinColumn(name = "assigned_analyst_id") private User assignedAnalyst;
    private boolean escalated;
    private boolean investigated;
    private Instant investigatedAt;
    private String resolution;
    private Instant createdAt;
    private Instant resolvedAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
