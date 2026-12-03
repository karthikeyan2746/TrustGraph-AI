package com.trustgraph.security;

import com.trustgraph.entity.User;
import com.trustgraph.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Validates the bearer token and loads role/status from the DB so disables and role changes apply immediately. */
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwt; private final UserRepository users;
    public JwtAuthFilter(JwtService jwt, UserRepository users) { this.jwt = jwt; this.users = users; }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
        String h = req.getHeader("Authorization");
        if (h != null && h.startsWith("Bearer ")) {
            try {
                Long uid = Long.valueOf(jwt.parse(h.substring(7)).getSubject());
                Optional<User> u = users.findById(uid);
                if (u.isPresent() && u.get().isActive()) {
                    AuthPrincipal p = new AuthPrincipal(uid, u.get().getEmail(), u.get().getRole().getName());
                    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(p, null, List.of(new SimpleGrantedAuthority("ROLE_" + p.role()))));
                }
            } catch (JwtException | IllegalArgumentException ignored) { /* stays unauthenticated -> 401 */ }
        }
        chain.doFilter(req, res);
    }
}
