package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.social.SchoolTactics.Flock;
import com.fluctlight.mc.core.social.SchoolTactics.Vec;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SchoolTacticsTest {
    private final Vec out = new Vec();

    @Test
    void aSchoolTurnsWithItsNeighborsButNotAllAtOnce() {
        Flock flock = new Flock();
        flock.begin(0.0, 0.0, 0.0);
        flock.add(2.0, 0.0, 0.0, 0.0, 0.0, 0.2);
        flock.add(-2.0, 0.0, 0.0, 0.0, 0.0, 0.2);
        flock.steer(1.0, out);
        assertTrue(out.z > 0.9, "along with them");
        assertEquals(0.0, out.x, 1e-9);

        Set<Integer> lags = new HashSet<>();
        Random rng = new Random(7L);
        for (int i = 0; i < 200; i++) {
            int lag = SchoolTactics.lag(rng.nextLong());
            assertTrue(lag >= SchoolTactics.FIRST_START && lag <= SchoolTactics.LAST_START);
            lags.add(lag);
        }
        assertEquals(6, lags.size());
    }

    @Test
    void whoStrayedComesBackAndWhoIsTooCloseMakesRoom() {
        Flock flock = new Flock();
        flock.begin(0.0, 0.0, 0.0);
        flock.add(6.0, 3.0, 0.0, 0.0, 0.0, 0.0);
        flock.steer(1.0, out);
        assertTrue(out.x > 0.3 && out.y > 0.1);
        double usual = out.length();
        flock.steer(1.6, out);
        assertTrue(out.length() > usual, "after a fright more than ever");

        flock.begin(0.0, 0.0, 0.0);
        flock.add(0.3, 0.0, 0.0, 0.0, 0.0, 0.0);
        flock.steer(1.0, out);
        assertTrue(out.x < 0.0);
    }

    @Test
    void aloneThereIsNobodyToFollowAndNothingIsEverFasterThanItself() {
        Flock flock = new Flock();
        flock.begin(1.0, 2.0, 3.0);
        assertEquals(0.0, flock.steer(1.0, out).length());
        Random rng = new Random(3L);
        for (int i = 0; i < 200; i++) {
            flock.begin(0.0, 0.0, 0.0);
            for (int k = 0; k < 8; k++) {
                flock.add(rng.nextGaussian() * 4.0, rng.nextGaussian(), rng.nextGaussian() * 4.0, rng.nextGaussian(), rng.nextGaussian(), rng.nextGaussian());
            }
            double len = flock.steer(1.6, out).length();
            assertTrue(Double.isFinite(len) && len <= 1.0 + 1e-9);
        }
    }

    @Test
    void aFrightRunsThroughThemFromNearToFar() {
        double near = 0.0;
        double far = 0.0;
        Random rng = new Random(11L);
        for (int i = 0; i < 300; i++) {
            long seed = rng.nextLong();
            int close = SchoolTactics.startDelay(seed, i, 1.0, 10.0);
            int away = SchoolTactics.startDelay(seed, i, 10.0, 10.0);
            assertTrue(close >= 3 && away <= 8 && close <= away);
            near += close;
            far += away;
        }
        assertTrue(far / 300 - near / 300 > 2.0);
    }

    @Test
    void theyScatterAwayFromItAndApartFromEachOther() {
        Set<Long> ways = new HashSet<>();
        Random rng = new Random(5L);
        for (int i = 0; i < 100; i++) {
            SchoolTactics.scatter(2.0, 0.0, 0.0, 0.0, 0.0, 0.0, rng.nextLong(), 9L, out);
            assertEquals(1.0, out.length(), 1e-9);
            assertTrue(out.x > 0.4, "never toward it");
            ways.add(Math.round(Math.toDegrees(Math.atan2(out.z, out.x)) / 10.0));
        }
        assertTrue(ways.size() >= 8);
        SchoolTactics.scatter(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 42L, 1L, out);
        assertEquals(1.0, out.length(), 1e-9, "also with it right on top");
    }

    @Test
    void whoIsBlockedTriesTheNearestWayAsideFirstAndBackLast() {
        assertEquals(0.0, SchoolTactics.aside(0));
        for (int i = 1; i < SchoolTactics.waysAside(); i++) {
            assertTrue(Math.abs(SchoolTactics.aside(i)) >= Math.abs(SchoolTactics.aside(i - 1)));
        }
        Vec turned = SchoolTactics.turned(new Vec().set(1.0, 0.3, 0.0), Math.PI / 2.0, out);
        assertEquals(1.0, turned.z, 1e-9);
        assertEquals(0.3, turned.y, 1e-9);
    }

    @Test
    void noTwoDiveAtTheSameTime() {
        long[] taken = new long[6];
        for (int i = 0; i < taken.length; i++) {
            taken[i] = SchoolTactics.takeTurn(100L + i % 2, taken, i, 30L);
        }
        for (int i = 0; i < taken.length; i++) {
            assertTrue(taken[i] >= 100L);
            for (int k = 0; k < i; k++) {
                assertTrue(Math.abs(taken[i] - taken[k]) >= 30L);
            }
        }
        assertEquals(500L, SchoolTactics.takeTurn(500L, taken, taken.length, 30L), "whoever is alone dives when it likes");
    }

    @Test
    void whoLagsBehindOnTheRingCutsTheCornerAndAllGoTheSameWay() {
        double onTime = SchoolTactics.circle(1.0, 1.0, 12.0, out).length();
        assertEquals(12.0, onTime, 1e-9);
        assertTrue(Math.atan2(out.z, out.x) > 1.0);
        double late = SchoolTactics.circle(1.0, 1.8, 12.0, out).length();
        assertTrue(Math.atan2(out.z, out.x) > 1.0);
        double early = SchoolTactics.circle(1.0, 0.2, 12.0, out).length();
        assertTrue(Math.atan2(out.z, out.x) > 1.0);
        assertTrue(late < onTime && early > onTime);
        assertTrue(late > 5.0, "never right above");
    }
}
