package com.trustgraph.controller;

import com.trustgraph.dto.ApiResponse;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.security.SecurityUtil;
import com.trustgraph.service.WalletService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Wallet (simulated)")
@RestController @RequestMapping("/api/wallet")
public class WalletController {
    private final WalletService wallets;
    public WalletController(WalletService wallets) { this.wallets = wallets; }
    @GetMapping public ApiResponse<WalletDto> wallet() { return ApiResponse.ok(wallets.view(SecurityUtil.current().userId())); }
    @GetMapping("/balance")
    public ApiResponse<Map<String, BigDecimal>> balance() {
        WalletDto w = wallets.view(SecurityUtil.current().userId());
        return ApiResponse.ok(Map.of("balance", w.balance(), "availableBalance", w.availableBalance()));
    }
    @GetMapping("/ledger")
    public ApiResponse<PageResponse<LedgerEntryDto>> ledger(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(wallets.ledger(SecurityUtil.current().userId(), Math.max(0, page), size));
    }
}
