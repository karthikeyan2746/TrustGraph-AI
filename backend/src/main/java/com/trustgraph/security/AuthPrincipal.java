package com.trustgraph.security;
public record AuthPrincipal(Long userId, String email, String role) {}
