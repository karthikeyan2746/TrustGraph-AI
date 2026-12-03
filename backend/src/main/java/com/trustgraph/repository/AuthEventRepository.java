package com.trustgraph.repository;

import com.trustgraph.entity.AuthEvent;
import java.time.Instant;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AuthEventRepository extends JpaRepository<AuthEvent, Long> {
    Page<AuthEvent> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
    long countByUserIdAndEventTypeAndCreatedAtAfter(Long userId, String type, Instant after);
}
