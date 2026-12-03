package com.trustgraph.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity @Table(name = "system_configurations") @Getter @Setter @NoArgsConstructor
public class SystemConfig {
    @Id @Column(name = "config_key") private String key;
    @Column(name = "config_value") private String value;
    private String updatedBy;
    private Instant updatedAt;
}
