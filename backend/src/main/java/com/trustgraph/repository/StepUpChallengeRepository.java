package com.trustgraph.repository;

import com.trustgraph.domain.Enums.ChallengeStatus;
import com.trustgraph.entity.StepUpChallenge;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface StepUpChallengeRepository extends JpaRepository<StepUpChallenge, Long> {
    Optional<StepUpChallenge> findFirstByTransactionIdAndStatusOrderByIdDesc(Long txId, ChallengeStatus status);
    List<StepUpChallenge> findByTransactionId(Long txId);
    long countByTransactionId(Long txId);
}
