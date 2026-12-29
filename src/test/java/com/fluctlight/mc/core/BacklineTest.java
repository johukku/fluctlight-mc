package com.fluctlight.mc.core;

import com.fluctlight.mc.core.mind.Backline;
import com.fluctlight.mc.core.mind.Backline.Move;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BacklineTest {
    @Test
    void aCasterKeepsItsDistance() {
        assertEquals(Move.STEP_BACK, Backline.decide(0.0, true));
        assertEquals(Move.STEP_BACK, Backline.decide(5.99, true));
        assertEquals(Move.HOLD, Backline.decide(6.0, true));
        assertEquals(Move.HOLD, Backline.decide(16.0, true));
        assertEquals(Move.CLOSE_UP, Backline.decide(16.01, true));
    }

    @Test
    void whoSeesNothingComesCloser() {
        assertEquals(Move.CLOSE_UP, Backline.decide(8.0, false));
    }

    @Test
    void oneStepNeverLeadsOutOfThePlaceWhereItStands() {
        assertEquals(Move.HOLD, Backline.decide(Backline.POST, true));
        assertEquals(Move.HOLD, Backline.decide(Backline.NEAR + Backline.STEP, true));
    }
}
