package com.fluctlight.mc.core.atmos;

import com.fluctlight.mc.core.arch.ArchAudit;
import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GorgeWeatherTest {
    @Test
    void theAirTurnsSlowlyAndOnlyOnce() {
        assertEquals(-1.0, GorgeWeather.side(-384.0));
        assertEquals(0.0, GorgeWeather.side(0.0), 1.0e-9);
        assertEquals(1.0, GorgeWeather.side(384.0));
        for (double x = -400.0; x < 400.0; x++) {
            double step = GorgeWeather.side(x + 1.0) - GorgeWeather.side(x);
            assertTrue(step >= 0.0 && step <= 0.0101, "at " + x);
        }
    }

    @Test
    void thereAreSevenBands() {
        assertEquals(0, GorgeWeather.band(-96.5));
        assertEquals(1, GorgeWeather.band(-96.0));
        assertEquals(3, GorgeWeather.band(0.0));
        assertEquals(6, GorgeWeather.band(96.0));
    }

    @Test
    void atTwelveChunksTheWallTowerIsClearAndTheGateIsNot() {
        float far = 192.0f;
        assertEquals(130.56f, GorgeWeather.hazeFrom(far, -1.0), 0.01f);
        assertEquals(105.6f, GorgeWeather.hazeFrom(far, 1.0), 0.01f);
        // Somebody who can see three times as far has air before the mountains all the same
        assertEquals(150.0f, GorgeWeather.hazeFrom(600.0f, -1.0), 0.01f);
        assertEquals(110.0f, GorgeWeather.hazeFrom(600.0f, 1.0), 0.01f);
        for (double side = -1.0; side <= 1.0; side += 0.1) {
            assertTrue(GorgeWeather.hazeFrom(far, side) > 96.0f);
        }
    }

    @Test
    void theHazeHasNoJumpInTheWholeDay() {
        float[] before = new float[3];
        float[] now = new float[3];
        for (double side : new double[]{-1.0, 0.0, 1.0}) {
            GorgeWeather.hazeTint(-1L, side, before);
            for (long t = 0; t <= GorgeWeather.DAY; t++) {
                GorgeWeather.hazeTint(t, side, now);
                for (int c = 0; c < 3; c++) {
                    assertEquals(before[c], now[c], 0.001f, "at " + t);
                    before[c] = now[c];
                }
            }
        }
        GorgeWeather.hazeTint(6_000L, -1.0, now);
        assertArrayEquals(new float[]{1.0f, 1.0f, 1.0f}, now, 1.0e-6f);
    }

    @Test
    void lampsAreWarmAndNightsAreCold() {
        float[] c = new float[3];
        GorgeWeather.light(15, 0.0f, -1.0, 1.0f, c);
        assertTrue(c[0] > 1.0f && c[2] < 1.0f);
        GorgeWeather.light(0, 0.0f, -1.0, 1.0f, c);
        assertTrue(c[0] < 1.0f && c[2] > 1.0f);
        float white = c[2];
        GorgeWeather.light(0, 0.0f, 1.0, 1.0f, c);
        assertTrue(c[2] < white, "the black night is less blue");
        GorgeWeather.light(0, 1.0f, 0.0, 1.0f, c);
        assertArrayEquals(new float[]{1.0f, 1.0f, 1.0f}, c, 1.0e-6f);
        GorgeWeather.light(9, 0.3f, 0.0, 0.0f, c);
        assertArrayEquals(new float[]{1.0f, 1.0f, 1.0f}, c, 1.0e-6f);
    }

    @Test
    void theEveningIsGoldInTheWestAndRedInTheEast() {
        float[] west = new float[4];
        float[] east = new float[4];
        assertFalse(GorgeWeather.dusk(0.6f, 0.0, west));
        assertTrue(GorgeWeather.dusk(0.0f, -1.0, west));
        assertTrue(GorgeWeather.dusk(0.0f, 1.0, east));
        assertTrue(west[1] > east[1] + 0.2f);
        assertEquals(1.0f, west[3], 1.0e-3f);
        assertTrue(GorgeWeather.dusk(-0.5f, 0.0, west) && west[3] < 0.01f);
    }

    @Test
    void aStreetWakesUpInAMinuteAndAHalf() {
        int early = Integer.MAX_VALUE;
        int last = 0;
        int[] quarter = new int[4];
        for (int x = 0; x < 400; x++) {
            int late = DuskHours.late(-300 + x, 148, -310 + x % 7);
            assertTrue(late >= 0 && late < DuskHours.SPAN);
            early = Math.min(early, late);
            last = Math.max(last, late);
            quarter[late * 4 / DuskHours.SPAN]++;
        }
        assertTrue(early < 100 && last > DuskHours.SPAN - 100);
        for (int q : quarter) {
            assertTrue(q > 60, "not all at once");
        }
        assertEquals(0.0f, DuskHours.glow(6_000L, 0));
        assertEquals(1.0f, DuskHours.glow(18_000L, DuskHours.SPAN - 1));
        assertEquals(0.0f, DuskHours.glow(23_900L, 0));
        assertEquals(0.5f, DuskHours.glow(24_000L * 5 + DuskHours.FIRST + 12, 0), 0.01f);
    }

    @Test
    void theEmptyHouseHasOneShortLightInSomeNights() {
        int nights = 0;
        for (long night = 0; night < 90; night++) {
            int lit = 0;
            for (long t = 0; t < GorgeWeather.DAY; t += 20) {
                lit += DuskHours.secret(night * GorgeWeather.DAY + t) > 0.0f ? 1 : 0;
            }
            assertTrue(lit <= 25);
            nights += lit > 0 ? 1 : 0;
        }
        assertTrue(nights > 15 && nights < 50, nights + " of 90");
    }

    @Test
    void theInnIsLitFirst() {
        List<LitWindow> all = LitWindow.of(List.of(new Fixture(FixtureKind.PANE, 24, 2, 14, ArchBlueprint.Side.NORTH), new Fixture(FixtureKind.PANE, -44, 2, -34, ArchBlueprint.Side.EAST),
                        new Fixture(FixtureKind.TABLE, 24, 1, 14, ArchBlueprint.Side.NORTH)),
                List.of(new ArchAudit.House("inn", new Box(15, 0, 4, 32, 13, 24), 24), new ArchAudit.House("empty house", new Box(-49, 0, -39, -38, 8, -28), 16)),
                Set.of("inn"), "empty house", -288, 144, -300);
        assertEquals(2, all.size());
        assertEquals(-264, all.get(0).x());
        assertTrue(all.get(0).alongX() && all.get(0).late() < DuskHours.SPAN / 12);
        assertFalse(all.get(1).alongX());
        assertEquals(LitWindow.SECRET, all.get(1).late());
    }

    @Test
    void theRealVillageHasWindowsOfAllThreeKinds() {
        List<LitWindow> all = Landmarks.windows();
        assertTrue(all.size() > 200 && all.size() <= 2_000, all.size() + " windows");
        assertTrue(all.stream().anyMatch(w -> w.late() == LitWindow.SECRET), "the empty house");
        assertTrue(all.stream().filter(w -> w.late() >= 0 && w.late() < DuskHours.SPAN / 12).count() > 40, "inn, smithy and hall");
        assertTrue(all.stream().anyMatch(w -> w.late() > DuskHours.SPAN - 200));
    }

    @Test
    void soundTakesItsTime() {
        assertEquals(0, FarEchoes.delay(4.0));
        assertEquals(12, FarEchoes.delay(200.0));
    }

    @Test
    void nineStrokesOfTheBellInADay() {
        int strokes = 0;
        for (long t = 0; t < GorgeWeather.DAY; t++) {
            strokes += FarEchoes.untilBell(t) == 0 ? 1 : 0;
        }
        assertEquals(9, strokes);
        assertEquals(1, FarEchoes.untilBell(5_999L));
        assertEquals(FarEchoes.STROKE, FarEchoes.untilBell(6_001L) + 1);
        assertEquals(100 + GorgeWeather.DAY - 12_097, FarEchoes.untilBell(12_097L));
    }

    @Test
    void hammersKeepTheirPaceWhateverOneAsks() {
        assertEquals(0L, FarEchoes.nextHammer(0L));
        assertEquals(60L, FarEchoes.nextHammer(1L));
        long at = 123_457L;
        for (int i = 0; i < 200; i++) {
            long due = FarEchoes.nextSmith(at);
            assertTrue(due >= at && due - at <= 25 * 12);
            assertEquals(due, FarEchoes.nextSmith(due));
            at = due + 1L;
        }
    }

    @Test
    void smokeRisesWidensAndIsGoneBeforeItBeginsAgain() {
        for (double a = 0.0; a < 0.99; a += 0.01) {
            assertTrue(PlumeShape.height(a + 0.01) > PlumeShape.height(a));
            assertTrue(PlumeShape.width(a + 0.01) > PlumeShape.width(a));
        }
        assertEquals(PlumeShape.TALL, PlumeShape.height(1.0), 1.0e-9);
        assertEquals(6.0, PlumeShape.width(0.0), 1.0e-9);
        assertEquals(18.0, PlumeShape.width(1.0), 1.0e-9);
        assertEquals(0.0, PlumeShape.density(0.0), 1.0e-9);
        assertEquals(0.0, PlumeShape.density(1.0), 1.0e-9);
        assertTrue(PlumeShape.drift(0.5, 1.0) > PlumeShape.drift(0.5, 0.0));
    }

    @Test
    void oneChimneyIsCold() {
        int burning = 0;
        for (Landmarks.Chimney c : Landmarks.CHIMNEYS) {
            burning += c.burning() ? 1 : 0;
        }
        assertEquals(Landmarks.CHIMNEYS.length - 1, burning);
    }
}
