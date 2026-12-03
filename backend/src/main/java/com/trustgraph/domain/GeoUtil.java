package com.trustgraph.domain;

import java.util.LinkedHashMap;
import java.util.Map;

/** Simulated geolocation: named cities + haversine distance. */
public final class GeoUtil {
    private GeoUtil() {}
    public static final Map<String, double[]> CITIES = new LinkedHashMap<>();
    static {
        CITIES.put("Coimbatore", new double[]{11.0168, 76.9558});
        CITIES.put("Chennai", new double[]{13.0827, 80.2707});
        CITIES.put("Bengaluru", new double[]{12.9716, 77.5946});
        CITIES.put("Kochi", new double[]{9.9312, 76.2673});
        CITIES.put("Hyderabad", new double[]{17.3850, 78.4867});
        CITIES.put("Mumbai", new double[]{19.0760, 72.8777});
        CITIES.put("Delhi", new double[]{28.6139, 77.2090});
        CITIES.put("Kolkata", new double[]{22.5726, 88.3639});
        CITIES.put("Dubai", new double[]{25.2048, 55.2708});
    }
    public static boolean isKnown(String city) { return city != null && CITIES.containsKey(city); }
    public static double distanceKm(String cityA, String cityB) {
        double[] a = CITIES.get(cityA), b = CITIES.get(cityB);
        if (a == null || b == null) return 0.0;
        double dLat = Math.toRadians(b[0] - a[0]), dLon = Math.toRadians(b[1] - a[1]);
        double h = Math.pow(Math.sin(dLat / 2), 2) + Math.cos(Math.toRadians(a[0])) * Math.cos(Math.toRadians(b[0])) * Math.pow(Math.sin(dLon / 2), 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
    }
}
