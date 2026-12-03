package com.trustgraph.mapper;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;

public final class Json {
    private Json() {}
    private static final ObjectMapper OM = new ObjectMapper();
    public static String write(Object o) { try { return OM.writeValueAsString(o); } catch (Exception e) { return "null"; } }
    public static List<String> stringList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try { return OM.readValue(json, new TypeReference<List<String>>() {}); } catch (Exception e) { return new ArrayList<>(); }
    }
    public static List<Map<String, Object>> mapList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try { return OM.readValue(json, new TypeReference<List<Map<String, Object>>>() {}); } catch (Exception e) { return new ArrayList<>(); }
    }
    public static Map<String, Object> map(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try { return OM.readValue(json, new TypeReference<Map<String, Object>>() {}); } catch (Exception e) { return new LinkedHashMap<>(); }
    }
}
