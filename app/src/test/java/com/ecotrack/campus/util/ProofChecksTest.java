package com.ecotrack.campus.util;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class ProofChecksTest {
    @Test public void labelMatchIgnoresCase() {
        assertTrue(ProofChecks.labelMatches("c2", Arrays.asList("Bicycle wheel")));
    }
    @Test public void unrelatedLabelsDoNotMatch() {
        assertFalse(ProofChecks.labelMatches("c1", Arrays.asList("Cat", "Sofa")));
    }
    @Test public void noLabelsOrUnknownChallengeDoNotMatch() {
        assertFalse(ProofChecks.labelMatches("c1", Collections.emptyList()));
        assertFalse(ProofChecks.labelMatches("zz", Arrays.asList("bottle")));
        assertFalse(ProofChecks.labelMatches("c1", null));
    }
    @Test public void dHashSameImageSameHash() {
        int[] g = new int[72];
        for (int i = 0; i < 72; i++) g[i] = (i * 37) % 256;
        assertEquals(ProofChecks.dHash(g), ProofChecks.dHash(g.clone()));
    }
    @Test public void dHashFlatImageIsZeroAnd16Chars() {
        String h = ProofChecks.dHash(new int[72]);
        assertEquals("0000000000000000", h);
    }
    @Test public void dHashRisingRowsAreAllOnes() {
        int[] g = new int[72];
        for (int y = 0; y < 8; y++) for (int x = 0; x < 9; x++) g[y * 9 + x] = x;
        assertEquals("ffffffffffffffff", ProofChecks.dHash(g));
    }
    @Test(expected = IllegalArgumentException.class) public void dHashWrongSizeThrows() {
        ProofChecks.dHash(new int[10]);
    }
}
