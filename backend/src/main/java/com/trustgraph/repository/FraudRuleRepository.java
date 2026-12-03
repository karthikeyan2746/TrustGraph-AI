package com.trustgraph.repository;

import com.trustgraph.entity.FraudRule;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface FraudRuleRepository extends JpaRepository<FraudRule, Long> {
    List<FraudRule> findByEnabledTrue();
    Optional<FraudRule> findByCode(String code);
}
