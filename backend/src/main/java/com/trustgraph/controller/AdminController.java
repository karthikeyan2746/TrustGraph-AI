package com.trustgraph.controller;

import com.trustgraph.audit.AuditService;
import com.trustgraph.dto.ApiResponse;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.security.SecurityUtil;
import com.trustgraph.service.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Administration")
@PreAuthorize("hasRole('ADMIN')")   // defence in depth on top of the URL rule in SecurityConfig
@RestController @RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin; private final SystemConfigService cfg; private final AnalyticsService analytics;
    public AdminController(AdminService admin, SystemConfigService cfg, AnalyticsService analytics) { this.admin = admin; this.cfg = cfg; this.analytics = analytics; }

    @GetMapping("/dashboard") public ApiResponse<Map<String, Object>> dashboard() { return ApiResponse.ok(admin.dashboard()); }
    @GetMapping("/fraud-analytics") public ApiResponse<Map<String, Object>> analytics(@RequestParam(defaultValue = "30") int days) { return ApiResponse.ok(analytics.overview(Math.min(Math.max(days, 7), 90))); }
    @GetMapping("/users")
    public ApiResponse<PageResponse<Map<String, Object>>> users(@RequestParam(required = false) String role, @RequestParam(required = false) String q,
                                                                @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(admin.users(role, q, Math.max(0, page), size));
    }
    @PostMapping("/users")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createStaff(@Valid @RequestBody CreateStaffRequest r, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(admin.createStaff(SecurityUtil.current(), r, req.getRemoteAddr())));
    }
    @PutMapping("/users/{id}/status")
    public ApiResponse<Void> status(@PathVariable Long id, @Valid @RequestBody UserStatusRequest r, HttpServletRequest req) {
        admin.setStatus(SecurityUtil.current(), id, r.status(), req.getRemoteAddr()); return ApiResponse.ok(null, "Status updated");
    }
    @PostMapping("/users/{id}/unlock")
    public ApiResponse<Void> unlock(@PathVariable Long id, HttpServletRequest req) { admin.unlock(SecurityUtil.current(), id, req.getRemoteAddr()); return ApiResponse.ok(null, "Account unlocked"); }

    @GetMapping("/fraud-configuration") public ApiResponse<Map<String, Object>> config() { return ApiResponse.ok(admin.fraudConfig()); }
    @PutMapping("/fraud-configuration")
    public ApiResponse<Map<String, Object>> updateConfig(@Valid @RequestBody FraudConfigUpdate r, HttpServletRequest req) {
        cfg.update(SecurityUtil.current(), r, req.getRemoteAddr());
        return ApiResponse.ok(admin.fraudConfig(), "Configuration saved");
    }
    @PutMapping("/fraud-rules/{id}")
    public ApiResponse<Map<String, Object>> rule(@PathVariable Long id, @Valid @RequestBody RuleUpdateRequest r, HttpServletRequest req) { return ApiResponse.ok(admin.updateRule(SecurityUtil.current(), id, r, req.getRemoteAddr())); }

    @GetMapping("/beneficiary-risk") public ApiResponse<List<Map<String, Object>>> beneficiaryRisk() { return ApiResponse.ok(admin.beneficiaryRisk()); }
    @PostMapping("/beneficiary-risk/{walletRef}")
    public ApiResponse<Map<String, Object>> block(@PathVariable Long walletRef, @Valid @RequestBody BeneficiaryLevelRequest r, HttpServletRequest req) {
        return ApiResponse.ok(admin.setBeneficiaryBlock(SecurityUtil.current(), walletRef, r.action(), r.reason(), req.getRemoteAddr()));
    }
    @GetMapping("/model-performance") public ApiResponse<Map<String, Object>> model() { return ApiResponse.ok(admin.modelPerformance()); }
    @GetMapping("/system-health") public ApiResponse<Map<String, Object>> health() { return ApiResponse.ok(admin.health()); }
    @GetMapping("/audit-logs")
    public ApiResponse<PageResponse<AuditLogDto>> audit(@RequestParam(required = false) String action, @RequestParam(required = false) String q,
                                                        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(admin.auditLogs(action, q, Math.max(0, page), size));
    }
}
