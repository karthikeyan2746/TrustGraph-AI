package com.trustgraph.audit;

import com.trustgraph.entity.AuditLog;
import com.trustgraph.repository.AuditLogRepository;
import com.trustgraph.security.AuthPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Append-only audit trail. Written in its own transaction so it survives rollbacks of the audited operation. */
@Service
public class AuditService {
    private final AuditLogRepository repo;
    public AuditService(AuditLogRepository repo) { this.repo = repo; }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(Long actorId, String email, String role, String action, String entityType, String entityId, String details, String ip) {
        AuditLog a = new AuditLog();
        a.setActorId(actorId); a.setActorEmail(email); a.setActorRole(role); a.setAction(action);
        a.setEntityType(entityType); a.setEntityId(entityId == null ? null : entityId.substring(0, Math.min(40, entityId.length())));
        a.setDetails(details == null ? null : details.substring(0, Math.min(2000, details.length()))); a.setIpAddress(ip);
        repo.save(a);
    }
    public void log(AuthPrincipal p, String action, String entityType, Object entityId, String details, String ip) {
        log(p == null ? null : p.userId(), p == null ? null : p.email(), p == null ? null : p.role(), action, entityType,
            entityId == null ? null : String.valueOf(entityId), details, ip);
    }
    public void logDenied(AuthPrincipal p, String what, String ip) { log(p, "ACCESS_DENIED", "ENDPOINT", null, what, ip); }
}
