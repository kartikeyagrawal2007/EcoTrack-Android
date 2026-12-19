package com.ecotrack.campus.util;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Automatic proof checks. They only flag a proof for faculty review; they never reject it. */
public final class ProofChecks {

    private ProofChecks() { }

    /** Image labels that would plausibly appear in a photo for each challenge. */
    public static List<String> expectedLabels(String challengeId) {
        if (challengeId == null) return Arrays.asList();
        switch (challengeId) {
            case "c1": return Arrays.asList("bottle", "water", "drinkware", "cup", "glass", "tableware");
            case "c2": return Arrays.asList("bicycle", "bike", "road", "street", "shoe", "footwear", "sidewalk", "wheel", "tire", "path", "pedestrian", "outdoor");
            case "c3": return Arrays.asList("paper", "book", "text", "notebook", "document", "laptop", "desk", "table", "handwriting", "student");
            case "c4": return Arrays.asList("bag", "cup", "cloth", "tote", "bottle", "glass", "metal", "steel", "textile");
            case "c5": return Arrays.asList("stairs", "staircase", "building", "floor", "architecture", "handrail", "step");
            case "c6": return Arrays.asList("light", "lamp", "fan", "ceiling", "switch", "room", "lighting", "wall");
            case "c7": return Arrays.asList("waste", "trash", "bin", "recycling", "garbage", "container", "plastic", "paper");
            case "c8": return Arrays.asList("book", "clothing", "clothes", "box", "shirt", "textile", "bag", "package");
            default: return Arrays.asList();
        }
    }

    /** True if any detected label contains one of the challenge's expected words. */
    public static boolean labelMatches(String challengeId, List<String> detected) {
        if (detected == null) return false;
        for (String label : detected) {
            String l = label.toLowerCase(Locale.ROOT);
            for (String want : expectedLabels(challengeId)) {
                if (l.contains(want)) return true;
            }
        }
        return false;
    }

    /** Difference hash of a 9x8 grayscale grid (row-major, 72 values) as 16 hex characters. */
    public static String dHash(int[] gray9x8) {
        if (gray9x8 == null || gray9x8.length != 72) throw new IllegalArgumentException("need 72 values");
        long bits = 0;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                bits <<= 1;
                if (gray9x8[y * 9 + x] < gray9x8[y * 9 + x + 1]) bits |= 1;
            }
        }
        return String.format(Locale.ROOT, "%016x", bits);
    }
}
