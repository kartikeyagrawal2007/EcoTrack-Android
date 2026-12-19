package com.ecotrack.campus.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.ecotrack.campus.model.Completion;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public class CompletionUtilsTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    @Test
    public void documentIdFormatsUidChallengeAndDate() {
        assertEquals("user123_c1_2026-12-17",
                CompletionUtils.documentId("user123", "c1", TODAY));
        assertThrows(IllegalArgumentException.class,
                () -> CompletionUtils.documentId("", "c1", TODAY));
        assertThrows(IllegalArgumentException.class,
                () -> CompletionUtils.documentId("user123", null, TODAY));
    }

    @Test
    public void proofPathRoundTripsCompletionId() {
        assertEquals("proofs/user123_c1_2026-12-17",
                CompletionUtils.proofDocumentPath("user123_c1_2026-12-17"));
        assertEquals("user123_c1_2026-12-17",
                CompletionUtils.extractProofId("proofs/user123_c1_2026-12-17"));
        assertNull(CompletionUtils.extractProofId("/data/user/0/proof_1.jpg"));
        assertNull(CompletionUtils.extractProofId("proofs/"));
        assertNull(CompletionUtils.extractProofId(null));
    }

    @Test
    public void completedChallengeIdsForDateFiltersByTargetDay() {
        List<Completion> completions = Arrays.asList(
                new Completion(0, "c1", "Bottle", "Green", TODAY.toString(), "/tmp/a.jpg", 50),
                new Completion(0, "c3", "Notes", "Community", TODAY.minusDays(1).toString(), "/tmp/b.jpg", 40),
                new Completion(0, "c2", "Walk", "Health", TODAY.toString(), "/tmp/c.jpg", 30)
        );
        Set<String> ids = CompletionUtils.completedChallengeIdsForDate(completions, TODAY);
        assertEquals(2, ids.size());
        assertTrue(ids.contains("c1"));
        assertTrue(ids.contains("c2"));
    }

    @Test
    public void streakCalculatesConsecutiveDaysFromCompletions() {
        List<Completion> completions = Arrays.asList(
                new Completion(0, "c1", "Bottle", "Green", TODAY.toString(), null, 50),
                new Completion(0, "c2", "Walk", "Health", TODAY.toString(), null, 30),
                new Completion(0, "c1", "Bottle", "Green", TODAY.minusDays(1).toString(), null, 50),
                new Completion(0, "c4", "No plastic", "Green", TODAY.minusDays(3).toString(), null, 50)
        );
        assertEquals(2, CompletionUtils.streak(completions, TODAY));
        assertEquals(0, CompletionUtils.streak(Collections.emptyList(), TODAY));
    }

    @Test
    public void sortNewestFirstOrdersByDateDescendingThenTitle() {
        List<Completion> completions = Arrays.asList(
                new Completion(0, "c2", "Walk", "Health", "2026-12-15", null, 30),
                new Completion(0, "c3", "Share notes", "Community", "2026-12-17", null, 40),
                new Completion(0, "c1", "Avoid plastic", "Green", "2026-12-17", null, 50)
        );
        List<Completion> sorted = CompletionUtils.sortNewestFirst(completions);
        assertEquals("Avoid plastic", sorted.get(0).getChallengeTitle());
        assertEquals("Share notes", sorted.get(1).getChallengeTitle());
        assertEquals("Walk", sorted.get(2).getChallengeTitle());
    }
}
