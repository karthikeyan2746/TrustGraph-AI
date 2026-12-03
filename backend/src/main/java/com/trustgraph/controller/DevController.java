package com.trustgraph.controller;

import com.trustgraph.dto.ApiResponse;
import com.trustgraph.exception.ApiException;
import com.trustgraph.security.SecurityUtil;
import com.trustgraph.service.DevMailboxOtpDelivery;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

/** DEVELOPMENT ONLY. Returns 404 unless DEV_OTP_ENDPOINT_ENABLED=true. Must never be enabled in production. */
@Tag(name = "Dev tools (disabled by default)")
@RestController @RequestMapping("/api/dev")
public class DevController {
    private final DevMailboxOtpDelivery mailbox;
    public DevController(DevMailboxOtpDelivery mailbox) { this.mailbox = mailbox; }

    @GetMapping("/otp/{reference}")
    public ApiResponse<Map<String, String>> otp(@PathVariable String reference) {
        if (!mailbox.isDevEnabled()) throw ApiException.notFound("Resource");
        String otp = mailbox.peek(reference, SecurityUtil.current().userId()).orElseThrow(() -> ApiException.notFound("Verification code"));
        return ApiResponse.ok(Map.of("otp", otp, "warning", "DEV-ONLY mock delivery. Not available in production."));
    }
    @GetMapping("/status")
    public ApiResponse<Map<String, Boolean>> status() { return ApiResponse.ok(Map.of("devOtpMailbox", mailbox.isDevEnabled())); }
}
