package com.trustgraph.repository;

import com.trustgraph.entity.AuditLog;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    @Query("select a from AuditLog a where (:action = '' or a.action = :action) and (:q = '' or lower(coalesce(a.actorEmail, '')) like lower(concat('%', :q, '%')) or lower(coalesce(a.details, '')) like lower(concat('%', :q, '%'))) order by a.createdAt desc")
    Page<AuditLog> search(@Param("action") String action, @Param("q") String q, Pageable pageable);
}
