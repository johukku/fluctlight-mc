package com.fluctlight.mc.core.mind;

import com.fluctlight.mc.core.mind.GazeEase.Urgency;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class GazeEaseTest {
    @Test
    void fastAtFirstAndSoftAtTheEnd() {
        assertEquals(45.0f, GazeEase.turnSpeed(180, Urgency.CRISIS.cap));
        assertEquals(28.0f, GazeEase.turnSpeed(180, Urgency.CALL.cap));
        assertEquals(12.0f, GazeEase.turnSpeed(-180, Urgency.CALM.cap));
        assertEquals(18.0f, GazeEase.turnSpeed(40, Urgency.CRISIS.cap), 1e-4f);
        assertEquals(4.0f, GazeEase.turnSpeed(0.5, Urgency.CRISIS.cap));
    }

    @Test
    void inDangerTheHeadIsAroundWithinEightTicks() {
        double left = 180.0;
        for (int t = 0; t < 8; t++) {
            left = Math.max(0.0, left - GazeEase.turnSpeed(left, Urgency.CRISIS.cap));
        }
        assertTrue(left < 10.0, "still " + left);
    }

    @Test
    void lookingAroundKeepsNoBeat() {
        Set<Long> pauses = new HashSet<>();
        for (int n = 0; n < 200; n++) {
            long pause = GazeEase.scanPause(42L, n);
            assertTrue(pause >= 8 && pause <= 30, "pause " + pause);
            assertTrue(Math.abs(GazeEase.scanAngle(42L, n)) <= Math.toRadians(65.0));
            assertEquals(pause, GazeEase.scanPause(42L, n));
            pauses.add(pause);
        }
        assertTrue(pauses.size() > 15);
    }

    @Test
    void itLooksToBothSides() {
        int left = 0;
        for (int n = 0; n < 200; n++) {
            left += GazeEase.scanAngle(7L, n) < 0.0 ? 1 : 0;
        }
        assertTrue(left > 60 && left < 140, "left " + left);
    }

    @Test
    void theEyesRunAheadOfSomeoneInSightOnly() {
        Sighting s = new Sighting();
        s.look(Sight.VISIBLE, 1, 1, 10, 0, 0, 0.2, -0.1, 100);
        assertEquals(11.0, s.leadX(100, 5), 1e-9);
        assertEquals(-0.7, s.leadZ(102, 5), 1e-9);
        assertEquals(s.expectedX(104), s.leadX(104, 0), 1e-9);
        assertEquals(13.0, s.leadX(130, 50), 1e-9, "no guess reaches further than that");
        s.look(Sight.HIDDEN, 1, 1, 99, 0, 99, 0, 0, 131);
        assertEquals(10.0, s.leadX(131, 5), 1e-9, "nothing behind a wall leaks");
    }
}
