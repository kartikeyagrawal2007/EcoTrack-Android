package com.ecotrack.campus.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.ecotrack.campus.model.CampusEvent;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class EventUtilsTest {

    private static final long NOW = 1_800_000_000_000L;

    @Test
    public void filtersOutPastEventsAndSortsUpcomingChronologically() {
        CampusEvent past = new CampusEvent("e0", "Past drive", "desc", NOW - 1_000L, "Gate", 10, false);
        CampusEvent later = new CampusEvent("e2", "Seminar", "desc", NOW + 50_000L, "Hall", 20, false);
        CampusEvent sooner = new CampusEvent("e1", "Clean-up", "desc", NOW + 10_000L, "Gate", 15, true);
        CampusEvent boundary = new CampusEvent("e3", "Boundary", "desc", NOW, "Quad", 5, false);

        List<CampusEvent> result = EventUtils.filterUpcomingAndSort(
                Arrays.asList(past, later, sooner, boundary), NOW);

        assertEquals(3, result.size());
        assertEquals("e3", result.get(0).getId());
        assertEquals("e1", result.get(1).getId());
        assertEquals("e2", result.get(2).getId());
    }

    @Test
    public void breaksTimeTiesByTitleCaseInsensitive() {
        CampusEvent b = new CampusEvent("e2", "Tree walk", "desc", NOW + 10_000L, "Gate", 5, false);
        CampusEvent a = new CampusEvent("e1", "campus clean-up", "desc", NOW + 10_000L, "Gate", 5, false);

        List<CampusEvent> result = EventUtils.filterUpcomingAndSort(Arrays.asList(b, a), NOW);

        assertEquals(2, result.size());
        assertEquals("e1", result.get(0).getId());
        assertEquals("e2", result.get(1).getId());
    }

    @Test
    public void computesNextAttendeeCountSafely() {
        assertEquals(46, EventUtils.nextAttendeeCount(45, false));
        assertEquals(44, EventUtils.nextAttendeeCount(45, true));
        assertEquals(0, EventUtils.nextAttendeeCount(0, true));
        assertTrue(EventUtils.filterUpcomingAndSort(Collections.emptyList(), NOW).isEmpty());
    }
}
