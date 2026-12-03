package com.trustgraph.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "users") @Getter @Setter @NoArgsConstructor
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private String email;
    private String fullName;
    private String passwordHash;
    @ManyToOne(optional = false) @JoinColumn(name = "role_id") private Role role;
    private String status = "ACTIVE";
    private String homeCity = "Coimbatore";
    private int failedLoginCount;
    private Instant lockedUntil;
    private boolean transfersDisabled;
    private Instant createdAt;
    private Instant updatedAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = Instant.now(); updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public boolean isActive() { return "ACTIVE".equals(status); }
}
