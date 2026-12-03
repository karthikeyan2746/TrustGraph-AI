package com.trustgraph.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** OTP generation and HMAC hashing. Plain OTPs are never persisted. */
public final class OtpHasher {
    private OtpHasher() {}
    private static final SecureRandom RNG = new SecureRandom();

    public static String generateOtp() { return String.format("%06d", RNG.nextInt(1_000_000)); }

    public static String hash(String otp, String txReference, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] out = mac.doFinal((txReference + ":" + otp).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : out) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { throw new IllegalStateException("OTP hashing failed", e); }
    }

    public static boolean matches(String otp, String txReference, String secret, String expectedHash) {
        if (otp == null || !otp.matches("^[0-9]{6}$")) return false;
        return MessageDigest.isEqual(hash(otp, txReference, secret).getBytes(StandardCharsets.UTF_8), expectedHash.getBytes(StandardCharsets.UTF_8));
    }
}
