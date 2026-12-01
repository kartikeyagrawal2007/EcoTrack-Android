package com.ecotrack.campus.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;

public class StreakCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Test
    public void noCompletionsMeansNoStreak() {
        assertEquals(0, StreakCalculator.currentStreak(Collections.emptyList(), TODAY));
    }

    @Test
    public void countsConsecutiveDaysEndingToday() {
        assertEquals(3, StreakCalculator.currentStreak(Arrays.asList(
                TODAY, TODAY.minusDays(1), TODAY.minusDays(2), TODAY.minusDays(4)), TODAY));
    }

    @Test
    public void streakSurvivesUntilEndOfToday() {
        assertEquals(2, StreakCalculator.currentStreak(Arrays.asList(
                TODAY.minusDays(1), TODAY.minusDays(2)), TODAY));
    }

    @Test
    public void missedDayBreaksStreak() {
        assertEquals(0, StreakCalculator.currentStreak(Collections.singletonList(
                TODAY.minusDays(2)), TODAY));
    }

    @Test
    public void duplicateDaysCountOnce() {
        assertEquals(1, StreakCalculator.currentStreak(Arrays.asList(TODAY, TODAY), TODAY));
    }
}
