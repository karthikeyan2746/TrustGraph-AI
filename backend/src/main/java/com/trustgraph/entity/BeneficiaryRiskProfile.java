package com.trustgraph.entity;

import com.trustgraph.domain.Enums.BeneficiaryRiskLevel;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "beneficiary_risk_profiles") @Getter @Setter @NoArgsConstructor
public class BeneficiaryRiskProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(optional = false) @JoinColumn(name = "wallet_id") private Wallet wallet;
    private BigDecimal riskScore = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING) private BeneficiaryRiskLevel riskLevel = BeneficiaryRiskLevel.NORMAL;
    private int accountAgeDays;
    private int incomingCount;
    private int outgoingCount;
    private int suspiciousCount;
    private int fraudReports;
    private boolean flagged;
    private String flagReason;
    private boolean blocked;
    private BigDecimal graphRisk = BigDecimal.ZERO;
    @Column(columnDefinition = "TEXT") private String factorsJson;
    private Instant updatedAt;
    @PrePersist @PreUpdate void touch() { updatedAt = Instant.now(); }
}
