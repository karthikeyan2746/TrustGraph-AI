package com.trustgraph.service;

import com.trustgraph.entity.*;
import com.trustgraph.repository.DeviceRepository;
import com.trustgraph.security.ClientContext;
import com.trustgraph.security.Hashing;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceService {
    public record DeviceInfo(Device device, boolean isNew, double familiarity, String hash) {}
    private final DeviceRepository repo;
    public DeviceService(DeviceRepository repo) { this.repo = repo; }

    public static String fingerprint(ClientContext c) {
        return Hashing.sha256Hex(c.deviceId() != null ? "dev:" + c.deviceId() : "ua:" + c.userAgent());
    }
    static double familiarity(int uses) { return uses >= 5 ? 1.0 : uses >= 3 ? 0.8 : uses == 2 ? 0.5 : uses == 1 ? 0.25 : 0.1; }

    /** Read-only evaluation used during fraud analysis (does not create the device). */
    @Transactional(readOnly = true)
    public DeviceInfo observe(User user, ClientContext ctx) {
        String h = fingerprint(ctx);
        Optional<Device> d = repo.findByUserIdAndFingerprintHash(user.getId(), h);
        int uses = d.map(Device::getUseCount).orElse(0);
        return new DeviceInfo(d.orElse(null), d.isEmpty() || uses <= 1, familiarity(uses), h);
    }

    /** Called on successful login/registration. enrol=true marks the registering device as established. */
    @Transactional
    public DeviceInfo recordLogin(User user, ClientContext ctx, boolean enrol) {
        String h = fingerprint(ctx);
        Optional<Device> existing = repo.findByUserIdAndFingerprintHash(user.getId(), h);
        boolean isNew = existing.isEmpty();
        Device d = existing.orElseGet(() -> {
            Device n = new Device();
            n.setUser(user); n.setFingerprintHash(h); n.setLabel(label(ctx.userAgent())); n.setFirstSeen(Instant.now()); n.setUseCount(enrol ? 5 : 0);
            return n;
        });
        d.setLastSeen(Instant.now()); d.setUseCount(d.getUseCount() + (isNew && enrol ? 0 : 1));
        repo.save(d);
        return new DeviceInfo(d, isNew, familiarity(d.getUseCount()), h);
    }

    @Transactional
    public void incrementUse(Device d) { if (d != null) { d.setUseCount(d.getUseCount() + 1); d.setLastSeen(Instant.now()); repo.save(d); } }

    static String label(String ua) {
        String u = ua == null ? "" : ua;
        String browser = u.contains("Edg") ? "Edge" : u.contains("Firefox") ? "Firefox" : u.contains("Chrome") ? "Chrome" : u.contains("Safari") ? "Safari" : "Browser";
        String os = u.contains("Windows") ? "Windows" : u.contains("Android") ? "Android" : (u.contains("iPhone") || u.contains("iPad")) ? "iOS" : u.contains("Mac OS") ? "macOS" : u.contains("Linux") ? "Linux" : "Unknown OS";
        return browser + " on " + os;
    }
}
