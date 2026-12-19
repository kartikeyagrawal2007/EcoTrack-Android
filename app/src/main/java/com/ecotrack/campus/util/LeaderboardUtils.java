package com.ecotrack.campus.util;

import com.ecotrack.campus.model.LeaderboardEntry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Pure-Java sorting, tie-breaking and rank assignment for the leaderboard. */
public final class LeaderboardUtils {

    private LeaderboardUtils() { }

    /**
     * Sorts entries by points descending, then name ascending (case-insensitive) for stable ties,
     * assigns 1-based ranks, and caps the result to {@code limit} entries when {@code limit > 0}.
     */
    public static List<LeaderboardEntry> rankEntries(Collection<LeaderboardEntry> entries, int limit) {
        List<LeaderboardEntry> sorted = new ArrayList<>();
        if (entries == null || entries.isEmpty()) return sorted;
        sorted.addAll(entries);
        sorted.sort((a, b) -> {
            if (a.getPoints() != b.getPoints()) {
                return Integer.compare(b.getPoints(), a.getPoints());
            }
            String nameA = a.getName() != null ? a.getName() : "";
            String nameB = b.getName() != null ? b.getName() : "";
            int nameCmp = nameA.compareToIgnoreCase(nameB);
            if (nameCmp != 0) return nameCmp;
            return Boolean.compare(a.isCurrentUser(), b.isCurrentUser());
        });
        if (limit > 0 && sorted.size() > limit) {
            sorted = new ArrayList<>(sorted.subList(0, limit));
        }
        for (int i = 0; i < sorted.size(); i++) {
            sorted.get(i).setRank(i + 1);
        }
        return sorted;
    }

    /** Returns the entry belonging to the current user, or {@code null} if absent. */
    public static LeaderboardEntry findCurrentUser(Collection<LeaderboardEntry> entries) {
        if (entries == null) return null;
        for (LeaderboardEntry entry : entries) {
            if (entry.isCurrentUser()) return entry;
        }
        return null;
    }
}
