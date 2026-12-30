package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.mind.TacticalMind;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ArachnidTacticsTest {
    private final HerdTactics.Spot spot = new HerdTactics.Spot();

    private static boolean seen(double gaze, double bearing) {
        return ArachnidTactics.isSeen(Math.cos(gaze) * 3.0, Math.sin(gaze) * 3.0, 4, -2,
                4 + Math.cos(bearing) * 7.0, -2 + Math.sin(bearing) * 7.0);
    }

    @Test
    void theEyesOfThePreyCoverACone() {
        double edge = Math.acos(ArachnidTactics.GAZE);
        for (double gaze = -3.0; gaze <= 3.0; gaze += 0.5) {
            assertTrue(seen(gaze, gaze));
            assertTrue(seen(gaze, gaze + edge - 0.01));
            assertFalse(seen(gaze, gaze + edge + 0.01));
            assertFalse(seen(gaze, gaze - edge - 0.01));
            assertFalse(seen(gaze, gaze + Math.PI));
        }
        assertFalse(ArachnidTactics.isSeen(0, 0, 0, 0, 1, 0), "looks nowhere");
    }

    @Test
    void aSingleHunterComesInFromTheNearerSideOutOfSight() {
        for (double gaze = -3.0; gaze <= 3.0; gaze += 0.5) {
            for (double off : new double[]{-1.2, -0.3, 0.3, 1.2}) {
                double own = TacticalMind.wrap(gaze + off);
                int side = ArachnidTactics.side(gaze, own, 1);
                assertEquals(off > 0 ? 1 : -1, side);
                double wanted = ArachnidTactics.flank(gaze, own, side);
                assertFalse(seen(gaze, wanted));
                assertEquals(off > 0, TacticalMind.wrap(wanted - gaze) > 0);
            }
            assertEquals(-1, ArachnidTactics.side(gaze, gaze, -1));
            double behind = TacticalMind.wrap(gaze + 2.5);
            assertEquals(behind, ArachnidTactics.flank(gaze, behind, 1), 1e-9);
        }
    }

    @Test
    void twoFromTheFrontComeFromOppositeSides() {
        double[] slots = new double[2];
        ArachnidTactics.ambush(0.0, new double[]{0.1, -0.1}, 2, slots);
        assertTrue(slots[0] > 0.0 && slots[1] < 0.0, "their ways cross");
        assertEquals(-slots[0], slots[1], 1e-9);
        assertFalse(seen(0.0, slots[0]) || seen(0.0, slots[1]));
    }

    @Test
    void twoOnTheSameSideOfTheFaceStillPartWays() {
        double[] slots = new double[2];
        ArachnidTactics.ambush(0.0, new double[]{0.3, 0.5}, 2, slots);
        assertTrue(slots[0] < 0.0 && slots[1] > 0.0, "the one nearer to the other side goes there");
        // Halfway there each of them still wants the same
        double[] later = new double[2];
        ArachnidTactics.ambush(0.0, new double[]{-0.6, 1.3}, 2, later);
        assertArrayEquals(slots, later, 1e-9);
    }

    @Test
    void aSwarmStaysOutOfSightAndApart() {
        Random rng = new Random(3);
        for (int n = 1; n <= 8; n++) {
            for (int round = 0; round < 50; round++) {
                double gaze = rng.nextDouble() * 6.0 - 3.0;
                double[] slots = new double[n];
                ArachnidTactics.ambush(gaze, rng.doubles(n, -3.0, 3.0).toArray(), n, slots);
                for (int i = 0; i < n; i++) {
                    assertFalse(seen(gaze, slots[i]), "one of " + n + " is seen");
                    for (int k = 0; k < i; k++) {
                        assertTrue(Math.abs(TacticalMind.wrap(slots[i] - slots[k])) > 0.4, "on top of each other");
                    }
                }
            }
        }
    }

    @Test
    void whoIsOutOfSightNeverCrossesTheGazeAgain() {
        for (double from : new double[]{1.0, 1.6, 2.4, -1.0, -2.0}) {
            for (double wanted : new double[]{1.2, -1.2, 2.0, -2.0, Math.PI}) {
                double x = 4 + Math.cos(from) * 6;
                double z = -2 + Math.sin(from) * 6;
                for (int legs = 0; legs < 12; legs++) {
                    double own = TacticalMind.angleTo(4, -2, x, z);
                    assertFalse(seen(0.0, own), "from " + from + " to " + wanted);
                    if (ArachnidTactics.onStation(own, wanted)) {
                        break;
                    }
                    assertTrue(legs < 11, "never arrives");
                    ArachnidTactics.circle(4, -2, 0.0, own, wanted, 5.0, spot);
                    assertEquals(5.0, Math.hypot(spot.x - 4, spot.z + 2), 1e-9);
                    x = spot.x;
                    z = spot.z;
                }
            }
        }
    }
}
