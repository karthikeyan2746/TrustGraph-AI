package com.trustgraph.dto;

import java.time.Instant;
import java.util.Map;

/** Standard envelope: {success, data, message, timestamp} or {success:false, error:{...}}. */
public record ApiResponse<T>(boolean success, T data, String message, Map<String, Object> error, Instant timestamp) {
    public static <T> ApiResponse<T> ok(T data) { return new ApiResponse<>(true, data, null, null, Instant.now()); }
    public static <T> ApiResponse<T> ok(T data, String message) { return new ApiResponse<>(true, data, message, null, Instant.now()); }
    public static ApiResponse<Void> fail(String code, String message, Map<String, ?> details) {
        Map<String, Object> err = new java.util.LinkedHashMap<>();
        err.put("code", code); err.put("message", message);
        if (details != null && !details.isEmpty()) err.put("details", details);
        return new ApiResponse<>(false, null, null, err, Instant.now());
    }
}
