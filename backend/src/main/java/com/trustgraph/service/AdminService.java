package com.trustgraph.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustgraph.audit.AuditService;
import com.trustgraph.beneficiary.BeneficiaryRiskService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.fraud.AiClient;
import com.trustgraph.fraud.GraphService;
import com.trustgraph.mapper.Json;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.repository.*;
import com.trustgraph.security.AuthPrincipal;
import com.trustgraph.validation.PasswordPolicy;
import com.trustgraph.validation.Sanitizer;
import java.time.Instant;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {
    private final UserRepository users; private final RoleRepository roles; private final WalletRepository wallets; private final TransactionRepository txRepo;
    private final AnalyticsService analytics; private final SystemConfigService cfg; private final FraudRuleRepository rules; private final AuditLogRepository auditRepo;
    private final AuditService audit; private final BeneficiaryRiskProfileRepository profiles; private final BeneficiaryRiskService riskService; private final GraphService graph;
    private final FraudAnalysisRepository analyses; private final AiClient ai; private final ObjectMapper om; private final PasswordEncoder encoder; private final JdbcTemplate jdbc;

    public AdminService(UserRepository users, RoleRepository roles, WalletRepository wallets, TransactionRepository txRepo, AnalyticsService analytics, SystemConfigService cfg,
                        FraudRuleRepository rules, AuditLogRepository auditRepo, AuditService audit, BeneficiaryRiskProfileRepository profiles, BeneficiaryRiskService riskService,
                        GraphService graph, FraudAnalysisRepository analyses, AiClient ai, ObjectMapper om, PasswordEncoder encoder, JdbcTemplate jdbc) {
        this.users = users; this.roles = roles; this.wallets = wallets; this.txRepo = txRepo; this.analytics = analytics; this.cfg = cfg; this.rules = rules; this.auditRepo = auditRepo;
        this.audit = audit; this.profiles = profiles; this.riskService = riskService; this.graph = graph; this.analyses = analyses; this.ai = ai; this.om = om; this.encoder = encoder; this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        Map<String, Object> a = analytics.overview(30);
        @SuppressWarnings("unchecked") Map<String, Object> t = (Map<String, Object>) a.get("totals");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customers", users.countByRoleName("CUSTOMER")); m.put("analysts", users.countByRoleName("FRAUD_ANALYST")); m.put("wallets", wallets.count());
        m.put("totalVolume", txRepo.totalCompletedVolume(TxStatus.COMPLETED)); m.put("suspicious", t.get("suspicious")); m.put("blocked", t.get("blocked"));
        m.put("pendingInvestigations", t.get("pendingReview")); m.put("analytics", a);
        return m;
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> users(String role, String q, int page, int size) {
        Page<User> p = users.search(role == null ? "" : role, q == null ? "" : q.trim(), PageRequest.of(page, Math.min(size, 100), Sort.by("createdAt").descending()));
        return PageResponse.of(p, u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId()); m.put("email", u.getEmail()); m.put("fullName", u.getFullName()); m.put("role", u.getRole().getName()); m.put("status", u.getStatus());
            m.put("locked", u.getLockedUntil() != null && u.getLockedUntil().isAfter(Instant.now())); m.put("transfersDisabled", u.isTransfersDisabled()); m.put("createdAt", u.getCreatedAt());
            wallets.findByUserId(u.getId()).ifPresent(w -> { m.put("account", Mappers.mask(w.getAccountNumber())); m.put("balance", w.getBalance()); });
            return m;
        });
    }

    @Transactional
    public Map<String, Object> createStaff(AuthPrincipal admin, CreateStaffRequest r, String ip) {
        String email = r.email().trim().toLowerCase();
        PasswordPolicy.check(r.password(), email);
        if (users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("EMAIL_IN_USE", "Email already in use");
        User u = new User(); u.setEmail(email); u.setFullName(r.fullName().trim()); u.setPasswordHash(encoder.encode(r.password())); u.setRole(roles.findByName(r.role()).orElseThrow());
        u = users.save(u);
        audit.log(admin, "STAFF_CREATED", "USER", u.getId(), r.role() + " " + email, ip);
        return Map.of("id", u.getId(), "email", u.getEmail(), "role", r.role());
    }

    @Transactional
    public void setStatus(AuthPrincipal admin, Long id, String status, String ip) {
        if (admin.userId().equals(id)) throw ApiException.badRequest("SELF_ACTION", "You cannot change your own status");
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
        u.setStatus(status); users.save(u);
        audit.log(admin, "USER_STATUS_CHANGED", "USER", id, status, ip);
    }

    @Transactional
    public void unlock(AuthPrincipal admin, Long id, String ip) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
        u.setLockedUntil(null); u.setFailedLoginCount(0); users.save(u);
        audit.log(admin, "USER_UNLOCKED", "USER", id, null, ip);
    }

    public Map<String, Object> fraudConfig() {
        var t = cfg.thresholds();
        List<Map<String, Object>> rs = new ArrayList<>();
        for (FraudRule r : rules.findAll(Sort.by("id"))) rs.add(rule(r));
        return Map.of("medium", t.medium(), "high", t.high(), "critical", t.critical(), "unavailableAction", cfg.unavailableAction().name(), "maxTransferAmount", cfg.maxTransfer(), "rules", rs);
    }
    private Map<String, Object> rule(FraudRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId()); m.put("code", r.getCode()); m.put("name", r.getName()); m.put("description", r.getDescription()); m.put("enabled", r.isEnabled());
        m.put("thresholdValue", r.getThresholdValue()); m.put("minAction", r.getMinAction().name()); m.put("updatedAt", r.getUpdatedAt());
        return m;
    }

    @Transactional
    public Map<String, Object> updateRule(AuthPrincipal admin, Long id, RuleUpdateRequest r, String ip) {
        FraudRule f = rules.findById(id).orElseThrow(() -> ApiException.notFound("Rule"));
        String before = f.isEnabled() + "/" + f.getThresholdValue() + "/" + f.getMinAction();
        f.setEnabled(r.enabled()); f.setThresholdValue(r.thresholdValue()); f.setMinAction(Decision.valueOf(r.minAction())); f.setUpdatedAt(Instant.now());
        rules.save(f);
        audit.log(admin, "FRAUD_RULE_UPDATED", "FRAUD_RULE", id, f.getCode() + " before[" + before + "] after[" + r.enabled() + "/" + r.thresholdValue() + "/" + r.minAction() + "]", ip);
        return rule(f);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogDto> auditLogs(String action, String q, int page, int size) {
        return PageResponse.of(auditRepo.search(action == null ? "" : action, q == null ? "" : q.trim(), PageRequest.of(page, Math.min(size, 200))),
                a -> new AuditLogDto(a.getId(), a.getActorEmail(), a.getActorRole(), a.getAction(), a.getEntityType(), a.getEntityId(), a.getDetails(), a.getIpAddress(), a.getCreatedAt()));
    }

    @Transactional
    public Map<String, Object> setBeneficiaryBlock(AuthPrincipal admin, Long walletId, String action, String reason, String ip) {
        Wallet w = wallets.findById(walletId).orElseThrow(() -> ApiException.notFound("Account"));
        BeneficiaryRiskProfile p = profiles.findByWalletId(walletId).orElseGet(() -> riskService.refresh(w));
        boolean block = "BLOCK".equals(action);
        p.setBlocked(block); if (!block) { p.setFlagged(false); p.setFlagReason(null); }
        profiles.save(p); graph.invalidate();
        p = riskService.refresh(w);
        audit.log(admin, block ? "BENEFICIARY_BLOCKED" : "BENEFICIARY_UNBLOCKED", "WALLET", walletId, Sanitizer.clean(reason), ip);
        return Map.of("walletRef", walletId, "level", p.getRiskLevel().name(), "blocked", p.isBlocked());
    }

    public Map<String, Object> modelPerformance() {
        Map<String, Object> m = new LinkedHashMap<>();
        try {
            JsonNode n = ai.metrics();
            m.put("available", true); m.put("service", om.convertValue(n, Map.class));
        } catch (RuntimeException e) { m.put("available", false); m.put("message", "AI service unreachable"); }
        List<Map<String, Object>> live = new ArrayList<>();
        for (Object[] row : analyses.modelStatusStats()) live.add(Map.of("modelStatus", String.valueOf(row[0]), "count", row[1], "avgScore", row[2] == null ? 0 : ((Number) row[2]).doubleValue()));
        m.put("liveDecisions", live);
        m.put("disclaimer", "Model trained on synthetic data. Metrics describe synthetic hold-out performance only and must be re-validated on representative real-world data before any real deployment.");
        return m;
    }

    public Map<String, Object> health() {
        Map<String, Object> m = new LinkedHashMap<>();
        try { jdbc.queryForObject("select 1", Integer.class); m.put("database", "UP"); } catch (RuntimeException e) { m.put("database", "DOWN"); }
        try { JsonNode n = ai.health(); m.put("aiService", n.path("status").asText("UP")); m.put("modelStatus", n.path("model_status").asText("UNKNOWN")); m.put("modelVersion", n.path("model_version").asText("")); }
        catch (RuntimeException e) { m.put("aiService", "DOWN"); m.put("modelStatus", "UNAVAILABLE"); }
        Runtime rt = Runtime.getRuntime();
        m.put("jvmUsedMb", (rt.totalMemory() - rt.freeMemory()) / 1_048_576); m.put("jvmMaxMb", rt.maxMemory() / 1_048_576);
        m.put("uptimeSeconds", java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
        m.put("graphAnalysis", graph.snapshot().available() ? "UP" : "DEGRADED");
        m.put("checkedAt", Instant.now());
        return m;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> beneficiaryRisk() {
        List<Map<String, Object>> out = new ArrayList<>();
        profiles.findAll(Sort.by(Sort.Direction.DESC, "riskScore")).forEach(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("walletRef", p.getWallet().getId()); m.put("account", Mappers.mask(p.getWallet().getAccountNumber())); m.put("owner", Mappers.displayName(p.getWallet().getUser()));
            m.put("score", p.getRiskScore()); m.put("level", p.getRiskLevel().name()); m.put("flagged", p.isFlagged()); m.put("blocked", p.isBlocked());
            m.put("suspiciousCount", p.getSuspiciousCount()); m.put("fraudReports", p.getFraudReports()); m.put("factors", Json.stringList(p.getFactorsJson()));
            out.add(m);
        });
        return out;
    }
}
