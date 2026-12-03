package com.trustgraph.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "case_notes") @Getter @Setter @NoArgsConstructor
public class CaseNote {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "case_id") private FraudCase fraudCase;
    @ManyToOne(optional = false) @JoinColumn(name = "author_id") private User author;
    private String note;
    private Instant createdAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
