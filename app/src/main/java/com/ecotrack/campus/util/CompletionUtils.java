package com.ecotrack.campus.util;

import com.ecotrack.campus.model.Completion;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pure-Java helpers for completion document IDs, daily filters, history sorting and streaks. */
public final class CompletionUtils {

    private CompletionUtils() { }

    /** Builds the deterministic Firestore completion document ID {@code uid_challengeId_yyyy-MM-dd}. */
    public static String documentId(String uid, String challengeId, LocalDate date) {
        if (uid == null || uid.trim().isEmpty()) {
            throw new IllegalArgumentException("uid is required");
        }
        if (challengeId == null || challengeId.trim().isEmpty()) {
            throw new IllegalArgumentException("challengeId is required");
        }
        if (date == null) {
            throw new IllegalArgumentException("date is required");
        }
        return uid.trim() + "_" + challengeId.trim() + "_" + date;
    }

    /** Returns the Firestore reference path stored on completion records ({@code proofs/{id}}). */
    public static String proofDocumentPath(String completionId) {
        if (completionId == null || completionId.trim().isEmpty()) {
            throw new IllegalArgumentException("completionId is required");
        }
        return "proofs/" + completionId.trim();
    }

    /** Extracts the proof document ID from {@code proofs/{id}}, or {@code null} for local paths. */
    public static String extractProofId(String proofPath) {
        if (proofPath == null || !proofPath.startsWith("proofs/")) return null;
        String id = proofPath.substring("proofs/".length()).trim();
        return id.isEmpty() ? null : id;
    }

    /** Returns the challenge IDs completed on {@code date}. */
    public static Set<String> completedChallengeIdsForDate(Collection<Completion> completions, LocalDate date) {
        Set<String> ids = new HashSet<>();
        if (completions == null || date == null) return ids;
        String target = date.toString();
        for (Completion c : completions) {
            if (target.equals(c.getCompletedOn()) && c.getChallengeId() != null) {
                ids.add(c.getChallengeId());
            }
        }
        return ids;
    }

    /** Computes the active day streak from completion records using {@link StreakCalculator}. */
    public static int streak(Collection<Completion> completions, LocalDate today) {
        if (completions == null || completions.isEmpty()) return 0;
        List<LocalDate> days = new ArrayList<>();
        for (Completion c : completions) {
            if (c.getCompletedOn() != null && !c.getCompletedOn().isEmpty()) {
                days.add(LocalDate.parse(c.getCompletedOn()));
            }
        }
        return StreakCalculator.currentStreak(days, today);
    }

    /** Returns a copy sorted by completion date descending, then challenge title ascending. */
    public static List<Completion> sortNewestFirst(Collection<Completion> completions) {
        List<Completion> sorted = new ArrayList<>(completions);
        sorted.sort((a, b) -> {
            int dateCmp = b.getCompletedOn().compareTo(a.getCompletedOn());
            if (dateCmp != 0) return dateCmp;
            return a.getChallengeTitle().compareToIgnoreCase(b.getChallengeTitle());
        });
        return sorted;
    }
}
