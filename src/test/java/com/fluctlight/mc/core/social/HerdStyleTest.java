package com.fluctlight.mc.core.social;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class HerdStyleTest {
    private final HerdTactics.Spot spot = new HerdTactics.Spot();

    @Test
    void thoseThatScatterAreQuickerAndRunFarther() {
        HerdStyle s = HerdStyle.SCATTER;
        HerdStyle f = HerdStyle.FLOCK;
        assertTrue(s.lookUpTicks() < f.lookUpTicks());
        assertTrue(s.glimpseTicks() < f.glimpseTicks() && s.glimpseTicks() >= 1L);
        assertTrue(s.run() > f.run());
        assertTrue(s.haste() > f.haste());
        assertFalse(s.shieldsYoung());
    }

    @Test
    void aFlockRunsExactlyAsItAlwaysDid() {
        for (HerdStyle style : new HerdStyle[]{HerdStyle.FLOCK, HerdStyle.STALWART}) {
            assertEquals(40L, style.lookUpTicks());
            assertEquals(5L, style.glimpseTicks());
            assertEquals(10.0, style.run());
            assertEquals(1.0f, style.haste());
            assertTrue(style.shieldsYoung());
            assertEquals(0.0, style.fanAngle(123456789L));
        }
        HerdTactics.Spot straight = new HerdTactics.Spot();
        HerdTactics.away(3, 4, -2, 1, 10, straight);
        HerdTactics.fanOut(3, 4, -2, 1, 0.0, 10, spot);
        assertEquals(straight.x, spot.x, 1e-9);
        assertEquals(straight.z, spot.z, 1e-9);
    }

    @Test
    void aScatteringHerdRunsApartButNeverTowardTheDanger() {
        Random rng = new Random(7);
        double min = 0.0;
        double max = 0.0;
        for (int i = 0; i < 500; i++) {
            long id = rng.nextLong();
            double angle = HerdStyle.SCATTER.fanAngle(id);
            assertEquals(angle, HerdStyle.SCATTER.fanAngle(id), "the same animal, the same way");
            min = Math.min(min, angle);
            max = Math.max(max, angle);
            HerdTactics.fanOut(5, 0, 0, 0, angle, HerdStyle.SCATTER.run(), spot);
            assertTrue(Math.hypot(spot.x, spot.z) > 5 + HerdStyle.SCATTER.run() * 0.7, "away from the danger");
            assertEquals(HerdStyle.SCATTER.run(), Math.hypot(spot.x - 5, spot.z), 1e-9);
        }
        assertTrue(min < -0.6 && max > 0.6, "to both sides");
        assertTrue(min >= -Math.PI / 4 && max <= Math.PI / 4);
    }
}
