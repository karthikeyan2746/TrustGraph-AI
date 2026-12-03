package com.trustgraph.repository;

import com.trustgraph.domain.Enums.CaseStatus;
import com.trustgraph.entity.FraudCase;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface FraudCaseRepository extends JpaRepository<FraudCase, Long> {
    Optional<FraudCase> findByTransactionId(Long transactionId);
    long countByStatusIn(Collection<CaseStatus> statuses);
    @Query("select c from FraudCase c where c.status in :statuses and (:q = '' or lower(c.transaction.reference) like lower(concat('%', :q, '%'))) order by c.createdAt desc")
    Page<FraudCase> search(@Param("statuses") Collection<CaseStatus> statuses, @Param("q") String q, Pageable pageable);
}
