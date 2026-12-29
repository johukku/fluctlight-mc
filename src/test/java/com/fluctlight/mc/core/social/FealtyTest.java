package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FealtyTest {
    @Test
    void theLoyalAndWholeAvenge() {
        assertTrue(Fealty.avenges(Fealty.BOND, 0.5f, 0));
        assertTrue(Fealty.avenges(Fealty.BOND, 1.0f, 1));
    }

    @Test
    void theBrokenScatter() {
        for (int fractures = 2; fractures < 6; fractures++) {
            assertFalse(Fealty.avenges(Fealty.BOND, 0.6f, fractures));
        }
        assertFalse(Fealty.avenges(Fealty.BOND, 0.3f, 1));
    }

    @Test
    void nobodyAvengesOneItHated() {
        assertFalse(Fealty.avenges(-0.8f, 1.0f, 0));
        assertFalse(Fealty.avenges(0.0f, 0.9f, 0));
    }

    @Test
    void aBondFromTheBeginningIsWhatItReturnsTo() {
        FluctlightState s = new FluctlightState();
        s.initTemperament(0.78f, 0.10f, 0.48f, 0.32f);
        s.initialized = true;
        assertEquals(0.0f, s.baselineTo(7L, 7L), "a stranger");
        s.forceSetLambda(7L, 7L, -0.2f, 0.1f);
        assertEquals(Fealty.BOND, s.forceSetLastingLambda(7L, 7L, Fealty.BOND), 1e-6f);
        assertEquals(Fealty.BOND, s.getLambda(7L, 7L), 1e-6f);
        assertEquals(Fealty.BOND, s.baselineTo(7L, 7L), 1e-6f, "even for someone it already knew");
        assertTrue(s.rewardFreeze > 0, "nothing is learned from a bond that was set");
    }
}
