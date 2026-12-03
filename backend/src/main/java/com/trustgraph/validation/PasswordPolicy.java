package com.trustgraph.validation;

import com.trustgraph.exception.ApiException;

public final class PasswordPolicy {
    private PasswordPolicy() {}
    public static void check(String pw, String email) {
        if (pw == null || pw.length() < 10 || pw.length() > 100) throw ApiException.badRequest("WEAK_PASSWORD", "Password must be 10-100 characters");
        boolean letter = pw.chars().anyMatch(Character::isLetter), digit = pw.chars().anyMatch(Character::isDigit);
        if (!letter || !digit) throw ApiException.badRequest("WEAK_PASSWORD", "Password must contain letters and digits");
        if (email != null && pw.toLowerCase().contains(email.toLowerCase().split("@")[0])) throw ApiException.badRequest("WEAK_PASSWORD", "Password must not contain your email name");
    }
}
