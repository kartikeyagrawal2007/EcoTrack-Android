package com.ecotrack.campus.util;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ImageUtilsTest {

    @Test
    public void scalesDownLandscapeAndPortraitKeepingAspectRatio() {
        assertArrayEquals(new int[]{640, 480}, ImageUtils.scaleDimensions(1600, 1200, 640));
        assertArrayEquals(new int[]{360, 640}, ImageUtils.scaleDimensions(1080, 1920, 640));
        assertArrayEquals(new int[]{500, 300}, ImageUtils.scaleDimensions(500, 300, 640));
    }

    @Test
    public void stepsQualityDownUntilUnderTargetBytes() {
        List<Integer> tried = new ArrayList<>();
        byte[] result = ImageUtils.compressToTarget(quality -> {
            tried.add(quality);
            // Simulate size shrinking as quality drops: hits <= 150 KB at quality 55.
            int size = quality > 55 ? 180 * 1024 : 120 * 1024;
            return new byte[size];
        }, ImageUtils.TARGET_PROOF_BYTES, ImageUtils.MAX_PROOF_BYTES);

        assertNotNull(result);
        assertEquals(120 * 1024, result.length);
        assertEquals(Arrays.asList(85, 75, 65, 55), tried);
    }

    @Test
    public void acceptsLowestQualityIfBetweenTargetAndMaxCeiling() {
        byte[] result = ImageUtils.compressToTarget(
                quality -> new byte[175 * 1024],
                ImageUtils.TARGET_PROOF_BYTES,
                ImageUtils.MAX_PROOF_BYTES);

        assertNotNull(result);
        assertEquals(175 * 1024, result.length);
    }

    @Test
    public void returnsNullWhenEvenLowestQualityExceedsMaxBytes() {
        byte[] result = ImageUtils.compressToTarget(
                quality -> new byte[220 * 1024],
                ImageUtils.TARGET_PROOF_BYTES,
                ImageUtils.MAX_PROOF_BYTES);

        assertNull(result);
    }
}
