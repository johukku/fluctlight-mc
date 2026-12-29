package com.fluctlight.mc.core.mind;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThrowLaneTest {
    private static boolean blocked(double x, double low, double high, double z) {
        return ThrowLane.isBlockedBy(0, 1.6, 0, 10, 1.0, 0, x, low, high, z, 0.95);
    }

    @Test
    void theFartherTheHigher() {
        assertEquals(0.0, ThrowLane.apex(0.0));
        assertTrue(ThrowLane.apex(10) > ThrowLane.apex(6));
        assertTrue(ThrowLane.apex(10) < 1.0, "a throw, not a mortar");
    }

    @Test
    void whoeverStandsInBetweenIsInTheWay() {
        assertTrue(blocked(5, 0, 1.95, 0));
        assertTrue(blocked(5, 0, 1.95, 0.9));
        assertFalse(blocked(5, 0, 1.95, 1.0));
        assertFalse(blocked(-1, 0, 1.95, 0), "behind the thrower");
        assertFalse(blocked(11, 0, 1.95, 0), "behind the target");
    }

    @Test
    void someoneAboveTheLineIsHitByTheArc() {
        double line = 1.3;
        double feet = line + 0.6 + 0.2; // out of the straight line's reach, not out of the arc's
        assertFalse(FireLane.isBlockedBy(0, 1.6, 0, 10, 1.0, 0, 5, feet, feet + 2, 0, 0.95));
        assertTrue(blocked(5, feet, feet + 2, 0));
        assertFalse(blocked(5, feet + 1.0, feet + 3, 0));
    }

    @Test
    void throwerAndTargetAtTheSameSpotBlockNothing() {
        assertFalse(ThrowLane.isBlockedBy(0, 1, 0, 0, 1, 0, 0, 0, 2, 0, 0.95));
    }
}
