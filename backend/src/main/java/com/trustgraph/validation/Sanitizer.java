package com.trustgraph.validation;

/** Defence in depth for free text (React also escapes on render): strips angle brackets and control characters. */
public final class Sanitizer {
    private Sanitizer() {}
    public static String clean(String s) {
        if (s == null) return null;
        return s.replaceAll("[<>]", "").replaceAll("\\p{Cntrl}", " ").trim();
    }
}
