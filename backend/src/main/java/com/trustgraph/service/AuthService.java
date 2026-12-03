package com.trustgraph.service;

import com.trustgraph.audit.AuditService;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.notification.NotificationService;
import com.trustgraph.repository.*;
import com.trustgraph.security.*;
import com.trustgraph.validation.PasswordPolicy;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    public record AuthResult(AuthResponse body, String refreshToken, long refreshTtlSeconds) {}
    private static final SecureRandom RNG = new SecureRandom();
    private static final int MAX_FAILED = 5;
    private static final long LOCK_MINUTES = 15;

    private final UserRepository users; private final RoleRepository roles; private final WalletRepository wallets;
    private final RefreshTokenRepository tokens; private final AuthEventRepository events; private final PasswordEncoder encoder;
    private final JwtService jwt; private final DeviceService devices; private final AuditService audit; private final NotificationService notifications;
    private final long refreshDays; private final BigDecimal signupBalance; private final String dummyHash;

    public AuthService(UserRepository users, RoleRepository roles, WalletRepository wallets, RefreshTokenRepository tokens, AuthEventRepository events,
                       PasswordEncoder encoder, JwtService jwt, DeviceService devices, AuditService audit, NotificationService notifications,
                       @Value("${trustgraph.jwt.refresh-ttl-days}") long refreshDays, @Value("${trustgraph.signup-balance}") BigDecimal signupBalance) {
        this.users = users; this.roles = roles; this.wallets = wallets; this.tokens = tokens; this.events = events; this.encoder = encoder;
        this.jwt = jwt; this.devices = devices; this.audit = audit; this.notifications = notifications;
        this.refreshDays = refreshDays; this.signupBalance = signupBalance; this.dummyHash = encoder.encode("not-a-real-password");
    }

    private static ApiException invalid() { return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password"); }

    @Transactional
    public AuthResult register(RegisterRequest r, ClientContext ctx) {
        String email = r.email().trim().toLowerCase();
        PasswordPolicy.check(r.password(), email);
        if (users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("EMAIL_IN_USE", "An account with this email already exists");
        String city = r.homeCity() != null && com.trustgraph.domain.GeoUtil.isKnown(r.homeCity()) ? r.homeCity() : "Coimbatore";
        User u = new User();
        u.setEmail(email); u.setFullName(r.fullName().trim()); u.setPasswordHash(encoder.encode(r.password())); u.setHomeCity(city);
        u.setRole(roles.findByName("CUSTOMER").orElseThrow());
        u = users.save(u);
        Wallet w = new Wallet();
        w.setUser(u); w.setAccountNumber(newAccountNumber()); w.setBalance(signupBalance);
        wallets.save(w);
        devices.recordLogin(u, ctx, true);
        event(u.getId(), email, "REGISTERED", true, ctx);
        audit.log(u.getId(), email, "CUSTOMER", "USER_REGISTERED", "USER", String.valueOf(u.getId()), null, ctx.ip());
        notifications.notify(u, "WELCOME", "INFO", "Welcome to TrustGraph AI",
                "Your simulated wallet has been credited with demo funds. All balances and transfers are simulated.", null);
        return issue(u, ctx, UUID.randomUUID().toString(), w.getAccountNumber());
    }

    private String newAccountNumber() {
        String n;
        do { n = "TG" + String.format("%010d", (long) (RNG.nextDouble() * 9_999_999_999L)); } while (wallets.existsByAccountNumber(n));
        return n;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult login(LoginRequest r, ClientContext ctx) {
        String email = r.email().trim().toLowerCase();
        Optional<User> opt = users.findByEmailIgnoreCase(email);
        if (opt.isEmpty()) {
            encoder.matches(r.password(), dummyHash);   // equalise timing to avoid user enumeration
            event(null, email, "LOGIN_FAILURE", false, ctx);
            throw invalid();
        }
        User u = opt.get();
        Instant now = Instant.now();
        if (u.getLockedUntil() != null && u.getLockedUntil().isAfter(now)) {
            event(u.getId(), email, "LOGIN_BLOCKED_LOCKED", false, ctx);
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED", "Too many failed attempts. Please try again later.");
        }
        if (!u.isActive() || !encoder.matches(r.password(), u.getPasswordHash())) {
            if (u.isActive()) {
                u.setFailedLoginCount(u.getFailedLoginCount() + 1);
                if (u.getFailedLoginCount() >= MAX_FAILED) {
                    u.setLockedUntil(now.plus(LOCK_MINUTES, ChronoUnit.MINUTES)); u.setFailedLoginCount(0);
                    event(u.getId(), email, "ACCOUNT_LOCKED", false, ctx);
                    audit.log(u.getId(), email, u.getRole().getName(), "ACCOUNT_LOCKED", "USER", String.valueOf(u.getId()), "Too many failed logins", ctx.ip());
                    if ("CUSTOMER".equals(u.getRole().getName()))
                        notifications.notify(u, "ACCOUNT_LOCKED", "WARNING", "Account temporarily locked", "Your account was locked for " + LOCK_MINUTES + " minutes after repeated failed sign-ins.", null);
                }
                users.save(u);
            }
            event(u.getId(), email, "LOGIN_FAILURE", false, ctx);
            throw invalid();
        }
        u.setFailedLoginCount(0); u.setLockedUntil(null); users.save(u);
        String account = null;
        if ("CUSTOMER".equals(u.getRole().getName())) {
            DeviceService.DeviceInfo di = devices.recordLogin(u, ctx, false);
            account = wallets.findByUserId(u.getId()).map(Wallet::getAccountNumber).orElse(null);
            if (di.isNew()) notifications.notify(u, "NEW_DEVICE_LOGIN", "WARNING", "Sign-in from a new device",
                    "We noticed a sign-in from " + di.device().getLabel() + ". If this was not you, change your password immediately.", null);
        }
        event(u.getId(), email, "LOGIN_SUCCESS", true, ctx);
        audit.log(u.getId(), email, u.getRole().getName(), "LOGIN", "USER", String.valueOf(u.getId()), null, ctx.ip());
        return issue(u, ctx, UUID.randomUUID().toString(), account);
    }

    /** Refresh-token rotation with reuse detection: replaying a rotated token revokes the whole family. */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult refresh(String raw, ClientContext ctx) {
        if (raw == null || raw.isBlank()) throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Session expired");
        RefreshToken t = tokens.findByTokenHash(Hashing.sha256Hex(raw)).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Session expired"));
        if (t.isRevoked()) {
            tokens.findByFamilyId(t.getFamilyId()).forEach(x -> x.setRevoked(true));
            audit.log(t.getUser().getId(), t.getUser().getEmail(), t.getUser().getRole().getName(), "REFRESH_TOKEN_REUSE_DETECTED", "USER", String.valueOf(t.getUser().getId()), "Token family revoked", ctx.ip());
            event(t.getUser().getId(), t.getUser().getEmail(), "TOKEN_REUSE_DETECTED", false, ctx);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Session expired");
        }
        if (t.getExpiresAt().isBefore(Instant.now()) || !t.getUser().isActive()) throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Session expired");
        t.setRevoked(true); t.setLastUsedAt(Instant.now()); tokens.save(t);
        User u = t.getUser();
        event(u.getId(), u.getEmail(), "TOKEN_REFRESH", true, ctx);
        String account = "CUSTOMER".equals(u.getRole().getName()) ? wallets.findByUserId(u.getId()).map(Wallet::getAccountNumber).orElse(null) : null;
        return issue(u, ctx, t.getFamilyId(), account);
    }

    @Transactional
    public void logout(String raw, ClientContext ctx) {
        if (raw == null || raw.isBlank()) return;
        tokens.findByTokenHash(Hashing.sha256Hex(raw)).ifPresent(t -> {
            t.setRevoked(true); tokens.save(t);
            event(t.getUser().getId(), t.getUser().getEmail(), "LOGOUT", true, ctx);
        });
    }

    @Transactional
    public void changePassword(AuthPrincipal p, PasswordChangeRequest r, ClientContext ctx) {
        User u = users.findById(p.userId()).orElseThrow();
        if (!encoder.matches(r.currentPassword(), u.getPasswordHash())) {
            event(u.getId(), u.getEmail(), "PASSWORD_CHANGE_FAILED", false, ctx);
            throw ApiException.badRequest("INVALID_CURRENT_PASSWORD", "Current password is incorrect");
        }
        PasswordPolicy.check(r.newPassword(), u.getEmail());
        if (encoder.matches(r.newPassword(), u.getPasswordHash())) throw ApiException.badRequest("SAME_PASSWORD", "New password must differ from the current one");
        u.setPasswordHash(encoder.encode(r.newPassword())); users.save(u);
        tokens.findByUserIdAndRevokedFalse(u.getId()).forEach(t -> t.setRevoked(true));   // sign out everywhere
        event(u.getId(), u.getEmail(), "PASSWORD_CHANGED", true, ctx);
        audit.log(p, "PASSWORD_CHANGED", "USER", u.getId(), "All sessions revoked", ctx.ip());
        if ("CUSTOMER".equals(p.role())) notifications.notify(u, "PASSWORD_CHANGED", "INFO", "Password changed", "Your password was changed and all other sessions were signed out.", null);
    }

    @Transactional(readOnly = true)
    public List<SessionDto> sessions(Long userId, String currentRaw) {
        String cur = currentRaw == null ? "" : Hashing.sha256Hex(currentRaw);
        return tokens.findByUserIdAndRevokedFalseAndExpiresAtAfterOrderByCreatedAtDesc(userId, Instant.now()).stream()
                .map(t -> new SessionDto(t.getId(), DeviceService.label(t.getUserAgent()), t.getIpAddress(), t.getCreatedAt(), t.getLastUsedAt(), t.getTokenHash().equals(cur))).toList();
    }

    @Transactional
    public void revokeSession(AuthPrincipal p, Long id, ClientContext ctx) {
        RefreshToken t = tokens.findById(id).filter(x -> x.getUser().getId().equals(p.userId())).orElseThrow(() -> ApiException.notFound("Session"));
        tokens.findByFamilyId(t.getFamilyId()).forEach(x -> x.setRevoked(true));
        audit.log(p, "SESSION_REVOKED", "SESSION", id, null, ctx.ip());
    }

    public UserDto me(Long userId) {
        User u = users.findById(userId).orElseThrow();
        String acc = "CUSTOMER".equals(u.getRole().getName()) ? wallets.findByUserId(userId).map(Wallet::getAccountNumber).orElse(null) : null;
        return Mappers.user(u, acc);
    }

    private AuthResult issue(User u, ClientContext ctx, String family, String account) {
        byte[] b = new byte[32]; RNG.nextBytes(b);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
        RefreshToken t = new RefreshToken();
        t.setUser(u); t.setTokenHash(Hashing.sha256Hex(raw)); t.setFamilyId(family); t.setExpiresAt(Instant.now().plus(refreshDays, ChronoUnit.DAYS));
        t.setIpAddress(ctx.ip()); t.setUserAgent(ctx.userAgent());
        tokens.save(t);
        return new AuthResult(new AuthResponse(jwt.createAccessToken(u), jwt.accessTtlSeconds(), Mappers.user(u, account)), raw, refreshDays * 86400);
    }

    private void event(Long uid, String email, String type, boolean ok, ClientContext ctx) {
        AuthEvent e = new AuthEvent();
        e.setUserId(uid); e.setEmail(email); e.setEventType(type); e.setSuccess(ok); e.setIpAddress(ctx.ip()); e.setUserAgent(ctx.userAgent());
        events.save(e);
    }
}
