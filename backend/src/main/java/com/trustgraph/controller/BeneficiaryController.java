package com.trustgraph.controller;

import com.trustgraph.beneficiary.BeneficiaryService;
import com.trustgraph.dto.ApiResponse;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.fraud.GraphService;
import com.trustgraph.repository.BeneficiaryRepository;
import com.trustgraph.security.SecurityUtil;
import com.trustgraph.service.WalletService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Beneficiaries")
@RestController @RequestMapping("/api/beneficiaries")
public class BeneficiaryController {
    private final BeneficiaryService service; private final GraphService graph; private final WalletService wallets; private final BeneficiaryRepository repo;
    public BeneficiaryController(BeneficiaryService service, GraphService graph, WalletService wallets, BeneficiaryRepository repo) { this.service = service; this.graph = graph; this.wallets = wallets; this.repo = repo; }

    @PostMapping
    public ResponseEntity<ApiResponse<BeneficiaryDto>> add(@Valid @RequestBody BeneficiaryCreateRequest r, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(service.add(SecurityUtil.current(), r, req.getRemoteAddr())));
    }
    @GetMapping public ApiResponse<List<BeneficiaryDto>> list() { return ApiResponse.ok(service.list(SecurityUtil.current().userId())); }
    @GetMapping("/{id}") public ApiResponse<BeneficiaryDto> get(@PathVariable Long id) { return ApiResponse.ok(service.get(SecurityUtil.current().userId(), id)); }
    @DeleteMapping("/{id}")
    public ApiResponse<Void> remove(@PathVariable Long id, HttpServletRequest req) { service.remove(SecurityUtil.current(), id, req.getRemoteAddr()); return ApiResponse.ok(null, "Beneficiary removed"); }

    /** Customer's own transfer network (own account + own counterparties only). */
    @GetMapping("/graph")
    public ApiResponse<GraphDto> graph() {
        Long uid = SecurityUtil.current().userId();
        return ApiResponse.ok(graph.egoGraph(null, wallets.walletOf(uid), repo.findByOwnerIdAndStatusOrderByCreatedAtDesc(uid, "ACTIVE")));
    }
}
