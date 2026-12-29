package com.fluctlight.mc.core.social;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HerdTacticsTest {
    private final HerdTactics.Spot spot = new HerdTactics.Spot();

    @Test
    void theGuardianStandsBetweenTheYoungOneAndTheDanger() {
        for (int deg = 0; deg < 360; deg += 15) {
            double ux = Math.cos(Math.toRadians(deg));
            double uz = Math.sin(Math.toRadians(deg));
            for (double d : new double[]{0.5, 2.0, 8.0}) {
                HerdTactics.guardPost(3, -4, 3 + ux * d, -4 + uz * d, false, 0, 0, 0, 0, spot);
                double along = (spot.x - 3) * ux + (spot.z + 4) * uz;
                assertEquals(Math.min(HerdTactics.POST, d / 2), along, 1e-9);
                assertEquals(along, Math.hypot(spot.x - 3, spot.z + 4), 1e-9, "right on the line");
            }
        }
    }

    @Test
    void theGuardianNeverBlocksTheWayOut() {
        for (int exit = 0; exit < 360; exit += 15) {
            double ex = Math.cos(Math.toRadians(exit));
            double ez = Math.sin(Math.toRadians(exit));
            for (int deg = 0; deg < 360; deg += 5) {
                double ux = Math.cos(Math.toRadians(deg));
                double uz = Math.sin(Math.toRadians(deg));
                for (double own : new double[]{-3.0, 3.0}) {
                    HerdTactics.guardPost(3, -4, 3 + ux * 6, -4 + uz * 6, true, 3 + ex * 10, -4 + ez * 10,
                            3 - ez * own, -4 + ex * own, spot);
                    double px = spot.x - 3;
                    double pz = spot.z + 4;
                    double along = px * ex + pz * ez;
                    double across = pz * ex - px * ez;
                    assertTrue(along <= 1e-9 || Math.abs(across) >= HerdTactics.CORRIDOR - 1e-9, "exit " + exit + " danger " + deg);
                    assertTrue(px * ux + pz * uz > 0.0, "still on the side of the danger");
                }
            }
        }
    }

    @Test
    void aSidestepGoesToTheSideOnWhichTheGuardianAlreadyIs() {
        HerdTactics.guardPost(0, 0, 6, 0, true, 10, 0, 2, 3, spot);
        assertEquals(HerdTactics.CORRIDOR, spot.z, 1e-9);
        HerdTactics.guardPost(0, 0, 6, 0, true, 10, 0, 2, -3, spot);
        assertEquals(-HerdTactics.CORRIDOR, spot.z, 1e-9);
    }

    @Test
    void awayIsStraightAwayEvenFromOnTopOfTheDanger() {
        HerdTactics.away(3, 4, 0, 0, 10, spot);
        assertEquals(9.0, spot.x, 1e-9);
        assertEquals(12.0, spot.z, 1e-9);
        HerdTactics.away(3, 4, 3, 4, 10, spot);
        assertEquals(10.0, Math.hypot(spot.x - 3, spot.z - 4), 1e-9);
    }
}
