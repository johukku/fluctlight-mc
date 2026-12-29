package com.fluctlight.mc.core;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Whom the heart moves to act, from the scores alone. */
class IntentScoreTest {
    private static final long OTHER = 5L;

    /** One mob next to someone it feels lambda for, thinking for the given number of half seconds. */
    private static FluctlightState think(float lambda, float otherDeficit, float curiosity, boolean scream, int steps) {
        FluctlightState s = new FluctlightState();
        s.c = curiosity;
        s.cPrev = curiosity;
        s.forceSetLambda(OTHER, OTHER, 0.0f, lambda);
        if (scream) {
            s.raiseAlarm(OTHER, OTHER);
        }
        Random rng = new Random(3);
        for (int i = 0; i < steps; i++) {
            observe(s, otherDeficit, rng);
        }
        return s;
    }

    private static void observe(FluctlightState s, float otherDeficit, Random rng) {
        s.beginObservationWindow();
        s.markObserved(OTHER, OTHER, 1, 0.0f, otherDeficit);
        FluctlightMath.step(s, 0.0f, 0.0f, 0.5f, 0, rng);
    }

    @Test
    void deepMaliceTurnsAgainstSomeoneUnhurtInAQuietPlace() {
        FluctlightState s = think(-0.85f, 0.0f, 0.0f, false, 4);
        assertEquals(IntentCommand.STALK_AND_BETRAY, s.command());
        assertEquals(OTHER, s.targetUuidMost);
    }

    @Test
    void deepMaliceIsNotTalkedOutOfItByCuriosity() {
        assertEquals(IntentCommand.STALK_AND_BETRAY, think(-0.85f, 0.0f, 0.8f, false, 4).command());
    }

    @Test
    void aMildGrudgeAgainstSomeoneUnhurtStaysAGrudge() {
        assertNotEquals(IntentCommand.STALK_AND_BETRAY, think(-0.40f, 0.0f, 0.0f, false, 4).command());
    }

    @Test
    void theScreamOfAnUnhurtFriendCallsForProtection() {
        FluctlightState s = think(0.85f, 0.0f, 0.0f, true, 3);
        assertEquals(IntentCommand.PROTECT_ALLY, s.command());
        assertEquals(OTHER, s.targetUuidMost);
    }

    @Test
    void withoutAScreamAHealthyFriendIsJustCompany() {
        assertNotEquals(IntentCommand.PROTECT_ALLY, think(0.85f, 0.0f, 0.0f, false, 4).command());
    }

    @Test
    void theAlarmFadesAndTeachesNothing() {
        FluctlightState s = think(0.85f, 0.0f, 0.0f, true, 3);
        FluctlightState calm = think(0.85f, 0.0f, 0.0f, false, 3);
        assertEquals(calm.lambda[0], s.lambda[0], 1e-6f, "an alarm is no reward and no blame");
        Random rng = new Random(4);
        for (int i = 0; i < 20; i++) {
            observe(s, 0.0f, rng);
        }
        assertEquals(0.0f, s.alarmLeft[0], 1e-6f);
        assertNotEquals(IntentCommand.PROTECT_ALLY, s.command());
    }

    @Test
    void theCryOfAStrangerOrAnEnemyIsNoCallForProtection() {
        assertNotEquals(IntentCommand.PROTECT_ALLY, think(0.10f, 0.0f, 0.0f, true, 3).command());
        assertNotEquals(IntentCommand.PROTECT_ALLY, think(-0.85f, 0.0f, 0.0f, true, 3).command());
    }

    @Test
    void aWeakerVictimIsAStrongerTemptation() {
        assertTrue(FluctlightMath.betrayScore(-0.8f, 0.9f, false) > FluctlightMath.betrayScore(-0.8f, 0.0f, false));
        assertEquals(0.8f, FluctlightMath.betrayScore(-0.8f, 1.0f, false), 1e-6f);
    }
}
