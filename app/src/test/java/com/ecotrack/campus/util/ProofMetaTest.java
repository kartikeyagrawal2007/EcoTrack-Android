package com.ecotrack.campus.util;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.Test;

public class ProofMetaTest {
    @Test public void distanceZeroAtSamePoint() {
        assertEquals(0, ProofMeta.distanceMeters(12.9, 77.5, 12.9, 77.5), 0.001);
    }
    @Test public void oneDegreeLatitudeIsAbout111Km() {
        assertEquals(111195, ProofMeta.distanceMeters(0, 0, 1, 0), 300);
    }
    @Test public void campusCentreIsInside() {
        assertTrue(ProofMeta.inCampus(ProofMeta.CAMPUS_LAT, ProofMeta.CAMPUS_LNG));
    }
    @Test public void farAwayIsOutside() {
        assertFalse(ProofMeta.inCampus(13.0827, 80.2707));
    }
    @Test public void mockLocationNeverCountsAsInGeofence() {
        Map<String, Object> m = ProofMeta.toMap(true, ProofMeta.CAMPUS_LAT, ProofMeta.CAMPUS_LNG,
                10f, true, 1L, "c1", Collections.emptyList(), "", "Pixel", "1");
        assertEquals(false, m.get("inGeofence"));
        assertEquals(true, m.get("mock"));
    }
    @Test public void poorAccuracyIsNotInGeofence() {
        Map<String, Object> m = ProofMeta.toMap(true, ProofMeta.CAMPUS_LAT, ProofMeta.CAMPUS_LNG,
                500f, false, 1L, "c1", Collections.emptyList(), "", "Pixel", "1");
        assertEquals(false, m.get("inGeofence"));
    }
    @Test public void goodReadingOnCampusIsInGeofenceAndPending() {
        Map<String, Object> m = ProofMeta.toMap(true, ProofMeta.CAMPUS_LAT, ProofMeta.CAMPUS_LNG,
                20f, false, 1L, "c1", Arrays.asList("Bottle"), "abc", "Pixel", "1");
        assertEquals(true, m.get("inGeofence"));
        assertEquals(true, m.get("labelMatch"));
        assertEquals("pending", m.get("status"));
        assertEquals("camera", m.get("source"));
    }
    @Test public void noLocationIsFlagged() {
        Map<String, Object> m = ProofMeta.toMap(false, 5, 5, 1f, false, 1L, "c1",
                Collections.emptyList(), "", "Pixel", "1");
        assertEquals(false, m.get("hasLocation"));
        assertEquals(false, m.get("inGeofence"));
        assertEquals(0.0, (double) m.get("lat"), 0);
    }
}
