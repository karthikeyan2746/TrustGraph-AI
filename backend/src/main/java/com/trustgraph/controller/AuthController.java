package com.trustgraph.controller;

import com.trustgraph.dto.ApiResponse;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.security.*;
import com.trustgraph.service.AuthService;
import com.trustgraph.service.AuthService.AuthResult;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/**
 * Access token: JSON body (kept in memory by the SPA). Refresh token: HttpOnly, SameSite=Strict cookie scoped to /api/auth
 * (never in a JSON body). Cookie-authenticated endpoints additionally require the X-Requested-With header (CSRF defence in depth).
 */
@Tag(name = "Authentication")
@RestController @RequestMapping("/api/auth")
public class AuthController {
    static final String COOKIE = "tg_refresh";
    private final AuthService auth; private final boolean secure;
    public AuthController(AuthService auth, @Value("${trustgraph.cookie.secure}") boolean secure) { this.auth = auth; this.secure = secure; }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest r, HttpServletRequest req) {
        return respond(auth.register(r, ClientContext.from(req)), HttpStatus.CREATED);
    }
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest r, HttpServletRequest req) {
        return respond(auth.login(r, ClientContext.from(req)), HttpStatus.OK);
    }
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(@CookieValue(name = COOKIE, required = false) String raw, HttpServletRequest req) {
        csrfHeader(req);
        return respond(auth.refresh(raw, ClientContext.from(req)), HttpStatus.OK);
    }
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@CookieValue(name = COOKIE, required = false) String raw, HttpServletRequest req) {
        csrfHeader(req);
        auth.logout(raw, ClientContext.from(req));
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie("", 0).toString()).body(ApiResponse.ok(null, "Signed out"));
    }
    @GetMapping("/me")
    public ApiResponse<UserDto> me() { return ApiResponse.ok(auth.me(SecurityUtil.current().userId())); }

    @GetMapping("/sessions")
    public ApiResponse<List<SessionDto>> sessions(@CookieValue(name = COOKIE, required = false) String raw) {
        return ApiResponse.ok(auth.sessions(SecurityUtil.current().userId(), raw));
    }
    @DeleteMapping("/sessions/{id}")
    public ApiResponse<Void> revoke(@PathVariable Long id, HttpServletRequest req) {
        auth.revokeSession(SecurityUtil.current(), id, ClientContext.from(req));
        return ApiResponse.ok(null, "Session signed out");
    }

    private ResponseEntity<ApiResponse<AuthResponse>> respond(AuthResult r, HttpStatus st) {
        return ResponseEntity.status(st).header(HttpHeaders.SET_COOKIE, cookie(r.refreshToken(), r.refreshTtlSeconds()).toString()).body(ApiResponse.ok(r.body()));
    }
    private ResponseCookie cookie(String v, long ttl) {
        return ResponseCookie.from(COOKIE, v).httpOnly(true).secure(secure).sameSite("Strict").path("/api/auth").maxAge(Duration.ofSeconds(ttl)).build();
    }
    private static void csrfHeader(HttpServletRequest req) {
        if (!"TrustGraph".equals(req.getHeader("X-Requested-With"))) throw ApiException.forbidden("CSRF_HEADER_MISSING", "Missing required header");
    }
}
