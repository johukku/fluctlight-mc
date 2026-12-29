package com.fluctlight.mc.core.mind;

import com.fluctlight.mc.core.mind.TacticChain.Kind;
import com.fluctlight.mc.core.mind.TacticChain.Step;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TacticChainTest {
    private static final long NOW = 1000L;

    @Test
    void everyKindIsShort() {
        for (Kind k : Kind.values()) {
            int total = 0;
            for (int i = 0; i < k.length(); i++) {
                assertTrue(k.ticks(i) > 0);
                total += k.ticks(i);
            }
            assertTrue(total <= TacticChain.MAX, k + " takes " + total);
            assertTrue(k.length() >= 2 && k.length() <= 4, k.name());
        }
    }

    @Test
    void leftAloneItRunsThroughAllItsSteps() {
        for (Kind k : Kind.values()) {
            TacticChain c = new TacticChain();
            assertNull(c.current(NOW));
            assertTrue(c.begin(k, NOW));
            assertEquals(k, c.kind());
            List<Step> seen = new ArrayList<>();
            for (long t = NOW; t <= NOW + TacticChain.MAX; t++) {
                Step s = c.current(t);
                if (s != null && (seen.isEmpty() || seen.get(seen.size() - 1) != s)) {
                    seen.add(s);
                }
            }
            assertEquals(k.length(), seen.size());
            for (int i = 0; i < k.length(); i++) {
                assertEquals(k.step(i), seen.get(i));
            }
            assertFalse(c.isRunning(NOW + TacticChain.MAX));
            assertNull(c.kind());
        }
    }

    @Test
    void aLateLookSkipsWhatIsOver() {
        TacticChain c = new TacticChain();
        c.begin(Kind.PEEK_AND_THROW, NOW);
        assertEquals(Step.TOSS, c.current(NOW + 47));
        assertNull(c.current(NOW + 5000));
    }

    @Test
    void aStepFulfilledEarlyMakesRoomForTheNext() {
        TacticChain c = new TacticChain();
        c.begin(Kind.PEEK_AND_THROW, NOW);
        c.advance(NOW + 3);
        assertEquals(Step.PEEK, c.current(NOW + 3));
        assertEquals(Step.PEEK, c.current(NOW + 9));
        assertEquals(Step.TOSS, c.current(NOW + 10));
        c.advance(NOW + 10);
        c.advance(NOW + 11);
        assertNull(c.current(NOW + 11));
    }

    @Test
    void neverTheSameTrickTwiceInARow() {
        TacticChain c = new TacticChain();
        c.begin(Kind.FEINT_AND_CIRCLE, NOW);
        assertFalse(c.mayBegin(Kind.SHOOT_AND_SHIFT, NOW + 1), "one at a time");
        c.interrupt(NOW + 5);
        assertFalse(c.isRunning(NOW + 5));
        assertFalse(c.begin(Kind.FEINT_AND_CIRCLE, NOW + 5 + 119));
        assertTrue(c.mayBegin(Kind.SHOOT_AND_SHIFT, NOW + 5));
        assertTrue(c.begin(Kind.FEINT_AND_CIRCLE, NOW + 5 + 120));
    }

    @Test
    void thePauseCountsFromItsEndEvenIfNobodyLooked() {
        TacticChain c = new TacticChain();
        c.begin(Kind.HOLD_THE_DOOR, NOW);
        assertFalse(c.mayBegin(Kind.HOLD_THE_DOOR, NOW + 199));
        assertTrue(c.mayBegin(Kind.HOLD_THE_DOOR, NOW + 200));
    }
}
