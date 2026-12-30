package com.fluctlight.mc.core.mind;

import com.fluctlight.mc.core.mind.GroundScore.Taste;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GroundScoreTest {
    @Test
    void eachWantsSomethingElseOfTheSameGround() {
        assertTrue(GroundScore.score(Taste.HIDE, true, false, 0, 7, 4) > GroundScore.score(Taste.HIDE, false, false, 0, 15, 4));
        assertTrue(GroundScore.score(Taste.SHOOT, false, false, 2, 7, 4) > GroundScore.score(Taste.SHOOT, false, false, 0, 7, 4));
        assertTrue(GroundScore.score(Taste.SHOOT, false, false, 0, 7, 4) > GroundScore.score(Taste.SHOOT, true, false, 0, 7, 4));
        assertTrue(GroundScore.score(Taste.BLOCK, false, true, 0, 7, 4) > GroundScore.score(Taste.BLOCK, false, false, 2, 15, 4));
        assertTrue(GroundScore.score(Taste.LOOK_OUT, false, false, 3, 7, 4) > GroundScore.score(Taste.LOOK_OUT, false, false, 0, 7, 4));
    }

    @Test
    void frightenedPeopleRatherGoWhereItIsLight() {
        assertTrue(GroundScore.score(Taste.HIDE, true, false, 0, 14, 4) > GroundScore.score(Taste.HIDE, true, false, 0, 0, 4));
    }

    @Test
    void whatLivesInTheDarkCreepsBackIntoIt() {
        assertTrue(GroundScore.score(Taste.CREEP_AWAY, true, false, 0, 0, 4) > GroundScore.score(Taste.CREEP_AWAY, true, false, 0, 14, 4));
        assertTrue(GroundScore.score(Taste.CREEP_AWAY, true, true, 0, 7, 4) > GroundScore.score(Taste.CREEP_AWAY, true, false, 0, 7, 4));
        assertTrue(GroundScore.score(Taste.CREEP_AWAY, true, false, 0, 15, 4) > GroundScore.score(Taste.CREEP_AWAY, false, true, 0, 0, 4));
    }

    @Test
    void ofTwoEqualPlacesTheNearerOne() {
        for (Taste t : Taste.values()) {
            assertTrue(GroundScore.score(t, true, true, 2, 7, 2) > GroundScore.score(t, true, true, 2, 7, 9), t.name());
        }
    }

    @Test
    void onlyALowRiseHelps() {
        float flat = GroundScore.score(Taste.SHOOT, false, false, 0, 7, 0);
        assertEquals(flat, GroundScore.score(Taste.SHOOT, false, false, 0.9, 7, 0));
        assertTrue(GroundScore.score(Taste.SHOOT, false, false, 1, 7, 0) > flat);
        assertTrue(GroundScore.score(Taste.SHOOT, false, false, 3, 7, 0) > flat);
        assertEquals(flat, GroundScore.score(Taste.SHOOT, false, false, 3.1, 7, 0));
        assertEquals(flat, GroundScore.score(Taste.SHOOT, false, false, -2, 7, 0));
    }

    @Test
    void whatWasSeenOnceDoesNotHoldForever() {
        assertFalse(GroundScore.isStale(100, 199, 16.0));
        assertTrue(GroundScore.isStale(100, 200, 0.0));
        assertTrue(GroundScore.isStale(100, 101, 16.1));
    }
}
