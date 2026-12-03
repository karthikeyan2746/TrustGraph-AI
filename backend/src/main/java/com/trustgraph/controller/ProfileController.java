package com.trustgraph.controller;

import com.trustgraph.audit.AuditService;
import com.trustgraph.dto.ApiResponse;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.domain.GeoUtil;
import com.trustgraph.entity.User;
import com.trustgraph.exception.ApiException;
import com.trustgraph.repository.UserRepository;
import com.trustgraph.security.*;
import com.trustgraph.service.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Profile")
@RestController @RequestMapping("/api/profile")
public class ProfileController {
    private final UserRepository users; private final AuthService auth; private final AuditService audit;
    public ProfileController(UserRepository users, AuthService auth, AuditService audit) { this.users = users; this.auth = auth; this.audit = audit; }

    @GetMapping public ApiResponse<UserDto> get() { return ApiResponse.ok(auth.me(SecurityUtil.current().userId())); }

    @PutMapping
    public ApiResponse<UserDto> update(@Valid @RequestBody ProfileUpdateRequest r, HttpServletRequest req) {
        AuthPrincipal p = SecurityUtil.current();
        User u = users.findById(p.userId()).orElseThrow();
        if (r.fullName() != null && !r.fullName().isBlank()) u.setFullName(r.fullName().trim());
        if (r.homeCity() != null && !r.homeCity().isBlank()) {
            if (!GeoUtil.isKnown(r.homeCity())) throw ApiException.badRequest("UNKNOWN_CITY", "Unsupported city");
            u.setHomeCity(r.homeCity());
        }
        users.save(u);
        audit.log(p, "PROFILE_UPDATED", "USER", u.getId(), null, req.getRemoteAddr());
        return ApiResponse.ok(auth.me(p.userId()), "Profile updated");
    }

    @PostMapping("/password")
    public ApiResponse<Void> password(@Valid @RequestBody PasswordChangeRequest r, HttpServletRequest req) {
        auth.changePassword(SecurityUtil.current(), r, ClientContext.from(req));
        return ApiResponse.ok(null, "Password changed. Other sessions were signed out.");
    }

    @GetMapping("/cities") public ApiResponse<java.util.List<String>> cities() { return ApiResponse.ok(new java.util.ArrayList<>(GeoUtil.CITIES.keySet())); }
}
