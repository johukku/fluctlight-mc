package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.social.KinDefense.Answer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KinDefenseTest {
    @Test
    void onlyTheBoldAndHealthyAdultsOfAStalwartHerdStand() {
        assertTrue(KinDefense.stands(HerdStyle.STALWART, false, 0.48f, 0.45f));
        assertFalse(KinDefense.stands(HerdStyle.STALWART, true, 0.9f, 1.0f), "a calf");
        assertFalse(KinDefense.stands(HerdStyle.STALWART, false, 0.47f, 1.0f), "too timid");
        assertFalse(KinDefense.stands(HerdStyle.STALWART, false, 0.9f, 0.44f), "too badly hurt");
        assertFalse(KinDefense.stands(HerdStyle.FLOCK, false, 1.0f, 1.0f));
        assertFalse(KinDefense.stands(HerdStyle.SCATTER, false, 1.0f, 1.0f));
    }

    @Test
    void aHerdStepsInBetweenThenPushesAndStrikesOnlyAfterBlood() {
        assertEquals(Answer.NONE, KinDefense.ofHerd(8.1, 3.0, true, false));
        assertEquals(Answer.STAND, KinDefense.ofHerd(7.0, 5.0, true, false));
        assertEquals(Answer.SHOVE, KinDefense.ofHerd(3.0, 6.0, false, false));
        assertEquals(Answer.SHOVE, KinDefense.ofHerd(6.0, 3.0, false, false));
        assertEquals(Answer.STRIKE, KinDefense.ofHerd(3.0, 3.0, true, false));
    }

    @Test
    void somebodysPetIsNeverStruck() {
        for (double d = 0.0; d <= 10.0; d += 0.5) {
            for (boolean harmed : new boolean[]{false, true}) {
                assertNotEquals(Answer.STRIKE, KinDefense.ofHerd(d, d, harmed, true));
                assertNotEquals(Answer.STRIKE, KinDefense.ofBear(d, harmed, true));
            }
        }
    }

    @Test
    void aBearWarnsBeforeItChargesAndStaysNearTheCub() {
        assertEquals(Answer.NONE, KinDefense.ofBear(9.1, true, false));
        assertEquals(Answer.WARN, KinDefense.ofBear(9.0, false, false));
        assertEquals(Answer.WARN, KinDefense.ofBear(6.1, false, false));
        assertEquals(Answer.SHOVE, KinDefense.ofBear(6.0, false, false));
        assertEquals(Answer.WARN, KinDefense.ofBear(8.5, true, false), "not beyond the defense radius");
        assertEquals(Answer.STRIKE, KinDefense.ofBear(7.5, true, false), "no more warnings for one after the cub");
    }
}
