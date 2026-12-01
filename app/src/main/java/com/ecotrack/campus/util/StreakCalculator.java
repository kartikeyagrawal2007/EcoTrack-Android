package com.ecotrack.campus.util;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Counts how many days in a row the user has completed at least one challenge.
 * A streak is still alive if the last completion was yesterday (today isn't over yet).
 */
public final class StreakCalculator {

    private StreakCalculator() { }

    public static int currentStreak(Collection<LocalDate> completionDays, LocalDate today) {
        Set<LocalDate> days = new HashSet<>(completionDays);
        LocalDate cursor = days.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        while (days.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }
}
