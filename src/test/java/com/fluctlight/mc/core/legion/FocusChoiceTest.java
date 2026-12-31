package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FocusChoiceTest {
    /** Four who stand together, and one who has gone off on its own; the squad asks from (0, 0). */
    private static final double[] X = {12.0, 13.0, 12.0, 13.0, 9.0};
    private static final double[] Z = {0.0, 0.0, 1.0, 1.0, 9.0};

    private static int pick(boolean[] running, int current) {
        return FocusChoice.pick(X, Z, running, X.length, 0.0, 0.0, current);
    }

    @Test
    void theOneWhoStrayedIsFirst() {
        assertEquals(4, pick(new boolean[5], -1));
        assertEquals(4, pick(new boolean[5], 0), "everyone turns to it");
    }

    @Test
    void nobodyRunsAfterAHorse() {
        boolean[] running = new boolean[5];
        running[4] = true;
        assertNotEquals(4, pick(running, -1));
    }

    @Test
    void ofTwoAlikeTheNearerOne() {
        double[] x = {10.0, -16.0};
        double[] z = {0.0, 0.0};
        assertEquals(0, FocusChoice.pick(x, z, new boolean[2], 2, 0.0, 0.0, -1));
        assertEquals(1, FocusChoice.pick(x, z, new boolean[2], 2, -6.0, 0.0, -1));
    }

    @Test
    void theyStayWithItUntilAnotherIsClearlyBetter() {
        double[] x = {10.0, -10.5};
        double[] z = {0.0, 0.0};
        assertEquals(1, FocusChoice.pick(x, z, new boolean[2], 2, 0.0, 0.0, 1), "half a block is no reason");
        x[1] = -25.0;
        assertEquals(0, FocusChoice.pick(x, z, new boolean[2], 2, 0.0, 0.0, 1));
    }

    @Test
    void whoIsFarAwayIsNobodysBusiness() {
        assertEquals(-1, FocusChoice.pick(new double[]{FocusChoice.WITHIN + 1.0}, new double[]{0.0}, new boolean[1], 1, 0.0, 0.0, 0));
        assertEquals(-1, FocusChoice.pick(new double[0], new double[0], new boolean[0], 0, 0.0, 0.0, -1));
        assertEquals(0, FocusChoice.pick(new double[]{3.0}, new double[]{0.0}, new boolean[1], 1, 0.0, 0.0, -1));
    }

    @Test
    void aloneIsAlone() {
        assertEquals(FocusChoice.ALONE_AT, FocusChoice.isolation(new double[]{0.0}, new double[]{0.0}, 1, 0));
        assertEquals(FocusChoice.ALONE_AT, FocusChoice.isolation(new double[]{0.0, 90.0}, new double[]{0.0, 0.0}, 2, 0));
        assertEquals(5.0, FocusChoice.isolation(new double[]{0.0, 3.0}, new double[]{0.0, 4.0}, 2, 1), 1e-9);
    }
}
