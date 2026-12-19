package com.ecotrack.campus.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Location, time and device facts saved with each proof, plus the campus boundary check. */
public final class ProofMeta {

    /** Campus centre and radius. Adjust to the real campus boundary agreed with the college. */
    public static final double CAMPUS_LAT = 12.9411;
    public static final double CAMPUS_LNG = 77.5657;
    public static final double CAMPUS_RADIUS_M = 700;
    public static final float MAX_ACCURACY_M = 100f;

    private ProofMeta() { }

    /** Great-circle distance in metres (haversine). */
    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    public static boolean inCampus(double lat, double lng) {
        return distanceMeters(lat, lng, CAMPUS_LAT, CAMPUS_LNG) <= CAMPUS_RADIUS_M;
    }

    /** Builds the proof fields written into the completion document. */
    public static Map<String, Object> toMap(boolean hasLocation, double lat, double lng,
                                            float accuracyM, boolean mock, long capturedAtMillis,
                                            String challengeId, List<String> labels, String hash,
                                            String deviceModel, String appVersion) {
        Map<String, Object> m = new HashMap<>();
        boolean accurate = hasLocation && accuracyM <= MAX_ACCURACY_M;
        m.put("source", "camera");
        m.put("status", "pending");
        m.put("capturedAtMillis", capturedAtMillis);
        m.put("hasLocation", hasLocation);
        m.put("lat", hasLocation ? lat : 0.0);
        m.put("lng", hasLocation ? lng : 0.0);
        m.put("accuracyM", hasLocation ? (double) accuracyM : 0.0);
        m.put("mock", hasLocation && mock);
        m.put("inGeofence", accurate && !mock && inCampus(lat, lng));
        m.put("labels", new ArrayList<>(labels));
        m.put("labelMatch", ProofChecks.labelMatches(challengeId, labels));
        m.put("hash", hash == null ? "" : hash);
        m.put("duplicate", false);
        m.put("deviceModel", deviceModel == null ? "" : deviceModel);
        m.put("appVersion", appVersion == null ? "" : appVersion);
        return m;
    }
}
