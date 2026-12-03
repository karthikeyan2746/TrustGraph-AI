package com.trustgraph.repository;

import com.trustgraph.entity.FraudAnalysisResult;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface FraudAnalysisRepository extends JpaRepository<FraudAnalysisResult, Long> {
    Optional<FraudAnalysisResult> findByTransactionId(Long transactionId);
    @Query("select r.modelStatus, count(r), avg(r.finalScore) from FraudAnalysisResult r group by r.modelStatus")
    List<Object[]> modelStatusStats();
}
