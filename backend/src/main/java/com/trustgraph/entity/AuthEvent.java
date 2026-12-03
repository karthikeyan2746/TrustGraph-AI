package com.trustgraph.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "authentication_events") @Getter @Setter @NoArgsConstructor
public class AuthEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private Long userId;
    private String email;
    private String eventType;
    private boolean success;
    private String ipAddress;
    private String userAgent;
    private Instant createdAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); }
}
