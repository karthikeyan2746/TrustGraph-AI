package com.trustgraph.repository;

import com.trustgraph.entity.BeneficiaryRiskProfile;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BeneficiaryRiskProfileRepository extends JpaRepository<BeneficiaryRiskProfile, Long> {
    Optional<BeneficiaryRiskProfile> findByWalletId(Long walletId);
    List<BeneficiaryRiskProfile> findByFlaggedTrueOrBlockedTrue();
}
