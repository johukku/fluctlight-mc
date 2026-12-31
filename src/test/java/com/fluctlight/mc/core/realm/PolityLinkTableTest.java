package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolityLinkTableTest {
    @Test
    void sovereignAndNeighboursHavePlacesOfTheirOwn() {
        PolityLinkTable t = new PolityLinkTable();
        assertEquals(NationId.NONE, t.sovereign());
        t.set(NationId.CANDELIS, 0.6f);
        t.enthrone(NationId.CANDELIS);
        t.set(NationId.ORDVARG, 0.1f);
        t.set(NationId.TIDEMARE, 0.2f);
        t.set(NationId.SWAIN, -0.3f);
        assertEquals(PolityLinkTable.SOVEREIGN, t.slotOf(NationId.CANDELIS));
        assertEquals(0.6f, t.lambda(NationId.CANDELIS));
        t.enthrone(NationId.ORDVARG);
        assertEquals(NationId.ORDVARG, t.sovereign());
        assertEquals(0.1f, t.lambda(NationId.ORDVARG));
        assertEquals(0.6f, t.lambda(NationId.CANDELIS), "forgot whom it left");
        assertTrue(t.slotOf(NationId.CANDELIS) >= PolityLinkTable.FIRST_NEIGHBOUR);
        t.enthrone(NationId.NONE);
        assertEquals(NationId.NONE, t.sovereign());
        for (NationId n : NationId.values()) {
            int slot = t.slotOf(n);
            assertTrue(n == NationId.NONE ? slot == -1 : slot > 0 && slot < PolityLinkTable.PROTECTOR, n + " in " + slot);
        }
    }

    @Test
    void everythingStaysInBounds() {
        PolityLinkTable t = new PolityLinkTable();
        t.add(NationId.CANDELIS, 5.0f);
        assertEquals(1.0f, t.lambda(NationId.CANDELIS));
        t.add(NationId.CANDELIS, -9.0f);
        assertEquals(-1.0f, t.lambda(NationId.CANDELIS));
        t.set(NationId.NONE, 0.5f);
        assertEquals(0.0f, t.lambda(NationId.NONE));
        t.restore(2, NationId.SWAIN, Float.NaN);
        assertEquals(0.0f, t.lambda(NationId.SWAIN));
        t.restore(PolityLinkTable.PROTECTOR, NationId.TIDEMARE, 0.4f);
        assertEquals(-1, t.slotOf(NationId.TIDEMARE), "a nation in the place of a person");
    }

    /** One person at a time, and whoever wants that place has to earn it against the one who has it. */
    @Test
    void protectorIsWhoDoesMost() {
        PolityLinkTable t = new PolityLinkTable();
        assertFalse(t.hasProtector());
        t.thank(0L, 0L, 1.0f);
        assertFalse(t.hasProtector());
        t.thank(1L, 2L, 0.10f);
        t.thank(3L, 4L, 0.05f);
        assertEquals(1L, t.protectorMost());
        assertEquals(0.05f, t.protectorLambda(), 1.0e-6f);
        t.thank(3L, 4L, 0.05f);
        assertEquals(3L, t.protectorMost());
        assertTrue(t.protectorLambda() > 0.0f);
    }

    @Test
    void nationsHaveNamesOfTheirOwn() {
        assertNotEquals(PolityLinkTable.nationLeast(NationId.CANDELIS), PolityLinkTable.nationLeast(NationId.ORDVARG));
        assertNotEquals(0L, PolityLinkTable.nationMost());
    }

    @Test
    void copyIsAnother() {
        PolityLinkTable t = new PolityLinkTable();
        t.set(NationId.CANDELIS, 0.5f);
        PolityLinkTable c = t.copy();
        c.set(NationId.CANDELIS, -0.5f);
        c.thank(1L, 1L, 0.3f);
        assertEquals(0.5f, t.lambda(NationId.CANDELIS));
        assertFalse(t.hasProtector());
    }
}
