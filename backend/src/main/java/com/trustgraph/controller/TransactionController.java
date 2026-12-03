package com.trustgraph.controller;

import com.trustgraph.dto.ApiResponse;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.entity.Transaction;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.security.*;
import com.trustgraph.service.*;
import com.trustgraph.transaction.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Transactions")
@RestController @RequestMapping("/api/transactions")
public class TransactionController {
    private final TransferService transfers; private final TransactionQueryService query; private final StepUpService stepUp; private final WalletService wallets;
    public TransactionController(TransferService transfers, TransactionQueryService query, StepUpService stepUp, WalletService wallets) {
        this.transfers = transfers; this.query = query; this.stepUp = stepUp; this.wallets = wallets;
    }

    /** Creates a transfer; the fraud engine decides ALLOW / STEP_UP_REQUIRED / REVIEW_PENDING / BLOCKED. Idempotent per idempotencyKey. */
    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<TransactionDto>> transfer(@Valid @RequestBody TransferRequest r, HttpServletRequest req) {
        AuthPrincipal p = SecurityUtil.current();
        TransferOutcome o = transfers.transfer(p, r, ClientContext.from(req));
        Long wid = wallets.walletOf(p.userId()).getId();
        return ResponseEntity.status(o.duplicate() ? HttpStatus.OK : HttpStatus.CREATED).body(ApiResponse.ok(Mappers.tx(o.transaction(), wid, o.duplicate())));
    }
    @GetMapping
    public ApiResponse<PageResponse<TransactionDto>> list(@RequestParam(required = false) String status, @RequestParam(required = false) String q,
                                                          @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(query.list(SecurityUtil.current().userId(), status, q, Math.max(0, page), size));
    }
    @GetMapping("/pending")
    public ApiResponse<List<TransactionDto>> pending() { return ApiResponse.ok(query.pending(SecurityUtil.current().userId())); }
    @GetMapping("/{id}")
    public ApiResponse<TransactionDto> get(@PathVariable Long id) { return ApiResponse.ok(query.get(SecurityUtil.current().userId(), id)); }
    @GetMapping("/{id}/risk")
    public ApiResponse<RiskDto> risk(@PathVariable Long id) { return ApiResponse.ok(query.risk(SecurityUtil.current().userId(), id)); }
    @GetMapping("/{id}/receipt")
    public ApiResponse<Map<String, Object>> receipt(@PathVariable Long id) { return ApiResponse.ok(query.receipt(SecurityUtil.current().userId(), id)); }

    @PostMapping("/{id}/step-up")
    public ApiResponse<TransactionDto> verify(@PathVariable Long id, @Valid @RequestBody StepUpRequest r) {
        AuthPrincipal p = SecurityUtil.current();
        Transaction t = stepUp.verify(p, id, r.otp());
        return ApiResponse.ok(Mappers.tx(t, wallets.walletOf(p.userId()).getId(), false));
    }
    @PostMapping("/{id}/step-up/resend")
    public ApiResponse<Void> resend(@PathVariable Long id) { stepUp.resend(SecurityUtil.current(), id); return ApiResponse.ok(null, "A new verification code was sent"); }
}
