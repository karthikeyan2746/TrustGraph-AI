package com.trustgraph.controller;

import com.trustgraph.dto.ApiResponse;
import com.trustgraph.security.SecurityUtil;
import com.trustgraph.service.DashboardService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Customer dashboard")
@RestController @RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService svc;
    public DashboardController(DashboardService svc) { this.svc = svc; }
    @GetMapping public ApiResponse<Map<String, Object>> get() { return ApiResponse.ok(svc.customer(SecurityUtil.current().userId())); }
}
