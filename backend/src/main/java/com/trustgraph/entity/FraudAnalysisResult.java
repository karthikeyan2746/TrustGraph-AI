package com.trustgraph.entity;

import com.trustgraph.domain.Enums.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "fraud_analysis_results") @Getter @Setter @NoArgsConstructor
public class FraudAnalysisResult {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(optional = false) @JoinColumn(name = "transaction_id") private Transaction transaction;
    @Column(columnDefinition = "TEXT") private String featuresJson;
    private BigDecimal fraudProbability = BigDecimal.ZERO;
    private BigDecimal anomalyScore = BigDecimal.ZERO;
    private BigDecimal graphRisk = BigDecimal.ZERO;
    private BigDecimal ruleRisk = BigDecimal.ZERO;
    private BigDecimal mlRisk = BigDecimal.ZERO;
    private BigDecimal finalScore;
    @Enumerated(EnumType.STRING) private RiskLevel riskLevel;
    @Enumerated(EnumType.STRING) private Decision decision;
    private String aiRecommendedAction;
    @Column(columnDefinition = "TEXT") private String indicatorsJson;
    @Column(columnDefinition = "TEXT") private String contributionsJson;
    @Column(columnDefinition = "TEXT") private String policyHitsJson;
    private String thresholds;
    private String modelVersion;
    private String modelStatus;
    private Instant createdAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
