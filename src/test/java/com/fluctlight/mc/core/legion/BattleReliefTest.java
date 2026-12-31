package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleReliefTest {
    @Test
    void nothingChangesForASkirmish() {
        for (int n = 0; n <= 60; n++) {
            assertEquals(64, BattleRelief.relieved(64, n, 5.0, 320));
            assertFalse(BattleRelief.isGreatBattle(n));
        }
        assertTrue(BattleRelief.isGreatBattle(61));
    }

    @Test
    void growsEvenlyAndStopsAtTheCeiling() {
        int before = 64;
        for (int n = 61; n <= 2000; n++) {
            int now = BattleRelief.relieved(64, n, 5.0, 320);
            assertTrue(now >= before && now - before <= 2, "a leap at " + n);
            assertTrue(now <= 320);
            before = now;
        }
        assertEquals(128, BattleRelief.relieved(64, 120, 5.0, 320));
        assertEquals(320, BattleRelief.relieved(64, 600, 5.0, 320));
    }

    @Test
    void neverExceedsTheCeilingNorTakesAnythingAway() {
        assertEquals(320, BattleRelief.relieved(128, 600, 5.0, 320));
        assertEquals(500, BattleRelief.relieved(500, 600, 5.0, 320), "a budget larger than the ceiling stays");
        assertEquals(500, BattleRelief.relieved(500, 0, 5.0, 320));
        assertEquals(1.0, BattleRelief.scale(-5, 5.0));
    }

    /** The share of a single soldier falls, but in the largest battle meant to run it is still a real one. */
    @Test
    void sixHundredShareMoreThanSixtyDid() {
        assertTrue(BattleRelief.relieved(24, 600, 5.0, 320) >= 120);
        assertTrue(BattleRelief.relieved(6, 600, 5.0, 30) == 30);
    }
}
