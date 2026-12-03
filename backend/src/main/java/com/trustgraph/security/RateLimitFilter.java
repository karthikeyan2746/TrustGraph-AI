package com.trustgraph.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.web.filter.OncePerRequestFilter;

/** Fixed-window per-IP rate limiter (in-memory; use a shared store such as Redis behind a load balancer). */
public class RateLimitFilter extends OncePerRequestFilter {
    private final int authLimit, apiLimit;
    private final Map<String, long[]> windows = new ConcurrentHashMap<>();
    public RateLimitFilter(int authLimit, int apiLimit) { this.authLimit = authLimit; this.apiLimit = apiLimit; }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
        boolean auth = req.getRequestURI().startsWith("/api/auth/");
        String key = req.getRemoteAddr() + (auth ? "|auth" : "|api");
        long now = System.currentTimeMillis();
        if (windows.size() > 20000) windows.clear();
        long[] w = windows.compute(key, (k, v) -> (v == null || now - v[0] >= 60_000) ? new long[]{now, 1} : new long[]{v[0], v[1] + 1});
        if (w[1] > (auth ? authLimit : apiLimit)) {
            res.setStatus(429);
            res.setContentType("application/json");
            res.setHeader("Retry-After", "60");
            res.getWriter().write("{\"success\":false,\"error\":{\"code\":\"RATE_LIMITED\",\"message\":\"Too many requests. Please slow down.\"}}");
            return;
        }
        chain.doFilter(req, res);
    }
}
