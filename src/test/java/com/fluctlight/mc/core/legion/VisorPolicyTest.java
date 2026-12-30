package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VisorPolicyTest {
    private static final float NOBODY = Float.NEGATIVE_INFINITY;

    @Test
    void whiteHidesItsFaceOnlyToFight() {
        for (boolean down : new boolean[] {true, false}) {
            for (boolean officer : new boolean[] {true, false}) {
                for (float trust : new float[] {NOBODY, -1.0f, 0.0f, 1.0f, Float.NaN}) {
                    assertFalse(VisorPolicy.isDown(NationId.CANDELIS, down, false, officer, trust));
                    assertTrue(VisorPolicy.isDown(NationId.CANDELIS, down, true, officer, trust));
                }
            }
        }
    }

    @Test
    void blackShowsItsFaceOnlyToSomeoneItTrusts() {
        assertTrue(VisorPolicy.isDown(NationId.ORDVARG, true, false, false, NOBODY));
        assertTrue(VisorPolicy.isDown(NationId.ORDVARG, true, false, false, 0.449f));
        assertFalse(VisorPolicy.isDown(NationId.ORDVARG, true, false, false, VisorPolicy.TRUST));
    }

    @Test
    void neitherInAFightNorUnderTheEyesOfAnOfficer() {
        assertTrue(VisorPolicy.isDown(NationId.ORDVARG, false, true, false, 1.0f));
        assertTrue(VisorPolicy.isDown(NationId.ORDVARG, false, false, true, 1.0f));
    }

    @Test
    void onceOpenItDoesNotChatter() {
        boolean down = true;
        int moved = 0;
        for (int i = 0; i < 100; i++) {
            boolean next = VisorPolicy.isDown(NationId.ORDVARG, down, false, false, (i & 1) == 0 ? 0.46f : 0.40f);
            moved += next == down ? 0 : 1;
            down = next;
        }
        assertEquals(1, moved);
        assertFalse(VisorPolicy.isDown(NationId.ORDVARG, false, false, false, VisorPolicy.TRUST_KEPT));
        assertTrue(VisorPolicy.isDown(NationId.ORDVARG, false, false, false, 0.379f));
    }

    @Test
    void trustThatIsNotANumberIsNoTrust() {
        assertTrue(VisorPolicy.isDown(NationId.ORDVARG, true, false, false, Float.NaN));
        assertTrue(VisorPolicy.isDown(NationId.ORDVARG, false, false, false, Float.NaN));
    }

    @Test
    void hidingIsTheCustomOfTheBlackIronAlone() {
        for (NationId nation : NationId.values()) {
            assertEquals(nation == NationId.ORDVARG, VisorPolicy.isDown(nation, true, false, false, NOBODY), nation.name());
            assertTrue(VisorPolicy.isDown(nation, false, true, false, 1.0f), nation.name());
        }
    }
}
