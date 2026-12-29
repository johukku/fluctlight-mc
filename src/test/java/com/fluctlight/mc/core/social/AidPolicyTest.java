package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.social.AidPolicy.Verdict;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AidPolicyTest {
    private static final float EPS = 1e-5f;

    private static float pluck(float boldness, float lambda, boolean cover, int others, float hp) {
        return AidPolicy.pluck(boldness, 0.5f, lambda, cover, others, hp);
    }

    @Test
    void everythingThatGivesCourageCounts() {
        assertEquals(0.40f, pluck(0.30f, 0.0f, false, 0, 1.0f), EPS);
        assertEquals(0.40f + 0.35f * 0.6f, pluck(0.30f, 0.6f, false, 0, 1.0f), EPS);
        assertEquals(0.60f, pluck(0.30f, 0.0f, true, 0, 1.0f), EPS);
        assertEquals(0.50f, pluck(0.30f, 0.0f, false, 2, 1.0f), EPS);
        assertEquals(0.20f, pluck(0.30f, 0.0f, false, 0, 0.6f), EPS);
    }

    @Test
    void courageIsCatchingOnlyUpToAPoint() {
        assertEquals(pluck(0.3f, 0, false, 3, 1), pluck(0.3f, 0, false, 40, 1), EPS);
        assertEquals(pluck(0.3f, 0, false, 0, 1), pluck(0.3f, 0, false, -1, 1), EPS);
    }

    @Test
    void dislikeNeitherHelpsNorHinders() {
        assertEquals(pluck(0.3f, 0, false, 0, 1), pluck(0.3f, -0.9f, false, 0, 1), EPS);
    }

    @Test
    void betweenRunningAndThrowingThereIsHesitation() {
        assertEquals(Verdict.KEEP_RUNNING, AidPolicy.decide(0.449f, true));
        assertEquals(Verdict.THINK_BETTER_OF_IT, AidPolicy.decide(0.45f, true));
        assertEquals(Verdict.THINK_BETTER_OF_IT, AidPolicy.decide(0.549f, true));
        assertEquals(Verdict.LEND_A_HAND, AidPolicy.decide(0.55f, true));
    }

    @Test
    void nobodyThrowsThroughAFriend() {
        assertEquals(Verdict.THINK_BETTER_OF_IT, AidPolicy.decide(1.5f, false));
        assertEquals(Verdict.KEEP_RUNNING, AidPolicy.decide(0.2f, false));
    }

    @Test
    void everyConditionOfSafetyIsNeeded() {
        assertTrue(AidPolicy.isSafeToPeek(true, false, 1.0f, 80, false, 8, false, true, true));
        assertFalse(AidPolicy.isSafeToPeek(false, false, 1.0f, 80, false, 8, false, true, true), "a child");
        assertFalse(AidPolicy.isSafeToPeek(true, true, 1.0f, 80, false, 8, false, true, true), "busy");
        assertFalse(AidPolicy.isSafeToPeek(true, false, 0.59f, 80, false, 8, false, true, true), "wounded");
        assertFalse(AidPolicy.isSafeToPeek(true, false, 1.0f, 79, false, 8, false, true, true), "just hurt");
        assertFalse(AidPolicy.isSafeToPeek(true, false, 1.0f, 80, true, 8, false, true, true), "targeted");
        assertFalse(AidPolicy.isSafeToPeek(true, false, 1.0f, 80, false, 8, false, false, true), "cornered");
        assertFalse(AidPolicy.isSafeToPeek(true, false, 1.0f, 80, false, 8, false, true, false), "nobody in need");
    }

    @Test
    void coverLetsItDareFromCloserBy() {
        for (boolean cover : new boolean[]{false, true}) {
            double near = cover ? 4.0 : 6.0;
            assertFalse(AidPolicy.isSafeToPeek(true, false, 1, 500, false, near - 0.01, cover, true, true));
            assertTrue(AidPolicy.isSafeToPeek(true, false, 1, 500, false, near, cover, true, true));
            assertTrue(AidPolicy.isSafeToPeek(true, false, 1, 500, false, 10.0, cover, true, true));
            assertFalse(AidPolicy.isSafeToPeek(true, false, 1, 500, false, 10.01, cover, true, true));
        }
    }

    @Test
    void aRockDoesNotMove() {
        assertEquals(0.14, AidPolicy.push(0.0), 1e-9);
        assertEquals(0.14 * 0.6, AidPolicy.push(0.4), 1e-9);
        assertEquals(0.0, AidPolicy.push(0.5), 1e-9);
        assertEquals(0.0, AidPolicy.push(1.0), 1e-9);
        assertEquals(0.14, AidPolicy.push(-1.0), 1e-9);
    }

    @Test
    void whatItNeedsItselfIsNeverGivenAway() {
        for (int total = 0; total < 40; total++) {
            for (int given = 0; given <= 4; given++) {
                boolean spares = AidPolicy.sparesFood(total, given);
                assertEquals(given > 0 && total - given >= 12, spares, total + " - " + given);
            }
        }
    }

    @Test
    void careIsForThoseInNeedAndDear() {
        assertTrue(AidPolicy.playerNeedsCare(14, 1.0f, 0.20f));
        assertTrue(AidPolicy.playerNeedsCare(20, 0.59f, 0.20f));
        assertFalse(AidPolicy.playerNeedsCare(15, 0.60f, 0.90f));
        assertFalse(AidPolicy.playerNeedsCare(2, 0.1f, 0.19f));
        assertTrue(AidPolicy.villagerNeedsCare(0.69f, 0.15f));
        assertFalse(AidPolicy.villagerNeedsCare(0.70f, 0.90f));
        assertFalse(AidPolicy.villagerNeedsCare(0.10f, 0.14f));
        assertFalse(AidPolicy.inCareRange(1.9));
        assertTrue(AidPolicy.inCareRange(2.0));
        assertTrue(AidPolicy.inCareRange(6.0));
        assertFalse(AidPolicy.inCareRange(6.1));
    }
}
