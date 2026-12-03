package com.trustgraph.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "devices") @Getter @Setter @NoArgsConstructor
public class Device {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "user_id") private User user;
    private String fingerprintHash;
    private String label;
    private Instant firstSeen;
    private Instant lastSeen;
    private int useCount;
}
