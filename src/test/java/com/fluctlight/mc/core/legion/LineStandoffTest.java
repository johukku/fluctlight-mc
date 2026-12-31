package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LineStandoffTest {
    /** Lets a line walk until it stops, and says where. */
    private static double stopsAt(boolean presses, boolean walled, boolean shooters, int riders, double from) {
        double d = from;
        for (int i = 0; i < 100; i++) {
            double step = Math.min(2.4, d - LineStandoff.keep(presses, walled, shooters, riders, d));
            if (step <= 0.3) {
                return d;
            }
            d -= step;
        }
        throw new AssertionError("still walking at " + d);
    }

    @Test
    void blackIronGoesAllTheWayFromAnywhere() {
        for (double from = 3.0; from <= 60.0; from += 0.5) {
            for (int riders : new int[]{0, 5}) {
                for (boolean shooters : new boolean[]{true, false}) {
                    assertTrue(stopsAt(true, true, shooters, riders, from) <= LineStandoff.AT_ARMS + 0.31, "from " + from);
                }
            }
        }
    }

    @Test
    void whiteWaitsForItsRidersAndNoLonger() {
        for (double from = 14.0; from <= 60.0; from += 0.5) {
            double anchor = stopsAt(false, true, true, 3, from);
            assertTrue(anchor >= 9.0 && anchor <= 12.0, "waits at " + anchor + " from " + from);
            assertTrue(stopsAt(false, true, true, 0, from) <= LineStandoff.AT_ARMS + 0.31, "from " + from);
        }
        assertEquals(LineStandoff.AT_ARMS, LineStandoff.keep(false, true, true, 3, 7.5), "the enemy is there already");
        // Between the two it neither goes forward nor back
        assertTrue(LineStandoff.keep(false, true, true, 3, 9.5) >= 9.5);
    }

    @Test
    void onlyShootersWithoutAWallKeepTheirDistance() {
        for (boolean presses : new boolean[]{true, false}) {
            assertEquals(LineStandoff.SHOOTING_DISTANCE, LineStandoff.keep(presses, false, true, 0, 25.0));
            assertEquals(14.0, LineStandoff.keep(presses, false, true, 0, 14.0));
        }
    }

    /** What kept both armies where they were: neither side is ever content between bowshot and arm's length. */
    @Test
    void twoLinesWithoutHorsesAlwaysMeet() {
        for (double d = 4.5; d <= 40.0; d += 0.25) {
            assertTrue(d - LineStandoff.keep(true, true, true, 0, d) > 0.3 && d - LineStandoff.keep(false, true, true, 0, d) > 0.3, "content at " + d);
        }
    }

    @Test
    void aVolleyIsForThoseWhoAreStillAway() {
        assertFalse(LineStandoff.isWithinVolley(3.0));
        assertTrue(LineStandoff.isWithinVolley(10.0));
        assertFalse(LineStandoff.isWithinVolley(25.0));
        assertTrue(LineStandoff.HALTS_FOR < VolleyDrill.CYCLE / 2, "stands more than it walks");
    }

    @Test
    void theLeashOnlyEverGetsLonger() {
        assertEquals(0.8, LineStandoff.pressLeash(0.8, 1.8, false));
        assertEquals(1.8, LineStandoff.pressLeash(0.8, 1.8, true));
        assertEquals(2.5, LineStandoff.pressLeash(2.5, 1.8, true));
    }
}
