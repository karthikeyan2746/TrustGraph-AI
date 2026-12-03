package com.trustgraph.service;

import com.trustgraph.entity.User;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * DEVELOPMENT-ONLY mock delivery: keeps the latest OTP per transaction in memory so the demo UI can show a
 * "dev inbox". It is NOT production-ready. When trustgraph.dev.otp-endpoint-enabled=false the code is not retained anywhere.
 */
@Component
public class DevMailboxOtpDelivery implements OtpDelivery {
    private static final Logger log = LoggerFactory.getLogger(DevMailboxOtpDelivery.class);
    private record Entry(Long userId, String otp, Instant at) {}
    private final Map<String, Entry> mailbox = new ConcurrentHashMap<>();
    private final boolean devEnabled;
    public DevMailboxOtpDelivery(@Value("${trustgraph.dev.otp-endpoint-enabled}") boolean devEnabled) { this.devEnabled = devEnabled; }

    @Override
    public void deliver(User user, String txReference, String otp) {
        if (devEnabled) {
            if (mailbox.size() > 5000) mailbox.clear();
            mailbox.put(txReference, new Entry(user.getId(), otp, Instant.now()));
            log.warn("[DEV-ONLY] Verification code for {} placed in the in-memory dev mailbox", txReference);
        } else {
            log.info("Verification code generated for {} but no delivery adapter is configured (implement OtpDelivery for SMS/email)", txReference);
        }
    }
    public boolean isDevEnabled() { return devEnabled; }
    public Optional<String> peek(String txReference, Long userId) {
        if (!devEnabled) return Optional.empty();
        Entry e = mailbox.get(txReference);
        if (e == null || !e.userId().equals(userId) || e.at().plusSeconds(900).isBefore(Instant.now())) return Optional.empty();
        return Optional.of(e.otp());
    }
}
