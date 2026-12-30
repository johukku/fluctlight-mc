package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SwarmDefenseTest {
    private static FluctlightState guardian(float will) {
        FluctlightState s = new FluctlightState();
        s.initTemperament(0.80f, 0.14f, 0.34f, will);
        s.allegiance.join(1L, 2L, CollectiveKind.GARRISON, Allegiance.NEWCOMER);
        s.allegiance.follow(3L, 4L);
        s.forceSetLambda(3L, 4L, SwarmDefense.FEALTY, SwarmDefense.FEALTY);
        return s;
    }

    @Test
    void theAngerOfAHiveIsAWaveOfThreeToSixTicks() {
        Random rng = new Random(2L);
        double near = 0.0;
        double far = 0.0;
        for (int i = 0; i < 300; i++) {
            long seed = rng.nextLong();
            int close = SwarmDefense.riseDelay(seed, i, 1.0);
            int away = SwarmDefense.riseDelay(seed, i, SwarmDefense.HIVE);
            assertTrue(close >= 3 && away <= 6 && close <= away);
            near += close;
            far += away;
        }
        assertTrue(far > near);
    }

    @Test
    void aBeeSparesItsFriendsAndDoesNotRiseWithoutASting() {
        assertTrue(SwarmDefense.rises(0.0f, false));
        assertFalse(SwarmDefense.rises(0.6f, false));
        assertFalse(SwarmDefense.rises(-0.5f, true));
    }

    @Test
    void theGarrisonTakesTheIntruderBetweenItself() {
        SchoolTactics.Vec a = SwarmDefense.crossfire(10.0, 5.0, 10.0, 0.0, 0, 1.0, new SchoolTactics.Vec());
        SchoolTactics.Vec b = SwarmDefense.crossfire(10.0, 5.0, 10.0, Math.PI, 1, 1.0, new SchoolTactics.Vec());
        assertEquals(17.5, a.x, 1e-9);
        assertEquals(2.5, b.x, 1e-9);
        assertTrue(b.y > a.y);
        assertTrue(SwarmDefense.CROSSFIRE > 3.0 && SwarmDefense.CROSSFIRE < 15.0, "where vanilla lets them shoot");
        assertTrue(SwarmDefense.volley(2) > SwarmDefense.volley(1));
    }

    @Test
    void theStrongWilledAvengeTheElderAndTheOthersRun() {
        for (float will : new float[]{0.95f, 0.20f}) {
            FluctlightState s = guardian(will);
            Morale.witnessDeath(s, 3L, 4L);
            assertTrue(s.allegiance.commanderLost);
            assertTrue(s.allegiance.grief > 0.7f);
            assertEquals(will > 0.5f ? MoraleStance.AVENGING : MoraleStance.ROUTED, SwarmDefense.onCommanderLost(s));
        }
    }

    @Test
    void theAverageGuardianIsLoyalToTheEnd() {
        FluctlightState s = guardian(SpeciesTemperament.of("guardian").will());
        Morale.witnessDeath(s, 3L, 4L);
        assertEquals(MoraleStance.AVENGING, SwarmDefense.onCommanderLost(s));
    }

    @Test
    void dreadGrowsTowardTheWardenAndEndsAtItsEdge() {
        assertEquals(0.0f, SwarmDefense.dread(20.0, 0.0f));
        assertTrue(SwarmDefense.dread(3.0, 0.2f) > SwarmDefense.dread(15.0, 0.2f));
        assertTrue(SwarmDefense.dread(8.0, 0.1f) > SwarmDefense.dread(8.0, 0.9f));
        assertTrue(SwarmDefense.dread(19.0, 0.9f) > 0.0f);
        assertTrue(SwarmDefense.dread(0.0, 0.0f) <= 1.0f);
    }

    @Test
    void theTimidMakeRoomAndTheBoldGoOnFighting() {
        assertTrue(SwarmDefense.makesRoom(0.5f, 0.25f, false));
        assertTrue(SwarmDefense.makesRoom(0.5f, 0.25f, true));
        assertTrue(SwarmDefense.makesRoom(0.5f, 0.70f, false));
        assertFalse(SwarmDefense.makesRoom(0.5f, 0.70f, true));
        assertFalse(SwarmDefense.makesRoom(0.5f, 0.90f, false));
        assertFalse(SwarmDefense.makesRoom(0.0f, 0.10f, false));
    }

    @Test
    void theHeartOfAWardenIsNotForOthersToMove() {
        FluctlightState warden = new FluctlightState();
        warden.initTemperament(0.98f, 0.04f, 0.30f, 0.99f);
        warden.unmoved = 0.95f;
        FluctlightState other = new FluctlightState();
        other.initTemperament(0.98f, 0.04f, 0.30f, 0.99f);
        Random rng = new Random(1L);
        for (FluctlightState s : new FluctlightState[]{warden, other}) {
            s.forceSetLambda(5L, 6L, 0.0f, 1.0f);
            for (int i = 0; i < 40; i++) {
                s.threatRaw = 2.0f;
                s.beginObservationWindow();
                s.markObserved(5L, 6L, 1, 0.0f, 1.0f);
                FluctlightMath.step(s, 1.0f, 1.0f, 0.5f, 0, rng);
            }
        }
        assertTrue(Math.abs(warden.getLambda(5L, 6L)) <= 0.05f + 1e-6f);
        assertEquals(0, warden.fractureCount + warden.stigmaLevel);
        assertTrue(other.fractureCount + other.stigmaLevel > 0, "anyone else would have broken or hardened");
    }
}
