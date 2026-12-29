package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class AllegianceTest {
    private static final long G = 77L;
    private final Random rng = new Random(4);

    private static FluctlightState member() {
        FluctlightState s = new FluctlightState();
        s.initTemperament(0.5f, 0.5f, 0.5f, 0.55f);
        s.allegiance.join(G, G, CollectiveKind.HERD, Allegiance.NEWCOMER);
        return s;
    }

    /** One step as the server does it: look at the group, then the core step. */
    private void live(FluctlightState s, float hpDeficit, float groupDeficit) {
        s.allegiance.beginObservation();
        s.allegiance.observeGroup(groupDeficit);
        FluctlightMath.step(s, hpDeficit, 0.0f, 0.5f, 0, rng);
    }

    @Test
    void joiningTwiceChangesNothingAndLeavingEndsEverythingButGrief() {
        Allegiance a = member().allegiance;
        a.groupLambda = 0.7f;
        a.follow(3L, 3L);
        a.losses = 2.0f;
        a.grief = 0.5f;
        a.stance = MoraleStance.ROUTED;
        a.join(G, G, CollectiveKind.HERD, Allegiance.BORN_INTO);
        assertEquals(0.7f, a.groupLambda);
        assertTrue(a.isCommander(3L, 3L));

        a.join(G + 1, G, CollectiveKind.PACK, Allegiance.BORN_INTO);
        assertTrue(a.isIn(G + 1, G));
        assertSame(CollectiveKind.PACK, a.kind);
        assertEquals(Allegiance.BORN_INTO, a.groupLambda);
        assertFalse(a.hasCommander());
        assertSame(MoraleStance.HOLDING, a.stance);

        a.leave();
        assertFalse(a.belongs());
        assertFalse(a.sharesGroupWith(new Allegiance()), "two loners are no group");
        assertEquals(0.0f, a.groupLambda);
        assertEquals(0.0f, a.losses);
        assertEquals(0.5f, a.grief);
    }

    @Test
    void theNinthLinkPushesNobodyOut() {
        FluctlightState s = new FluctlightState();
        for (int i = 1; i <= FluctlightState.MAX_LINKS; i++) {
            s.findOrInsertSlot(i, i, 0.05f);
        }
        s.allegiance.join(G, G, CollectiveKind.HERD, 0.9f);
        s.forceSetGroupLambda(1.0f);
        live(s, 0.0f, 0.3f);
        assertEquals(FluctlightState.MAX_LINKS, s.count);
        assertEquals(0, s.archiveCount);
        assertEquals(-1, s.findSlot(G, G));
        for (int i = 1; i <= FluctlightState.MAX_LINKS; i++) {
            assertTrue(s.findSlot(i, i) >= 0);
        }
    }

    @Test
    void anInterventionIsNeverFeltAsJoy() {
        FluctlightState s = member();
        live(s, 0.0f, 0.8f);
        live(s, 0.0f, 0.8f);
        s.rAvg = 0.1f;

        s.forceSetGroupLambda(0.95f);
        assertEquals(0.95f, s.allegiance.groupLambda);
        assertEquals(0.95f, s.allegiance.groupLambdaEval);
        assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, s.rewardFreeze);
        s.allegiance.inCompany(1.0f);
        for (float x : new float[]{0.4f, 0.1f}) {
            // The group even recovers meanwhile
            live(s, 0.0f, x);
            assertEquals(0.0f, s.lastReward);
            assertEquals(0.0f, s.lastDelta);
            assertEquals(0.1f, s.rAvg);
            assertEquals(0.95f, s.allegiance.groupLambda);
        }
        assertEquals(0, s.rewardFreeze);
        live(s, 0.0f, 0.1f);
        assertEquals(0.0f, s.lastReward, 1e-6f, "nothing is made up for afterwards");
        assertTrue(s.allegiance.groupLambda <= 0.95f);

        // From here on relief of the group is real again
        live(s, 0.0f, 0.0f);
        assertTrue(s.lastReward > 0.0f);
    }

    @Test
    void interventionsAreClamped() {
        FluctlightState s = member();
        s.forceSetGroupLambda(5.0f);
        assertEquals(1.0f, s.allegiance.groupLambda);
        s.forceSetGroupLambda(-5.0f);
        assertEquals(-1.0f, s.allegiance.groupLambdaEval);
    }

    @Test
    void theBondMovesOnlyByWhatIsLivedThrough() {
        FluctlightState idle = member();
        for (int i = 0; i < 200; i++) {
            live(idle, 0.0f, 0.2f);
            OrderGate.obeys(idle, 1.0f, 0.0f);
        }
        assertEquals(Allegiance.NEWCOMER, idle.allegiance.groupLambda, 1e-6f, "being told or being there is not enough");

        FluctlightState wounded = member();
        live(wounded, 0.0f, 0.2f);
        wounded.allegiance.woundedOnDuty(1.0f);
        live(wounded, 0.8f, 0.2f);
        assertTrue(wounded.allegiance.groupLambda < Allegiance.NEWCOMER - 0.02f);

        FluctlightState unlucky = member();
        live(unlucky, 0.0f, 0.2f);
        live(unlucky, 0.8f, 0.2f);
        assertEquals(Allegiance.NEWCOMER, unlucky.allegiance.groupLambda, 1e-6f, "a wound off duty is not the group's fault");

        FluctlightState relieved = member();
        live(relieved, 0.8f, 0.2f);
        relieved.rAvg = 0.0f;
        relieved.allegiance.inCompany(1.0f);
        live(relieved, 0.0f, 0.2f);
        assertTrue(relieved.allegiance.groupLambda > Allegiance.NEWCOMER + 0.02f);
    }

    @Test
    void oneOrdealCountsOnce() {
        FluctlightState s = member();
        assertTrue(s.allegiance.overcame(5L));
        assertFalse(s.allegiance.overcame(5L));
        assertFalse(s.allegiance.overcame(0L));
        live(s, 0.0f, 0.0f);
        float once = Allegiance.NEWCOMER + FluctlightMath.ETA_DIRECT * Allegiance.SHARED_ORDEAL;
        assertEquals(once, s.allegiance.groupLambda, 1e-3f);
        assertFalse(s.allegiance.overcame(5L), "however often it is told");
        assertTrue(s.allegiance.overcame(6L));
        assertFalse(new Allegiance().overcame(5L), "no group, nobody to share it with");
    }

    @Test
    void aCreditWaitsUntilTheFreezeIsOver() {
        FluctlightState s = member();
        s.forceSetGroupLambda(0.3f);
        s.allegiance.overcame(5L);
        live(s, 0.0f, 0.0f);
        live(s, 0.0f, 0.0f);
        assertEquals(0.3f, s.allegiance.groupLambda);
        assertEquals(Allegiance.SHARED_ORDEAL, s.allegiance.directCredit);
        live(s, 0.0f, 0.0f);
        assertEquals(0.4f, s.allegiance.groupLambda, 1e-3f);
        assertEquals(0.0f, s.allegiance.directCredit);
    }

    @Test
    void brokenNumbersAreRepaired() {
        FluctlightState s = member();
        Allegiance a = s.allegiance;
        a.groupLambda = a.groupLambdaEval = a.baseline = a.eTrace = a.harmTrace = a.directCredit = Float.NaN;
        a.groupXPrev = a.groupXCurr = a.grief = a.groupCrisis = a.resolve = a.losses = a.lostLambda = Float.NaN;
        s.hunger = Float.NaN;
        FluctlightMath.step(s, 0.1f, 0.0f, 0.5f, 0, rng);
        Morale.step(s, new Morale.Scene(), 0.5f, rng);
        for (float v : new float[]{a.groupLambda, a.groupLambdaEval, a.baseline, a.eTrace, a.harmTrace, a.directCredit,
                a.groupXPrev, a.groupXCurr, a.grief, a.groupCrisis, a.resolve, a.losses, a.lostLambda, s.hunger, s.x, s.rAvg}) {
            assertTrue(Float.isFinite(v));
        }
    }

    @Test
    void griefFadesFarFromAnyPlayerToo() {
        for (int lod = 0; lod <= 2; lod++) {
            FluctlightState s = member();
            s.allegiance.grief = 0.8f;
            s.allegiance.losses = 2.0f;
            for (int i = 0; i < 10; i++) {
                FluctlightMath.step(s, 0.0f, 0.0f, 1.0f, lod, rng);
            }
            assertEquals(0.4f, s.allegiance.grief, 0.01f, "lod " + lod);
            assertTrue(s.allegiance.losses < 1.7f);
            for (int i = 0; i < 100; i++) {
                FluctlightMath.step(s, 0.0f, 0.0f, 2.0f, lod, rng);
            }
            assertEquals(0.0f, s.allegiance.grief);
        }
    }
}
