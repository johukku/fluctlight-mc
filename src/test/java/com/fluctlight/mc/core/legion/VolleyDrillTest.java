package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VolleyDrillTest {
    @Test
    void theRanksShootSixTicksApart() {
        long first = VolleyDrill.shotAt(0);
        assertEquals(first + 6L, VolleyDrill.shotAt(1));
        assertEquals(first + 12L, VolleyDrill.shotAt(2));
    }

    @Test
    void everyShotLeavesWhileTheWallIsOpen() {
        for (int soldier = 0; soldier < 12; soldier++) {
            assertTrue(VolleyDrill.isOpen(VolleyDrill.shotAt(VolleyDrill.rankOf(soldier))), "soldier " + soldier);
        }
        assertTrue(VolleyDrill.shotAt(0) - VolleyDrill.OPENS_AT >= 4L, "the shields need time to step apart");
    }

    @Test
    void theWallOpensOnceAndClosesAgain() {
        int opened = 0;
        for (long age = 0L; age < VolleyDrill.CYCLE; age++) {
            if (VolleyDrill.isOpen(age) && !VolleyDrill.isOpen(age - 1L)) {
                opened++;
            }
        }
        assertEquals(1, opened);
        assertFalse(VolleyDrill.isOpen(VolleyDrill.OPENS_AT - 1L));
        assertFalse(VolleyDrill.isOpen(VolleyDrill.CLOSES_AT));
        assertFalse(VolleyDrill.isOpen(VolleyDrill.CYCLE));
    }

    @Test
    void theNextKnockComesAfterTheWallIsClosed() {
        assertFalse(VolleyDrill.isOver(0L));
        assertFalse(VolleyDrill.isOver(VolleyDrill.CLOSES_AT));
        assertFalse(VolleyDrill.isOver(VolleyDrill.CYCLE - 1L));
        assertTrue(VolleyDrill.isOver(VolleyDrill.CYCLE));
        assertTrue(VolleyDrill.isOver(-1L), "a drill that has not begun");
    }

    @Test
    void anyNumberFindsARank() {
        for (int ordinal = -7; ordinal < 20; ordinal++) {
            int rank = VolleyDrill.rankOf(ordinal);
            assertTrue(rank >= 0 && rank < VolleyDrill.RANKS);
            assertEquals((rank + 1) % VolleyDrill.RANKS, VolleyDrill.rankOf(ordinal + 1));
        }
    }
}
