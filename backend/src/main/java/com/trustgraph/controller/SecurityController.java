package com.trustgraph.controller;

import com.trustgraph.dto.ApiResponse;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.security.*;
import com.trustgraph.service.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Security Centre")
@RestController @RequestMapping("/api/security")
public class SecurityController {
    private final SecurityCentreService svc; private final TransactionQueryService tx;
    public SecurityController(SecurityCentreService svc, TransactionQueryService tx) { this.svc = svc; this.tx = tx; }

    @GetMapping("/overview") public ApiResponse<SecurityOverviewDto> overview() { return ApiResponse.ok(svc.overview(SecurityUtil.current().userId())); }
    @GetMapping("/events")
    public ApiResponse<PageResponse<SecurityEventDto>> events(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(svc.events(SecurityUtil.current().userId(), Math.max(0, page), size));
    }
    @GetMapping("/devices")
    public ApiResponse<List<DeviceDto>> devices(HttpServletRequest req) { return ApiResponse.ok(svc.devices(SecurityUtil.current().userId(), ClientContext.from(req))); }
    @GetMapping("/notifications")
    public ApiResponse<PageResponse<NotificationDto>> notifications(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(svc.notifications(SecurityUtil.current().userId(), Math.max(0, page), size));
    }
    @PostMapping("/notifications/{id}/ack")
    public ApiResponse<NotificationDto> ack(@PathVariable Long id) { return ApiResponse.ok(svc.acknowledge(SecurityUtil.current().userId(), id)); }
    @PostMapping("/report-transaction")
    public ApiResponse<Void> report(@Valid @RequestBody ReportTransactionRequest r, HttpServletRequest req) {
        tx.report(SecurityUtil.current(), r, req.getRemoteAddr());
        return ApiResponse.ok(null, "Report recorded");
    }
    @PostMapping("/transfer-lock")
    public ApiResponse<Map<String, Object>> lock(@RequestBody TransferLockRequest r, HttpServletRequest req) {
        return ApiResponse.ok(svc.setTransferLock(SecurityUtil.current(), r.disabled(), req.getRemoteAddr()));
    }
}
