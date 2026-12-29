package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.social.SoulSurge.Cause;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SoulSurgeTest {
    private static final long NOW = 5000L;

    private static boolean dear(float lambda, int stigma, float deficit, boolean hurt) {
        return new SoulSurge().ignite(Cause.DEAR_ONE_IN_DANGER, lambda, stigma, deficit, hurt, NOW);
    }

    @Test
    void nothingBurnsBeforeItBegins() {
        assertFalse(new SoulSurge().isBurning(0L));
        assertFalse(new SoulSurge().isBurning(NOW));
    }

    @Test
    void itTakesADeepBondOrAHardenedHeart() {
        assertTrue(dear(0.55f, 0, 0.0f, true));
        assertFalse(dear(0.54f, 0, 1.0f, true));
        assertTrue(dear(0.31f, 1, 0.0f, true));
    }

    @Test
    void aHardenedHeartAloneMakesNobodyDear() {
        assertFalse(dear(0.30f, 3, 1.0f, true));
        assertFalse(dear(-0.8f, 3, 1.0f, true));
    }

    @Test
    void theDangerMustBeAcute() {
        assertFalse(dear(0.9f, 2, 0.54f, false));
        assertTrue(dear(0.9f, 0, 0.55f, false));
        assertTrue(dear(0.9f, 0, 0.0f, true));
    }

    @Test
    void vowsAndStandsAreEarnedToo() {
        for (Cause cause : new Cause[]{Cause.AVENGING, Cause.HEROIC_STAND}) {
            assertFalse(new SoulSurge().ignite(cause, 0.5f, 0, 1.0f, true, NOW), cause.name());
            assertTrue(new SoulSurge().ignite(cause, 0.55f, 0, 0.0f, false, NOW), cause.name());
            assertTrue(new SoulSurge().ignite(cause, 0.0f, 1, 0.0f, false, NOW), cause.name());
        }
    }

    @Test
    void itIsShortAndRare() {
        SoulSurge s = new SoulSurge();
        assertTrue(s.ignite(Cause.HEROIC_STAND, 0.8f, 0, 0, false, NOW));
        assertEquals(NOW + 80, s.until());
        assertTrue(s.isBurning(NOW));
        assertTrue(s.isBurning(NOW + 79));
        assertFalse(s.isBurning(NOW + 80));
        for (long t = NOW; t < NOW + 1200; t++) {
            assertFalse(s.ignite(Cause.AVENGING, 1.0f, 3, 1.0f, true, t));
        }
        assertEquals(NOW + 80, s.until(), "asking again does not prolong it");
        assertTrue(s.ignite(Cause.AVENGING, 1.0f, 3, 1.0f, true, NOW + 1200));
    }

    @Test
    void aRefusalCostsNothing() {
        SoulSurge s = new SoulSurge();
        assertFalse(s.ignite(Cause.HEROIC_STAND, 0.1f, 0, 0, false, NOW));
        assertTrue(s.ignite(Cause.HEROIC_STAND, 0.6f, 0, 0, false, NOW));
    }
}
