package com.trustgraph.security;

import com.trustgraph.entity.User;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private final SecretKey key;
    private final long accessTtlSeconds;

    public JwtService(@Value("${trustgraph.jwt.secret}") String secret, @Value("${trustgraph.jwt.access-ttl-minutes}") long ttlMinutes) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");
        if (secret.startsWith("dev-only")) log.warn("Using the DEV-ONLY JWT secret. Set JWT_SECRET before any shared deployment.");
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessTtlSeconds = ttlMinutes * 60;
    }
    public long accessTtlSeconds() { return accessTtlSeconds; }

    public String createAccessToken(User u) {
        Instant now = Instant.now();
        return Jwts.builder().subject(String.valueOf(u.getId())).claim("email", u.getEmail()).claim("role", u.getRole().getName())
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(accessTtlSeconds))).signWith(key).compact();
    }
    public Claims parse(String token) { return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload(); }
}
