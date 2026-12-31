package com.fluctlight.mc.core.legion;

import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.OrderGate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderRefusalTest {
    private static final long M = 11L;
    private static final long L = 12L;

    private static FluctlightState soldier(float bond) {
        FluctlightState s = new FluctlightState();
        s.initTemperament(0.65f, 0.60f, 0.20f, 0.65f);
        s.allegiance.join(1L, 2L, CollectiveKind.SQUAD, bond);
        s.x = 0.0f;
        return s;
    }

    /** The number of the design: 0.69 for the order as such, 0.21 with a friend before the lance. */
    @Test
    void theOrderLosesItsWeightBeforeAFriend() {
        FluctlightState s = soldier(0.45f);
        assertEquals(0.69f, OrderGate.score(s, 0.0f, 0.0f), 0.01f);
        assertEquals(0.21f, OrderGate.score(s, 0.0f, 0.6f), 0.01f);
        assertTrue(OrderGate.obeys(s, 0.0f, 0.0f));
        assertFalse(OrderGate.obeys(s, 0.0f, 0.6f));
        assertFalse(OrderRefusal.refuses(s, 0.0f, 0.0f));
        assertTrue(OrderRefusal.refuses(s, 0.0f, 0.6f));
    }

    @Test
    void notEvenTheMostDevotedRidesDownAFriend() {
        FluctlightState s = soldier(1.0f);
        assertTrue(OrderGate.obeys(s, 0.75f, VisorPolicy.TRUST), "the weights alone would let it go");
        assertTrue(OrderRefusal.refuses(s, 0.75f, VisorPolicy.TRUST));
        assertFalse(OrderRefusal.refuses(s, 0.75f, VisorPolicy.TRUST - 0.05f), "a mere acquaintance is weighed");
        assertFalse(OrderRefusal.refuses(s, 0.75f, -0.8f));
    }

    @Test
    void theSameOrderIsNotWeighedTwice() {
        OrderRefusal no = new OrderRefusal();
        assertFalse(no.holds(M, L, 3, 0.6f, 100L));
        no.refuse(M, L, 3, 100L);
        assertTrue(no.holds(M, L, 3, 0.6f, 100L));
        assertTrue(no.holds(M, L, 3, 0.2f, 400L), "a stray blow has cooled it");
        assertTrue(no.holds(M, L, 3, 0.0f, 400L));
        assertFalse(no.holds(M, L + 1L, 3, 0.6f, 400L), "somebody else");
        assertFalse(no.holds(M, L, 3, OrderRefusal.TURNED, 400L), "hatred ends it");
        assertFalse(no.holds(M, L, 3, 0.6f, 100L + OrderRefusal.REMEMBERED), "long ago");
    }

    @Test
    void aNewOrderIsWeighedAgainOnceTheyAreNoLongerDear() {
        OrderRefusal no = new OrderRefusal();
        no.refuse(M, L, 3, 100L);
        assertTrue(no.holds(M, L, 4, 0.6f, 200L));
        assertTrue(no.holds(M, L, 4, RelationPolicy.SPARED + 0.01f, 200L));
        assertFalse(no.holds(M, L, 4, RelationPolicy.SPARED, 200L));
    }

    @Test
    void standsAsideForAWhileUnlessTheFightComesToIt() {
        OrderRefusal no = new OrderRefusal();
        assertFalse(no.standsDown(0L));
        no.refuse(M, L, 1, 100L);
        assertTrue(no.standsDown(100L));
        assertTrue(no.standsDown(99L + OrderRefusal.STANDS_DOWN));
        assertFalse(no.standsDown(100L + OrderRefusal.STANDS_DOWN));
        no.refuse(M, L, 2, 300L);
        no.rouse();
        assertFalse(no.standsDown(301L));
        assertTrue(no.holds(M, L, 2, 0.6f, 301L), "fights others, but not that one");
    }

    @Test
    void remembersSeveralAndForgetsTheOldest() {
        OrderRefusal no = new OrderRefusal();
        for (int i = 0; i < 5; i++) {
            no.refuse(M, i, 1, 10L + i);
        }
        assertFalse(no.holds(M, 0L, 1, 0.6f, 20L));
        for (int i = 1; i < 5; i++) {
            assertTrue(no.holds(M, i, 1, 0.6f, 20L), "friend " + i);
        }
    }
}
