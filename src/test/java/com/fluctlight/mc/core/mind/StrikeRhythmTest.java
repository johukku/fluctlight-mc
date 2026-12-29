package com.fluctlight.mc.core.mind;

import com.fluctlight.mc.core.mind.StrikeRhythm.Phase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StrikeRhythmTest {
    private static final long NOW = 400L;

    @Test
    void drawsBackStrikesRecoversAndRests() {
        StrikeRhythm r = new StrikeRhythm();
        assertEquals(Phase.READY, r.phase(NOW));
        assertTrue(r.begin(NOW));
        for (long t = 0; t < 6; t++) {
            assertEquals(Phase.WINDUP, r.phase(NOW + t));
        }
        assertEquals(Phase.STRIKE, r.phase(NOW + 6));
        r.struck(NOW + 6);
        for (long t = 6; t <= 12; t++) {
            assertEquals(Phase.FOLLOW, r.phase(NOW + t), "tick " + t);
        }
        for (long t = 13; t < 20; t++) {
            assertEquals(Phase.REST, r.phase(NOW + t), "tick " + t);
            assertFalse(r.begin(NOW + t));
        }
        assertEquals(Phase.READY, r.phase(NOW + 20));
    }

    @Test
    void itIsNoFasterThanOneBlowPerCycle() {
        StrikeRhythm r = new StrikeRhythm();
        int blows = 0;
        for (long t = 0; t < 200; t++) {
            r.begin(t);
            if (r.phase(t) == Phase.STRIKE) {
                r.struck(t);
                blows++;
            }
        }
        assertEquals(10, blows);
    }

    @Test
    void theBlowMayWaitAMomentThenItIsLost() {
        StrikeRhythm r = new StrikeRhythm();
        r.begin(NOW);
        assertEquals(Phase.STRIKE, r.phase(NOW + 8));
        assertEquals(Phase.FOLLOW, r.phase(NOW + 9));
        r.struck(NOW + 9);
        assertEquals(Phase.REST, r.phase(NOW + 15));
        assertEquals(Phase.READY, r.phase(NOW + 20));

        StrikeRhythm late = new StrikeRhythm();
        late.begin(NOW);
        late.struck(NOW + 8);
        assertEquals(Phase.FOLLOW, late.phase(NOW + 14));
        assertEquals(Phase.REST, late.phase(NOW + 15));
        assertEquals(Phase.READY, late.phase(NOW + 20));
    }

    @Test
    void breakingOffIsOnlyPossibleBeforeTheBlow() {
        StrikeRhythm r = new StrikeRhythm();
        r.begin(NOW);
        r.cancel(NOW + 3);
        assertEquals(Phase.REST, r.phase(NOW + 3));
        assertFalse(r.begin(NOW + 4));
        assertTrue(r.begin(NOW + 7));
        r.struck(NOW + 13);
        r.cancel(NOW + 14);
        assertEquals(Phase.FOLLOW, r.phase(NOW + 14));
        assertEquals(Phase.REST, r.phase(NOW + 26));
    }

    @Test
    void itCanBeMadeToWait() {
        StrikeRhythm r = new StrikeRhythm();
        r.postpone(NOW + 10);
        r.postpone(NOW + 5);
        assertEquals(Phase.REST, r.phase(NOW + 9));
        assertTrue(r.begin(NOW + 10));
        r.postpone(NOW + 50);
        assertEquals(Phase.WINDUP, r.phase(NOW + 11), "what has begun goes on");
        assertEquals(Phase.REST, r.phase(NOW + 49));
        assertEquals(Phase.READY, r.phase(NOW + 50));
    }
}
