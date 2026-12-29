package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The commander is never described but by the λ each witness has for them; everything else has to follow. */
class MoraleTest {
    private static final long CAPTAIN = 5L;
    private static final int SEEDS = 200;
    private static final float STEP = 0.5f;
    /** Boldness, warmth, will: a pillager, and the soldiers of the game tests. */
    private static final float[][] TEMPERAMENTS = {{0.75f, 0.15f, 0.35f}, {0.70f, 0.40f, 0.50f}};

    /** One member of a squad, stepped the way the server does it. */
    private static final class Soldier {
        final FluctlightState s = new FluctlightState();
        final Morale.Scene scene = new Morale.Scene();
        final Random rng;
        final Set<Morale.Change> changes = EnumSet.noneOf(Morale.Change.class);
        float hpDeficit;
        float othersDeficit = 0.05f;
        int company = 5;
        boolean atRally;

        Soldier(float[] temperament, float lambda, long seed) {
            rng = new Random(seed * 0x9E3779B97F4A7C15L); // small seeds in a row all begin with nearly the same number
            s.initTemperament(temperament[0], temperament[1], 0.4f, temperament[2]);
            s.allegiance.join(1L, 1L, CollectiveKind.SQUAD, Allegiance.NEWCOMER);
            s.allegiance.follow(CAPTAIN, CAPTAIN);
            s.forceSetLambda(CAPTAIN, CAPTAIN, 0.2f, lambda);
        }

        Soldier seesCaptainFall() {
            Morale.witnessDeath(s, CAPTAIN, CAPTAIN);
            return this;
        }

        MoraleStance stance() {
            return s.allegiance.stance;
        }

        /** Until something happened that ends the matter, or the time is over. A deserter is gone. */
        Soldier live(float seconds) {
            Allegiance a = s.allegiance;
            for (float t = 0.0f; t < seconds && a.stance != MoraleStance.DESERTED; t += STEP) {
                a.beginObservation();
                a.observeGroup(Morale.groupDeficit(othersDeficit, a.losses, company));
                FluctlightMath.step(s, hpDeficit, 0.0f, STEP, 0, rng);
                scene.clear();
                scene.groupDeficit = a.groupXCurr;
                scene.commanderLambda = s.getLambda(CAPTAIN, CAPTAIN);
                scene.commanderNear = !a.commanderLost;
                scene.atRally = atRally;
                changes.add(Morale.step(s, scene, STEP, rng));
            }
            return this;
        }
    }

    @Test
    void theDeathOfABelovedCommanderMostlyTurnsIntoVengeance() {
        for (float[] t : TEMPERAMENTS) {
            int avenging = 0;
            for (int seed = 0; seed < SEEDS; seed++) {
                Soldier a = new Soldier(t, 0.8f, seed).seesCaptainFall().live(5.0f);
                if (a.stance() == MoraleStance.AVENGING) {
                    avenging++;
                    assertTrue(a.s.allegiance.groupLambda > Allegiance.NEWCOMER);
                    a.live(60.0f);
                    assertTrue(a.changes.contains(Morale.Change.SETTLED), "vengeance ends with the grief");
                }
            }
            assertTrue(avenging > SEEDS * 0.6, avenging + " of " + SEEDS);
        }
    }

    @Test
    void withoutAnyoneDearTheyRunAndComeBackAtTheRallyingPlace() {
        for (float[] t : TEMPERAMENTS) {
            int ran = 0;
            int returned = 0;
            for (int seed = 0; seed < SEEDS; seed++) {
                Soldier a = new Soldier(t, 0.2f, seed).seesCaptainFall().live(3.0f);
                if (a.stance() != MoraleStance.ROUTED) {
                    continue;
                }
                ran++;
                a.atRally = true;
                a.live(20.0f);
                if (a.changes.contains(Morale.Change.RALLIED) && a.stance() == MoraleStance.HOLDING) {
                    returned++;
                    assertEquals(Allegiance.NEWCOMER, a.s.allegiance.groupLambda, 0.02f, "fear passes, the bond stays");
                }
            }
            assertTrue(ran > SEEDS * 0.8, ran + " ran");
            assertTrue(returned > ran * 0.8, returned + " of " + ran + " came back");
        }
    }

    @Test
    void nobodyBreaksOverAFearedCommanderWhileTheGroupIsWell() {
        for (float[] t : TEMPERAMENTS) {
            int held = 0;
            for (int seed = 0; seed < SEEDS; seed++) {
                Soldier a = new Soldier(t, -0.3f, seed).seesCaptainFall().live(30.0f);
                held += a.stance() == MoraleStance.HOLDING && !a.changes.contains(Morale.Change.ROUTED) ? 1 : 0;
            }
            assertTrue(held > SEEDS * 0.9, held + " held");
        }
    }

