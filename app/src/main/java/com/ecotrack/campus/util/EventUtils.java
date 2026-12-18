package com.ecotrack.campus.util;

import com.ecotrack.campus.model.CampusEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Pure-Java filtering, sorting and attendee count helpers for campus events. */
public final class EventUtils {

    private EventUtils() { }

    /** Returns upcoming events ({@code startsAtMillis >= nowMillis}) sorted earliest first. */
    public static List<CampusEvent> filterUpcomingAndSort(Collection<CampusEvent> events, long nowMillis) {
        List<CampusEvent> upcoming = new ArrayList<>();
        if (events == null || events.isEmpty()) return upcoming;
        for (CampusEvent event : events) {
            if (event != null && event.getStartsAtMillis() >= nowMillis) {
                upcoming.add(event);
            }
        }
        upcoming.sort((a, b) -> {
            int cmp = Long.compare(a.getStartsAtMillis(), b.getStartsAtMillis());
            if (cmp != 0) return cmp;
            String titleA = a.getTitle() != null ? a.getTitle() : "";
            String titleB = b.getTitle() != null ? b.getTitle() : "";
            return titleA.compareToIgnoreCase(titleB);
        });
        return upcoming;
    }

    /** Computes the resulting attendee count when toggling an RSVP (never negative). */
    public static int nextAttendeeCount(int currentCount, boolean currentlyGoing) {
        if (currentlyGoing) {
            return Math.max(0, currentCount - 1);
        }
        return currentCount + 1;
    }
}
