package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BannerDutyTest {
    @Test
    void fallsForSixteenTicksAndThenLiesStill() {
        assertEquals(16, BannerDuty.FALL_TICKS);
        assertEquals(0.0, BannerDuty.tilt(-3.0));
        assertEquals(0.0, BannerDuty.tilt(0.0));
        for (int age = 0; age < 16; age++) {
            assertTrue(BannerDuty.tilt(age + 1.0) > BannerDuty.tilt(age), "goes back up at " + age);
            assertFalse(BannerDuty.isDown(age));
        }
        assertTrue(BannerDuty.tilt(8.0) < 45.0, "it hesitates first");
        assertEquals(90.0, BannerDuty.tilt(16.0), 1e-9);
        assertEquals(90.0, BannerDuty.tilt(5000.0), 1e-9);
        assertTrue(BannerDuty.isDown(16));
        // Half a second of silence is over before it has landed for long
        assertEquals(10, BannerDuty.HUSH_TICKS);
    }

    @Test
    void isRaisedFromTheGroundToUpright() {
        assertEquals(90.0, BannerDuty.liftTilt(0.0), 1e-9);
        for (int age = 0; age < BannerDuty.LIFT_TICKS; age++) {
            assertTrue(BannerDuty.liftTilt(age + 1.0) < BannerDuty.liftTilt(age), "sinks again at " + age);
        }
        assertEquals(0.0, BannerDuty.liftTilt(BannerDuty.LIFT_TICKS), 1e-9);
        assertEquals(0.0, BannerDuty.liftTilt(4000.0), 1e-9);
    }

    @Test
    void theNearestFreeHandsAreTheBestOnes() {
        float usual = BannerDuty.aptitude(6.0, 0.6f, 0.1f, false, false);
        assertTrue(usual > BannerDuty.aptitude(14.0, 0.6f, 0.1f, false, false), "farther away");
        assertTrue(usual > BannerDuty.aptitude(6.0, 0.6f, 0.7f, false, false), "wounded");
        assertTrue(usual > BannerDuty.aptitude(6.0, 0.2f, 0.1f, false, false), "less will");
        assertTrue(usual > BannerDuty.aptitude(3.0, 0.6f, 0.1f, true, false), "an officer is needed elsewhere");
        assertTrue(usual < BannerDuty.aptitude(6.0, 0.6f, 0.1f, false, true), "one who shoots is missed less");
        assertTrue(BannerDuty.aptitude(3.0, 0.6f, 0.1f, false, false) > BannerDuty.aptitude(12.0, 0.6f, 0.1f, false, true),
                "but near counts for more than that");
    }

    @Test
    void holdsPeopleTogetherWithinTwelveBlocks() {
        assertTrue(BannerDuty.isWithinRally(0.0, 0.0, 0.0));
        assertTrue(BannerDuty.isWithinRally(12.0, 0.0, 0.0));
        assertFalse(BannerDuty.isWithinRally(12.01, 0.0, 0.0));
        assertFalse(BannerDuty.isWithinRally(8.0, 5.0, 8.0));
    }

    @Test
    void itsOwnSquadComesFirst() {
        assertTrue(BannerDuty.isFor(true, 0L));
        assertFalse(BannerDuty.isFor(false, BannerDuty.OWN_SQUAD_FIRST - 1L));
        assertTrue(BannerDuty.isFor(false, BannerDuty.OWN_SQUAD_FIRST));
    }
}
