package com.trustgraph.entity;

import com.trustgraph.domain.Enums.ChallengeStatus;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "step_up_challenges") @Getter @Setter @NoArgsConstructor
public class StepUpChallenge {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "transaction_id") private Transaction transaction;
    private String otpHash;
    private Instant expiresAt;
    private int attempts;
    private int maxAttempts = 3;
    @Enumerated(EnumType.STRING) private ChallengeStatus status = ChallengeStatus.PENDING;
    private Instant createdAt;
    private Instant verifiedAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
