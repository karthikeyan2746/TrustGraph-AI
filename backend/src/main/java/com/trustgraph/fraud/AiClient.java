package com.trustgraph.fraud;

import com.fasterxml.jackson.databind.JsonNode;
import com.trustgraph.domain.RiskPolicy.Thresholds;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** HTTP client for the Python AI microservice (short timeouts, shared internal key). Never trusted blindly by callers. */
@Component
public class AiClient {
    public static class AiUnavailableException extends RuntimeException {
        public AiUnavailableException(String m, Throwable c) { super(m, c); }
    }
    private final RestClient rc; private final String key;

    public AiClient(@Value("${trustgraph.ai.base-url}") String baseUrl, @Value("${trustgraph.ai.internal-key}") String key,
                    @Value("${trustgraph.ai.connect-timeout-ms}") int connectMs, @Value("${trustgraph.ai.read-timeout-ms}") int readMs) {
        if (key == null || key.isBlank()) throw new IllegalStateException("AI_INTERNAL_API_KEY must be configured");
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(connectMs); f.setReadTimeout(readMs);
        this.rc = RestClient.builder().baseUrl(baseUrl).requestFactory(f).build();
        this.key = key;
    }

    private JsonNode post(String path, Object body) {
        try {
            return rc.post().uri(path).headers(h -> { if (!key.isBlank()) h.set("X-Internal-Key", key); })
                    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(JsonNode.class);
        } catch (RuntimeException e) { throw new AiUnavailableException("AI service call failed: " + path, e); }
    }
    private JsonNode get(String path) {
        try {
            return rc.get().uri(path).headers(h -> { if (!key.isBlank()) h.set("X-Internal-Key", key); }).retrieve().body(JsonNode.class);
        } catch (RuntimeException e) { throw new AiUnavailableException("AI service call failed: " + path, e); }
    }

    public JsonNode score(String ref, Map<String, Object> features, Thresholds t) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("transaction_ref", ref);
        body.put("features", features);
        body.put("thresholds", Map.of("medium", t.medium(), "high", t.high(), "critical", t.critical()));
        return post("/api/v1/fraud/score", body);
    }
    public JsonNode graph(List<Map<String, Object>> edges, Collection<String> flagged) {
        return post("/api/v1/graph/analyze", Map.of("edges", edges, "flagged_accounts", flagged));
    }
    public JsonNode metrics() { return get("/api/v1/model/metrics"); }
    public JsonNode health() { return get("/health"); }
}
