package com.trustgraph.security;

import jakarta.servlet.http.HttpServletRequest;

/** Request metadata used by fraud analysis. Device id and simulated location are client-supplied demo signals. */
public record ClientContext(String ip, String userAgent, String deviceId, String simLocation) {
    public static ClientContext from(HttpServletRequest r) {
        String ua = r.getHeader("User-Agent");
        return new ClientContext(r.getRemoteAddr(), ua == null ? "unknown" : ua.substring(0, Math.min(ua.length(), 250)),
                clean(r.getHeader("X-Device-Id"), 64), clean(r.getHeader("X-Sim-Location"), 40));
    }
    private static String clean(String v, int max) {
        if (v == null) return null;
        String s = v.trim();
        return s.matches("^[A-Za-z0-9 _.-]{1," + max + "}$") ? s : null;
    }
}
