package com.trustgraph.controller;

import com.trustgraph.dto.ApiResponse;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.fraud.GraphService;
import com.trustgraph.security.SecurityUtil;
import com.trustgraph.service.AnalystService;
import com.trustgraph.service.AnalyticsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Fraud analyst")
@RestController @RequestMapping("/api/analyst")
public class AnalystController {
    private final AnalystService svc; private final AnalyticsService analytics; private final GraphService graph;
    public AnalystController(AnalystService svc, AnalyticsService analytics, GraphService graph) { this.svc = svc; this.analytics = analytics; this.graph = graph; }

    @GetMapping("/overview") public ApiResponse<Map<String, Object>> overview(@RequestParam(defaultValue = "30") int days) { return ApiResponse.ok(analytics.overview(Math.min(Math.max(days, 7), 90))); }
    @GetMapping("/cases")
    public ApiResponse<PageResponse<Map<String, Object>>> cases(@RequestParam(defaultValue = "ACTIVE") String filter, @RequestParam(required = false) String q,
                                                                @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(svc.list(filter, q, Math.max(0, page), size));
    }
    @GetMapping("/cases/{id}") public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) { return ApiResponse.ok(svc.detail(id)); }
    @PostMapping("/cases/{id}/approve")
    public ApiResponse<Map<String, Object>> approve(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest r, HttpServletRequest req) {
        return ApiResponse.ok(svc.approve(SecurityUtil.current(), id, r == null ? null : r.note(), req.getRemoteAddr()), "Case approved; settlement re-validated");
    }
    @PostMapping("/cases/{id}/reject")
    public ApiResponse<Map<String, Object>> reject(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest r, HttpServletRequest req) {
        return ApiResponse.ok(svc.reject(SecurityUtil.current(), id, r == null ? null : r.note(), req.getRemoteAddr()), "Case rejected");
    }
    @PostMapping("/cases/{id}/notes")
    public ApiResponse<Map<String, Object>> note(@PathVariable Long id, @Valid @RequestBody NoteRequest r, HttpServletRequest req) {
        return ApiResponse.ok(svc.addNote(SecurityUtil.current(), id, r.text(), req.getRemoteAddr()));
    }
    @PostMapping("/cases/{id}/investigated")
    public ApiResponse<Map<String, Object>> investigated(@PathVariable Long id, HttpServletRequest req) { return ApiResponse.ok(svc.markInvestigated(SecurityUtil.current(), id, req.getRemoteAddr())); }
    @PostMapping("/cases/{id}/escalate")
    public ApiResponse<Map<String, Object>> escalate(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest r, HttpServletRequest req) {
        return ApiResponse.ok(svc.escalate(SecurityUtil.current(), id, r == null ? null : r.note(), req.getRemoteAddr()));
    }
    @PostMapping("/beneficiaries/{walletRef}/flag")
    public ApiResponse<Map<String, Object>> flag(@PathVariable Long walletRef, @Valid @RequestBody FlagRequest r, HttpServletRequest req) {
        return ApiResponse.ok(svc.flagBeneficiary(SecurityUtil.current(), walletRef, r.reason(), req.getRemoteAddr()));
    }
    @GetMapping("/beneficiaries") public ApiResponse<List<Map<String, Object>>> beneficiaries() { return ApiResponse.ok(svc.beneficiaryIntelligence()); }
    @GetMapping("/graph") public ApiResponse<GraphDto> graph() { return ApiResponse.ok(graph.platformGraph()); }
}
