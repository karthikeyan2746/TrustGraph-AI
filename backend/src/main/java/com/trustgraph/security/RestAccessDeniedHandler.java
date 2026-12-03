package com.trustgraph.security;

import com.trustgraph.audit.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** Records unauthorized access attempts in the audit log and returns a generic 403 (no internals revealed). */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {
    private final AuditService audit;
    public RestAccessDeniedHandler(AuditService audit) { this.audit = audit; }
    @Override
    public void handle(HttpServletRequest req, HttpServletResponse res, AccessDeniedException ex) throws IOException {
        audit.logDenied(SecurityUtil.currentOrNull(), req.getMethod() + " " + req.getRequestURI(), req.getRemoteAddr());
        res.setStatus(403);
        res.setContentType("application/json");
        res.getWriter().write("{\"success\":false,\"error\":{\"code\":\"FORBIDDEN\",\"message\":\"You do not have permission to perform this action\"}}");
    }
}
