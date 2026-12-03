package com.trustgraph.service;

import com.trustgraph.audit.AuditService;
import com.trustgraph.domain.Enums.Decision;
import com.trustgraph.domain.RiskPolicy;
import com.trustgraph.domain.RiskPolicy.Thresholds;
import com.trustgraph.dto.Dtos.FraudConfigUpdate;
import com.trustgraph.entity.SystemConfig;
import com.trustgraph.exception.ApiException;
import com.trustgraph.repository.SystemConfigRepository;
import com.trustgraph.security.AuthPrincipal;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SystemConfigService {
    private final SystemConfigRepository repo; private final AuditService audit;
    public SystemConfigService(SystemConfigRepository repo, AuditService audit) { this.repo = repo; this.audit = audit; }

    public String get(String key, String def) { return repo.findById(key).map(SystemConfig::getValue).orElse(def); }

    public Thresholds thresholds() {
        try { return new Thresholds(Integer.parseInt(get("threshold.medium", "35")), Integer.parseInt(get("threshold.high", "60")), Integer.parseInt(get("threshold.critical", "80"))); }
        catch (RuntimeException e) { return Thresholds.defaults(); }
    }

    /** Safe default: when the AI service is unavailable suspicious activity is never silently allowed. */
    public Decision unavailableAction() {
        try {
            Decision d = Decision.valueOf(get("ai.unavailable.action", "REVIEW_PENDING"));
            return d == Decision.ALLOW ? Decision.REVIEW_PENDING : d;
        } catch (IllegalArgumentException e) { return Decision.REVIEW_PENDING; }
    }

    public BigDecimal maxTransfer() { return new BigDecimal(get("transfer.max.amount", "500000")); }

    @Transactional
    public void update(AuthPrincipal admin, FraudConfigUpdate r, String ip) {
        Thresholds t;
        try { t = new Thresholds(r.medium(), r.high(), r.critical()); }
        catch (IllegalArgumentException e) { throw ApiException.badRequest("INVALID_THRESHOLDS", e.getMessage()); }
        String before = thresholds() + " unavailable=" + unavailableAction() + " max=" + maxTransfer();
        put("threshold.medium", String.valueOf(t.medium()), admin.email());
        put("threshold.high", String.valueOf(t.high()), admin.email());
        put("threshold.critical", String.valueOf(t.critical()), admin.email());
        put("ai.unavailable.action", r.unavailableAction(), admin.email());
        put("transfer.max.amount", r.maxTransferAmount().toPlainString(), admin.email());
        audit.log(admin, "CONFIG_UPDATED", "SYSTEM_CONFIG", "fraud", "before[" + before + "] after[" + t + " unavailable=" + r.unavailableAction() + " max=" + r.maxTransferAmount() + "]", ip);
    }

    private void put(String k, String v, String by) {
        SystemConfig c = repo.findById(k).orElseGet(SystemConfig::new);
        c.setKey(k); c.setValue(v); c.setUpdatedBy(by); c.setUpdatedAt(Instant.now());
        repo.save(c);
    }
}
