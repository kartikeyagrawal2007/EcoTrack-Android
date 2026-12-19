package com.ecotrack.campus.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.ecotrack.campus.model.LeaderboardEntry;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class LeaderboardUtilsTest {

    @Test
    public void sortsByPointsDescendingThenNameAscendingForTies() {
        LeaderboardEntry rohan = new LeaderboardEntry("Rohan Gupta", "ME, 4th year", 200, false);
        LeaderboardEntry aarav = new LeaderboardEntry("aarav Mehta", "CSE, 3rd year", 200, true);
        LeaderboardEntry sneha = new LeaderboardEntry("Sneha Iyer", "ECE, 2nd year", 350, false);
        LeaderboardEntry priya = new LeaderboardEntry("Priya Nair", "IT, 3rd year", 200, false);

        List<LeaderboardEntry> ranked = LeaderboardUtils.rankEntries(
                Arrays.asList(rohan, aarav, sneha, priya), 20);

        assertEquals(4, ranked.size());
        assertEquals("Sneha Iyer", ranked.get(0).getName());
        assertEquals(1, ranked.get(0).getRank());

        assertEquals("aarav Mehta", ranked.get(1).getName());
        assertEquals(2, ranked.get(1).getRank());

        assertEquals("Priya Nair", ranked.get(2).getName());
        assertEquals(3, ranked.get(2).getRank());

        assertEquals("Rohan Gupta", ranked.get(3).getName());
        assertEquals(4, ranked.get(3).getRank());
    }

    @Test
    public void capsListAtTop20WithSequentialRanks() {
        List<LeaderboardEntry> all = new ArrayList<>();
        for (int i = 1; i <= 25; i++) {
            all.add(new LeaderboardEntry("Student " + i, "CSE", i * 10, i == 3));
        }

        List<LeaderboardEntry> top20 = LeaderboardUtils.rankEntries(all, 20);
        assertEquals(20, top20.size());
        assertEquals(1, top20.get(0).getRank());
        assertEquals(250, top20.get(0).getPoints());
        assertEquals(20, top20.get(19).getRank());
        assertEquals(60, top20.get(19).getPoints());
        assertNull(LeaderboardUtils.findCurrentUser(top20));
    }

    @Test
    public void findsCurrentUserWhenInTop20() {
        LeaderboardEntry me = new LeaderboardEntry("Kartikey", "CSE", 150, true);
        LeaderboardEntry peer = new LeaderboardEntry("Aarav", "ECE", 200, false);

        List<LeaderboardEntry> ranked = LeaderboardUtils.rankEntries(Arrays.asList(me, peer), 20);
        LeaderboardEntry found = LeaderboardUtils.findCurrentUser(ranked);
        assertSame(me, found);
        assertEquals(2, found.getRank());
    }

    @Test
    public void handlesEmptyInput() {
        assertTrue(LeaderboardUtils.rankEntries(Collections.emptyList(), 20).isEmpty());
        assertNull(LeaderboardUtils.findCurrentUser(Collections.emptyList()));
    }
}
