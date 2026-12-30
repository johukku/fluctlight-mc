package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.mind.TacticalMind;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class HordeTacticsTest {
    private static final double FULL = Math.PI * 2.0;

    private static double[] surround(double... bearings) {
        double[] slots = new double[bearings.length];
        HordeTactics.surround(bearings, bearings.length, slots);
        return slots;
    }

    private static double[] fan(double gap, double... bearings) {
        double[] slots = new double[bearings.length];
        HordeTactics.fan(bearings, bearings.length, gap, slots);
        return slots;
    }

    private static double[] gaps(double[] angles) {
        double[] sorted = Arrays.stream(angles).map(a -> ((a % FULL) + FULL) % FULL).sorted().toArray();
        double[] gaps = new double[sorted.length];
        for (int i = 0; i < sorted.length; i++) {
            gaps[i] = i + 1 < sorted.length ? sorted[i + 1] - sorted[i] : sorted[0] + FULL - sorted[i];
        }
        return gaps;
    }

    private static double off(double a, double b) {
        return Math.abs(TacticalMind.wrap(a - b));
    }

    @Test
    void aHordeSpreadsEvenlyFromWhereverItComes() {
        Random rng = new Random(7);
        for (int n = 1; n <= 16; n++) {
            for (int round = 0; round < 50; round++) {
                double[] from = rng.doubles(n, -Math.PI, Math.PI).toArray();
                for (double gap : gaps(surround(from))) {
                    assertEquals(FULL / n, gap, 1e-6, n + " of them");
                }
            }
        }
    }

    @Test
    void aLineOfWalkersOpensToBothSidesAlike() {
        double[] slots = surround(0.0, 0.0, 0.0);
        Arrays.sort(slots);
        assertEquals(-FULL / 3, slots[0], 1e-9);
        assertEquals(0.0, slots[1], 1e-9);
        assertEquals(FULL / 3, slots[2], 1e-9);
        // Also where the angle jumps from pi to -pi
        double[] behind = surround(Math.PI - 0.02, -Math.PI + 0.02, Math.PI);
        assertEquals(0.0, off(behind[2], Math.PI), 1e-9);
        assertTrue(TacticalMind.wrap(behind[0] - Math.PI) < 0.0 && TacticalMind.wrap(behind[1] - Math.PI) > 0.0, "they would cross");
    }

    @Test
    void whoIsAloneOrAlreadyInPlaceStaysThere() {
        assertEquals(1.2, surround(1.2)[0], 1e-9);
        double[] placed = {0.3, 0.3 + FULL / 4, 0.3 + FULL / 2, 0.3 - FULL / 4};
        double[] slots = surround(placed);
        for (int i = 0; i < placed.length; i++) {
            assertEquals(0.0, off(placed[i], slots[i]), 1e-9);
        }
    }

    @Test
    void nobodyWalksFartherThanHalfwayAround() {
        Random rng = new Random(11);
        for (int round = 0; round < 500; round++) {
            int n = 2 + rng.nextInt(10);
            double center = rng.nextDouble() * FULL;
            double[] from = new double[n];
            for (int i = 0; i < n; i++) {
                from[i] = TacticalMind.wrap(center + (rng.nextDouble() - 0.5) * 0.4);
            }
            double[] slots = surround(from);
            double[] sortedTurns = new double[n];
            for (int i = 0; i < n; i++) {
                sortedTurns[i] = TacticalMind.wrap(slots[i] - center);
                // Whoever is on the left goes around the left side
                for (int k = 0; k < i; k++) {
                    double before = TacticalMind.wrap(from[i] - from[k]);
                    assertEquals(before > 0.0, TacticalMind.wrap(slots[i] - center) > TacticalMind.wrap(slots[k] - center), "ways cross");
                }
            }
        }
    }

    @Test
    void shootersOnlyMakeAsMuchRoomAsTheyNeed() {
        double gap = Math.toRadians(25);
        double[] roomy = {-0.6, 0.1, 0.9};
        assertArrayEquals(roomy, fan(gap, roomy), 1e-9);
        double[] slots = fan(gap, 0.0, 0.01, 1.5);
        assertEquals(gap, slots[1] - slots[0], 1e-9);
        assertEquals(0.005, (slots[0] + slots[1]) / 2, 1e-9);
        assertEquals(1.5, slots[2], 1e-9, "had room already");
    }

    @Test
    void aFanNeverWrapsAroundTheTarget() {
        for (int n = 2; n <= 12; n++) {
            double[] slots = fan(Math.toRadians(40), new double[n]);
            double[] sorted = slots.clone();
            Arrays.sort(sorted);
            assertTrue(sorted[n - 1] - sorted[0] <= Math.toRadians(130.0) + 1e-9, n + " shooters");
            for (int i = 1; i < n; i++) {
                assertTrue(sorted[i] - sorted[i - 1] > Math.toRadians(11), "still in one line");
            }
        }
    }

    @Test
    void theWayInGoesAroundAndCloserUntilItArrives() {
        HerdTactics.Spot spot = new HerdTactics.Spot();
        for (double slot : new double[]{0.0, 1.0, -2.0, Math.PI}) {
            double x = 5 + 9;
            double z = -3;
            double last = 9.0;
            int legs = 0;
            while (true) {
                double own = TacticalMind.angleTo(5, -3, x, z);
                double d = Math.hypot(x - 5, z + 3);
                assertTrue(d <= last + 1e-9 && d >= HordeTactics.RING - 1e-9, "distance " + d + " after " + last);
                if (HordeTactics.onStation(own, slot) && d <= HordeTactics.RING + 0.1) {
                    break;
                }
                assertTrue(++legs < 12, "never arrives");
                HordeTactics.approach(5, -3, own, d, slot, HordeTactics.RING, spot);
                x = spot.x;
                z = spot.z;
                last = d;
            }
        }
    }

    @Test
    void aGreatHordeStandsInTwoRings() {
        for (int i = 0; i < 8; i++) {
            assertEquals(HordeTactics.RING, HordeTactics.radius(i, 8));
        }
        assertEquals(HordeTactics.RING, HordeTactics.radius(2, 12));
        assertTrue(HordeTactics.radius(3, 12) > HordeTactics.RING);
    }
}