    @Test
    void heldTogetherByFearAloneTheyLeaveWhenItGoesBadly() {
        for (float[] t : TEMPERAMENTS) {
            int deserted = 0;
            for (int seed = 0; seed < SEEDS; seed++) {
                Soldier a = new Soldier(t, -0.3f, seed);
                a.hpDeficit = 0.8f;
                a.othersDeficit = 0.6f;
                a.company = 2;
                a.s.threatRaw = 1.0f;
                a.seesCaptainFall();
                Morale.witnessDeath(a.s, 6L, 6L);
                Morale.witnessDeath(a.s, 7L, 7L);
                a.live(30.0f);
                if (a.stance() == MoraleStance.DESERTED) {
                    deserted++;
                    assertTrue(a.s.allegiance.groupLambda < Allegiance.ESTRANGED + 0.01f);
                    assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, a.s.rewardFreeze);
                }
            }
            assertTrue(deserted > SEEDS * 0.6, deserted + " deserted");
        }
    }

    @Test
    void anOrdinaryHeirDoesNotUndoWhatFearLeftBehind() {
        int left = 0;
        for (int seed = 0; seed < SEEDS; seed++) {
            Soldier a = new Soldier(TEMPERAMENTS[0], -0.35f, seed);
            a.seesCaptainFall().live(2.0f);
            a.s.allegiance.follow(9L, 9L);
            a.hpDeficit = 0.8f;
            a.othersDeficit = 0.6f;
            a.company = 2;
            a.s.threatRaw = 1.0f;
            Morale.witnessDeath(a.s, 6L, 6L);
            Morale.witnessDeath(a.s, 7L, 7L);
            left += a.live(30.0f).stance() == MoraleStance.DESERTED ? 1 : 0;
        }
        assertTrue(left > SEEDS * 0.6, left + " left");
    }

    @Test
    void oneWhoDidNotSeeItKnowsNothing() {
        for (float lambda : new float[]{0.8f, 0.2f, -0.3f}) {
            Soldier a = new Soldier(TEMPERAMENTS[0], lambda, 1).live(30.0f);
            assertEquals(EnumSet.of(Morale.Change.NONE), a.changes);
            assertFalse(a.s.allegiance.commanderLost);
            assertEquals(0.0f, a.s.allegiance.grief);
            assertEquals(0.0f, a.s.allegiance.losses);
            assertSame(MoraleStance.HOLDING, a.stance());
        }
    }

    @Test
    void theSameDeathIsTheCommandersOnlyOnceAndAComradeWeighsLess() {
        Soldier captain = new Soldier(TEMPERAMENTS[0], 0.2f, 1).seesCaptainFall();
        Soldier comrade = new Soldier(TEMPERAMENTS[0], 0.2f, 1);
        comrade.s.forceSetLambda(6L, 6L, 0.2f, 0.2f);
        Morale.witnessDeath(comrade.s, 6L, 6L);
        assertTrue(comrade.s.allegiance.grief < captain.s.allegiance.grief);
        assertFalse(comrade.s.allegiance.commanderLost);

        float crisis = captain.s.allegiance.groupCrisis;
        captain.seesCaptainFall();
        assertEquals(crisis, captain.s.allegiance.groupCrisis);
    }

    @Test
    void panicIsCatchingButNotAtTheRallyingPlace() {
        Soldier a = new Soldier(TEMPERAMENTS[0], 0.2f, 1);
        float calm = Morale.resolve(a.s, a.scene);
        a.scene.fleeingShare = 1.0f;
        assertTrue(Morale.resolve(a.s, a.scene) < calm - 0.2f);
        a.scene.atRally = true;
        assertTrue(Morale.resolve(a.s, a.scene) > calm);
    }

    @Test
    void oneThatRalliesDoesNotRunAgainAtTheSightOfTheOthersStillRunning() {
        for (float share = 0.0f; share <= 1.0f; share += 0.25f) {
            for (float grief = 0.9f; grief >= 0.0f; grief -= 0.02f) {
                Soldier a = new Soldier(TEMPERAMENTS[0], 0.2f, 1);
                a.s.allegiance.stance = MoraleStance.ROUTED;
                a.s.allegiance.grief = grief;
                a.scene.fleeingShare = share;
                a.scene.atRally = true;
                if (Morale.step(a.s, a.scene, STEP, a.rng) == Morale.Change.RALLIED) {
                    a.scene.atRally = false;
                    assertEquals(Morale.Change.NONE, Morale.step(a.s, a.scene, STEP, a.rng), "share " + share + ", grief " + grief);
                }
            }
        }
    }

    @Test
    void aWarmCommanderIsLovedAndAHardOneFeared() {
        assertTrue(Morale.regardFor(0.75f, 0.5f) > 0.6f);
        assertTrue(Morale.regardFor(0.05f, 0.95f) < -0.2f);
        assertEquals(0.2f, Morale.regardFor(0.3f, 0.6f), 1e-4f);
    }
}
