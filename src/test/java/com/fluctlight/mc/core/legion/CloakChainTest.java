package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CloakChainTest {
    private static final double GALLOP = CavalryCharge.TOP_SPEED;
    private static final int HEM = CloakChain.SEGMENTS - 1;

    /** Degrees against the back, down to and including this length. */
    private static double lifted(CloakChain cloak, int segment, float partialTick) {
        double sum = 0.0;
        for (int i = 0; i <= segment; i++) {
            sum += Math.toDegrees(cloak.pitch(i, partialTick));
        }
        return sum;
    }

    private static double swung(CloakChain cloak, int segment) {
        double sum = 0.0;
        for (int i = 0; i <= segment; i++) {
            sum += Math.toDegrees(cloak.roll(i, 1.0f));
        }
        return sum;
    }

    private static CloakChain after(int ticks, double forward, double sideways, double vertical, double yawRate, double wind) {
        CloakChain cloak = new CloakChain();
        for (int i = 0; i < ticks; i++) {
            cloak.step(forward, sideways, vertical, yawRate, wind);
        }
        return cloak;
    }

    @Test
    void atRestItHangsAndOnlyTheWindBreathesInIt() {
        CloakChain still = after(100, 0.0, 0.0, 0.0, 0.0, 0.0);
        for (int i = 0; i <= HEM; i++) {
            assertEquals(2.0, lifted(still, i, 1.0f), 1.5);
            assertEquals(0.0, swung(still, i), 1e-6);
        }
        double least = 90.0;
        double most = -90.0;
        CloakChain cloak = after(100, 0.0, 0.0, 0.0, 0.0, 0.3);
        for (int t = 0; t < 100; t++) {
            cloak.step(0.0, 0.0, 0.0, 0.0, 0.3);
            least = Math.min(least, lifted(cloak, HEM, 1.0f));
            most = Math.max(most, lifted(cloak, HEM, 1.0f));
        }
        assertTrue(most - least > 0.2 && most - least < 3.0, "breathes by " + (most - least));
        assertTrue(most < 8.0);
    }

    @Test
    void atAGallopItStreamsAlmostLevel() {
        CloakChain cloak = after(100, GALLOP, 0.0, 0.0, 0.0, 0.0);
        double[] mean = new double[CloakChain.SEGMENTS];
        for (int t = 0; t < 200; t++) {
            cloak.step(GALLOP, 0.0, 0.0, 0.0, 0.0);
            double hem = lifted(cloak, HEM, 1.0f);
            assertTrue(hem > 65.0 && hem < 80.0, "hem at " + hem);
            for (int i = 0; i <= HEM; i++) {
                mean[i] += Math.toDegrees(cloak.pitch(i, 1.0f)) / 200.0;
            }
        }
        assertTrue(mean[0] > mean[1] && mean[1] > mean[2] && mean[2] > mean[3]);
        assertTrue(mean[0] + mean[1] > 50.0, "most of it near the collar");
        assertTrue(mean[HEM] < 0.0, "the hem bends back down");
    }

    @Test
    void afterAStopItLagsABeatFallsAndSwingsOut() {
        CloakChain cloak = after(200, GALLOP, 0.0, 0.0, 0.0, 0.0);
        int[] fell = new int[CloakChain.SEGMENTS];
        int[] rose = new int[CloakChain.SEGMENTS];
        double[] rebound = new double[CloakChain.SEGMENTS];
        for (int t = 0; t < 120; t++) {
            cloak.step(0.0, 0.0, 0.0, 0.0, 0.0);
            if (t == 2) {
                assertTrue(lifted(cloak, HEM, 1.0f) > 60.0, "the hem has not heard of it yet");
            }
            for (int i = 0; i <= HEM; i++) {
                double at = lifted(cloak, i, 1.0f);
                assertTrue(at >= CloakChain.INTO_BACK - 1e-3, "in the back at " + at);
                if (fell[i] == 0 && at < 0.0) {
                    fell[i] = t;
                } else if (fell[i] > 0 && at > rebound[i]) {
                    rebound[i] = at;
                    rose[i] = t;
                }
            }
        }
        for (int i = 1; i <= HEM; i++) {
            assertTrue(fell[i] > fell[i - 1], "reaches the back from the collar downward");
            assertTrue(rose[i] > rose[i - 1], "and the ripple runs the same way");
        }
        assertTrue(rebound[HEM] > 5.0 && rebound[HEM] < 15.0, "a soft swing at the hem: " + rebound[HEM]);
        assertEquals(3.0, lifted(cloak, HEM, 1.0f), 0.3);
    }

    @Test
    void sidewaysTurningAndWindSwingTheHemMoreThanTheCollar() {
        CloakChain[] cloaks = {
                after(100, 0.0, 0.2, 0.0, 0.0, 0.0), after(100, 0.0, 0.0, 0.0, 8.0, 0.0), after(100, 0.0, 0.0, 0.0, 0.0, 1.0)};
        CloakChain[] mirrored = {
                after(100, 0.0, -0.2, 0.0, 0.0, 0.0), after(100, 0.0, 0.0, 0.0, -8.0, 0.0), after(100, 0.0, 0.0, 0.0, 0.0, -1.0)};
        for (int k = 0; k < cloaks.length; k++) {
            assertTrue(swung(cloaks[k], HEM) > 5.0);
            for (int i = 1; i <= HEM; i++) {
                assertTrue(swung(cloaks[k], i) > swung(cloaks[k], i - 1));
                assertEquals(-swung(cloaks[k], i), swung(mirrored[k], i), 1e-3);
            }
        }
    }

    @Test
    void fallingLiftsIt() {
        assertTrue(lifted(after(60, 0.0, 0.0, -1.0, 0.0, 0.0), HEM, 1.0f) > 45.0);
        assertTrue(lifted(after(60, 0.0, 0.0, 0.4, 0.0, 0.0), HEM, 1.0f) < 10.0);
    }

    @Test
    void ridingBackwardsDoesNotPushItIntoTheBack() {
        CloakChain cloak = new CloakChain();
        for (int t = 0; t < 200; t++) {
            cloak.step(-3.0, 0.0, 0.0, 0.0, 1.0);
            for (int i = 0; i <= HEM; i++) {
                assertTrue(lifted(cloak, i, 1.0f) >= CloakChain.INTO_BACK - 1e-3);
            }
        }
    }

    @Test
    void nothingThatComesInCanBreakIt() {
        double[] wild = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.MAX_VALUE, -Double.MAX_VALUE,
                Double.MIN_VALUE, 0.0, 1.0, -1.0, 50.0, -50.0};
        Random random = new Random(3L);
        CloakChain cloak = new CloakChain();
        for (int t = 0; t < 20_000; t++) {
            cloak.step(wild[random.nextInt(wild.length)], wild[random.nextInt(wild.length)], wild[random.nextInt(wild.length)],
                    wild[random.nextInt(wild.length)], wild[random.nextInt(wild.length)]);
            for (int i = 0; i <= HEM; i++) {
                double at = lifted(cloak, i, random.nextFloat());
                assertTrue(at >= CloakChain.INTO_BACK - 1e-3 && at <= CloakChain.HIGHEST + 1e-3, "lifted by " + at);
                assertTrue(Math.abs(swung(cloak, i)) <= 60.01);
            }
        }
        for (int t = 0; t < 200; t++) {
            cloak.step(0.0, 0.0, 0.0, 0.0, 0.0);
        }
        assertEquals(3.0, lifted(cloak, HEM, 1.0f), 0.1, "comes to rest whatever has been");
    }

    @Test
    void whatIsNotANumberCountsAsZero() {
        CloakChain broken = after(50, GALLOP, 0.0, 0.0, 0.0, 0.0);
        CloakChain sound = after(50, GALLOP, 0.0, 0.0, 0.0, 0.0);
        for (int t = 0; t < 10; t++) {
            broken.step(Double.NaN, Double.NaN, Double.POSITIVE_INFINITY, Double.NaN, Double.NEGATIVE_INFINITY);
            sound.step(0.0, 0.0, 0.0, 0.0, 0.0);
        }
        for (int i = 0; i <= HEM; i++) {
            assertEquals(sound.pitch(i, 1.0f), broken.pitch(i, 1.0f));
            assertEquals(sound.roll(i, 1.0f), broken.roll(i, 1.0f));
        }
    }

    @Test
    void betweenTwoTicksItIsBetweenTheTwo() {
        CloakChain cloak = after(6, GALLOP, 0.3, 0.0, 0.0, 0.0);
        float[] before = new float[CloakChain.SEGMENTS];
        for (int i = 0; i <= HEM; i++) {
            before[i] = cloak.pitch(i, 1.0f);
        }
        cloak.step(GALLOP, 0.3, 0.0, 0.0, 0.0);
        for (int i = 0; i <= HEM; i++) {
            assertEquals(before[i], cloak.pitch(i, 0.0f), 1e-6f);
            assertEquals((before[i] + cloak.pitch(i, 1.0f)) / 2.0f, cloak.pitch(i, 0.5f), 1e-6f);
            assertEquals(before[i], cloak.pitch(i, Float.NaN), 1e-6f);
        }
    }

    @Test
    void settlingForgetsTheRide() {
        CloakChain cloak = after(50, GALLOP, 0.4, -1.0, 10.0, 1.0);
        cloak.settle();
        CloakChain fresh = new CloakChain();
        for (int t = 0; t < 5; t++) {
            for (int i = 0; i <= HEM; i++) {
                assertEquals(fresh.pitch(i, 0.3f), cloak.pitch(i, 0.3f));
                assertEquals(fresh.roll(i, 0.3f), cloak.roll(i, 0.3f));
            }
            cloak.step(0.1, 0.0, 0.0, 0.0, 0.2);
            fresh.step(0.1, 0.0, 0.0, 0.0, 0.2);
        }
    }
}
