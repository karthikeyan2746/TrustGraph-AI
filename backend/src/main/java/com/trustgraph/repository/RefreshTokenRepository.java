package com.trustgraph.repository;

import com.trustgraph.entity.RefreshToken;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String hash);
    List<RefreshToken> findByUserIdAndRevokedFalseAndExpiresAtAfterOrderByCreatedAtDesc(Long userId, Instant now);
    List<RefreshToken> findByFamilyId(String familyId);
    List<RefreshToken> findByUserIdAndRevokedFalse(Long userId);
}
