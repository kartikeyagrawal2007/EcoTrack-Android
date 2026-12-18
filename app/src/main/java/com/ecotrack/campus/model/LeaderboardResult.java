package com.ecotrack.campus.model;

import java.util.List;

/** Top leaderboard entries plus the current user's standing (even if outside the top 20). */
public class LeaderboardResult {

    private final List<LeaderboardEntry> topEntries;
    private final LeaderboardEntry currentUserEntry;
    private final boolean inTopList;

    public LeaderboardResult(List<LeaderboardEntry> topEntries,
                             LeaderboardEntry currentUserEntry,
                             boolean inTopList) {
        this.topEntries = topEntries;
        this.currentUserEntry = currentUserEntry;
        this.inTopList = inTopList;
    }

    public List<LeaderboardEntry> getTopEntries() { return topEntries; }
    public LeaderboardEntry getCurrentUserEntry() { return currentUserEntry; }
    public boolean isInTopList() { return inTopList; }
}
