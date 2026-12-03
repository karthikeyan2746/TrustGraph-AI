package com.trustgraph.service;

import com.trustgraph.audit.AuditService;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.dto.PageResponse;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.repository.*;
import com.trustgraph.security.AuthPrincipal;
import com.trustgraph.security.ClientContext;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SecurityCentreService {
    private final AuthEventRepository events; private final DeviceRepository devices; private final NotificationRepository notifs; private final UserRepository users;
    private final RefreshTokenRepository tokens; private final AuditService audit;
    public SecurityCentreService(AuthEventRepository events, DeviceRepository devices, NotificationRepository notifs, UserRepository users, RefreshTokenRepository tokens, AuditService audit) {
        this.events = events; this.devices = devices; this.notifs = notifs; this.users = users; this.tokens = tokens; this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<SecurityEventDto> events(Long uid, int page, int size) {
        return PageResponse.of(events.findByUserIdOrderByCreatedAtDesc(uid, PageRequest.of(page, Math.min(size, 100))),
                e -> new SecurityEventDto(e.getId(), e.getEventType(), e.isSuccess(), e.getIpAddress(), e.getUserAgent(), e.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public List<DeviceDto> devices(Long uid, ClientContext ctx) {
        String cur = DeviceService.fingerprint(ctx);
        return devices.findByUserIdOrderByLastSeenDesc(uid).stream()
                .map(d -> new DeviceDto(d.getId(), d.getLabel(), d.getFirstSeen(), d.getLastSeen(), d.getUseCount(), d.getUseCount() >= 3, d.getFingerprintHash().equals(cur))).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> notifications(Long uid, int page, int size) {
        return PageResponse.of(notifs.findByUserIdOrderByCreatedAtDesc(uid, PageRequest.of(page, Math.min(size, 100))), Mappers::notification);
    }

    @Transactional
    public NotificationDto acknowledge(Long uid, Long id) {
        Notification n = notifs.findByIdAndUserId(id, uid).orElseThrow(() -> ApiException.notFound("Notification"));
        n.setAcknowledged(true); notifs.save(n);
        return Mappers.notification(n);
    }

    @Transactional
    public Map<String, Object> setTransferLock(AuthPrincipal p, boolean disabled, String ip) {
        User u = users.findById(p.userId()).orElseThrow();
        u.setTransfersDisabled(disabled); users.save(u);
        audit.log(p, disabled ? "TRANSFERS_DISABLED" : "TRANSFERS_ENABLED", "USER", u.getId(), null, ip);
        AuthEvent e = new AuthEvent(); e.setUserId(u.getId()); e.setEmail(u.getEmail()); e.setEventType(disabled ? "TRANSFERS_DISABLED" : "TRANSFERS_ENABLED"); e.setSuccess(true); e.setIpAddress(ip);
        events.save(e);
        return Map.of("transfersDisabled", disabled);
    }

    @Transactional(readOnly = true)
    public SecurityOverviewDto overview(Long uid) {
        User u = users.findById(uid).orElseThrow();
        Instant now = Instant.now();
        long failed = events.countByUserIdAndEventTypeAndCreatedAtAfter(uid, "LOGIN_FAILURE", now.minus(7, ChronoUnit.DAYS));
        long unack = notifs.countByUserIdAndAcknowledgedFalse(uid);
        long known = devices.findByUserIdOrderByLastSeenDesc(uid).stream().filter(d -> d.getUseCount() >= 3).count();
        long sessions = tokens.findByUserIdAndRevokedFalseAndExpiresAtAfterOrderByCreatedAtDesc(uid, now).size();
        List<String> rec = new ArrayList<>();
        if (u.isTransfersDisabled()) rec.add("Transfers are currently disabled. Re-enable them when you are ready to send money.");
        if (failed > 0) rec.add(failed + " failed sign-in attempt(s) in the last 7 days. Consider changing your password.");
        if (unack > 0) rec.add("You have " + unack + " unacknowledged security alert(s). Review them in Notifications.");
        if (sessions > 2) rec.add("You have " + sessions + " active sessions. Sign out of any you do not recognise.");
        rec.add("Only add beneficiaries you know. New beneficiaries trigger extra checks on larger transfers.");
        rec.add("Never share verification codes. TrustGraph staff will never ask for them.");
        String status = (failed > 3 || unack > 3) ? "ATTENTION" : (failed > 0 || unack > 0) ? "GOOD" : "STRONG";
        return new SecurityOverviewDto(status, u.isTransfersDisabled(), failed, unack, known, sessions, rec);
    }
}
