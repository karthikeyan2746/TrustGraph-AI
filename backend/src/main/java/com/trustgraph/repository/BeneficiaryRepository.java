package com.trustgraph.repository;

import com.trustgraph.entity.Beneficiary;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BeneficiaryRepository extends JpaRepository<Beneficiary, Long> {
    List<Beneficiary> findByOwnerIdAndStatusOrderByCreatedAtDesc(Long ownerId, String status);
    Optional<Beneficiary> findByIdAndOwnerId(Long id, Long ownerId);
    Optional<Beneficiary> findByOwnerIdAndTargetWalletId(Long ownerId, Long walletId);
}
