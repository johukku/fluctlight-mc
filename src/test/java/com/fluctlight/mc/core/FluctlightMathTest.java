package com.fluctlight.mc.core;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class FluctlightMathTest {

    @Test
    void forceSetLambdaPreventsRewardHacking() {
        FluctlightState s = new FluctlightState();
        s.beginObservationWindow();
        s.markObserved(1L, 1L, 10, 0.8f, 0.9f);
        s.syncSnapshots();

        // Next observation sees the same entity with high pain
        s.beginObservationWindow();
        s.markObserved(1L, 1L, 10, 0.8f, 0.9f);

        // External intervention flips lambda to -0.9; rewardFreeze must zero out immediate reward
        s.forceSetLambda(1L, 1L, 0.0f, -0.9f);
        assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, s.rewardFreeze);

        FluctlightMath.step(s, 0.1f, 0.0f, 0.5f, 0, new Random(42));
        assertEquals(0.0f, s.lastReward, 1e-6f);
    }

    @Test
    void threeFactorLearningRespondsToHelpAndHarm() {
        FluctlightState s = new FluctlightState();
        s.beginObservationWindow();
        s.markObserved(2L, 2L, 20, 0.0f, 0.2f);
        s.addDirectCredit(2L, 2L, 0.0f, 0.6f);
        FluctlightMath.step(s, 0.0f, 0.0f, 0.5f, 0, new Random(1));
        assertTrue(s.lambda[0] > 0.25f, "Positive credit should raise lambda");

        // Now harm from a different entity with strong negative deficit jump
        FluctlightState h = new FluctlightState();
        h.beginObservationWindow();
        h.markObserved(3L, 3L, 30, 0.0f, 0.1f);
        h.addEligibility(3L, 3L, 0.0f, 0.9f);
        h.xPrev = 0.0f;
        h.rAvg = 0.0f;
        h.threatRaw = 0.9f;
        FluctlightMath.step(h, 0.6f, 0.0f, 0.5f, 0, new Random(2));
        assertTrue(h.lambda[0] < 0.0f, "Harm paired with negative RPE should lower lambda");
    }

    @Test
    void extremeCrisisTriggersBothFractureAndCrystallizeWithinExpectedBand() {
        int crystallized = 0;
        int fractured = 0;
        int trials = 1000;
        Random rng = new Random(12345L);

        for (int trial = 0; trial < trials; trial++) {
            FluctlightState s = new FluctlightState();
            s.integrity = 0.55f;
            s.beaconDeficit = 0.95f;
            s.beginObservationWindow();
            s.markObserved(9L, 9L, 99, 0.90f, 0.95f);
            s.lambda[0] = 0.90f;
            s.lambdaEval[0] = 0.90f;
            s.syncSnapshots();

            RewriteEvent ev = null;
            for (int step = 0; step < 30 && ev == null; step++) {
                s.beginObservationWindow();
                s.markObserved(9L, 9L, 99, 0.90f, 0.95f);
                ev = FluctlightMath.step(s, 0.60f, 0.0f, 0.5f, 0, rng);
            }
            assertNotNull(ev, "Extreme crisis should trigger self-rewrite");
            assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, s.rewardFreeze);
            if (ev.crystallized()) {
                crystallized++;
                assertEquals(1, s.stigmaLevel);
                assertTrue(ev.newLambda() >= ev.oldLambda());
            } else {
                fractured++;
                assertEquals(1, s.fractureCount);
                assertTrue(ev.newLambda() <= 0.0f);
            }
        }

        double crystRate = crystallized / (double) trials;
        assertTrue(crystRate > 0.25 && crystRate < 0.55,
                "Expected crystallization rate near 38%, got " + crystRate);
        assertTrue(fractured > 400);
    }

    @Test
    void sanitizeAndTopKEvictionHoldInvariants() {
        FluctlightState s = new FluctlightState();
        s.x = Float.NaN;
        s.integrity = Float.POSITIVE_INFINITY;
        s.lambda[0] = Float.NEGATIVE_INFINITY;
        s.count = 1;
        s.sanitize();
        assertTrue(Float.isFinite(s.x));
        assertTrue(Float.isFinite(s.integrity));
        assertTrue(Float.isFinite(s.lambda[0]));

        // Insert 12 distinct entities and verify cap stays at 8
        for (int i = 1; i <= 12; i++) {
            int slot = s.findOrInsertSlot(i, i * 10L, 0.05f * (i % 5));
            assertTrue(slot >= 0 && slot < FluctlightState.MAX_LINKS);
        }
        assertEquals(FluctlightState.MAX_LINKS, s.count);
    }

    @Test
    void archetypeClassificationMatchesSpec() {
        FluctlightState alice = new FluctlightState();
        alice.findOrInsertSlot(1L, 1L, 0.8f);
        alice.helpedCount = 2;
        assertEquals(SoulArchetype.ALICE, FluctlightMath.classifyArchetype(alice));

        FluctlightState quinella = new FluctlightState();
        quinella.findOrInsertSlot(2L, 2L, 0.1f);
        assertEquals(SoulArchetype.QUINELLA, FluctlightMath.classifyArchetype(quinella));

        FluctlightState latent = new FluctlightState();
        latent.findOrInsertSlot(3L, 3L, 0.6f);
        latent.x = 0.7f;
        latent.activeCmd = IntentCommand.FLEE.id();
        assertEquals(SoulArchetype.LATENT_QUINELLA, FluctlightMath.classifyArchetype(latent));

        FluctlightState malice = new FluctlightState();
        malice.findOrInsertSlot(4L, 4L, -0.7f);
        malice.harmedCount = 1;
        assertEquals(SoulArchetype.MALICE, FluctlightMath.classifyArchetype(malice));
    }

    @Test
    void memoryTransplantMaintainsRewardFreeze() {
        FluctlightState s = new FluctlightState();
        s.beginObservationWindow();
        s.markObserved(10L, 20L, 100, 0.0f, 0.90f);
        s.syncSnapshots();

        // Next observation sees the same target with high pain
        s.beginObservationWindow();
        s.markObserved(10L, 20L, 100, 0.0f, 0.90f);

        // Trauma transplant must sync lambdaEval and freeze reward to zero
        float transplanted = s.forceSetLambda(10L, 20L, 0.0f, -0.75f);
        assertEquals(-0.75f, transplanted, 1e-6f);
        assertEquals(-0.75f, s.lambdaEval[0], 1e-6f);
        assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, s.rewardFreeze);

        FluctlightMath.step(s, 0.2f, 0.0f, 0.5f, 0, new Random(7));
        assertEquals(0.0f, s.lastReward, 1e-6f);
        assertTrue(s.rewardFreeze > 0);
    }

    @Test
    void zeroSumResonanceAmplifiesPartnerPainSafely() {
        assertEquals(0.60f, FluctlightMath.computeZeroSumResonance(0.10f, 0.80f), 1e-6f);
        assertEquals(0.90f, FluctlightMath.computeZeroSumResonance(0.90f, 0.80f), 1e-6f);
        assertEquals(0.0f, FluctlightMath.computeZeroSumResonance(Float.NaN, Float.NEGATIVE_INFINITY), 1e-6f);
        assertEquals(1.0f, FluctlightMath.computeZeroSumResonance(1.5f, 2.0f), 1e-6f);
    }

    @Test
    void crystallizeProbabilityResistsNaNAndInf() {
        FluctlightState s = new FluctlightState();
        s.integrity = Float.NaN;
        s.x = Float.POSITIVE_INFINITY;
        s.lastEmpathyPain = Float.NEGATIVE_INFINITY;
        float p = FluctlightMath.computeCrystallizeProbability(s);
        assertTrue(Float.isFinite(p) && p >= 0.0f && p <= 1.0f);
    }

    @Test
    void stateHelperGettersReturnStoredOrZero() {
        FluctlightState s = new FluctlightState();
        assertEquals(0.0f, s.getLambda(99L, 100L), 1e-6f);
        assertEquals(0.0f, s.getOtherDeficit(99L, 100L), 1e-6f);

        s.beginObservationWindow();
        s.markObserved(99L, 100L, 55, 0.65f, 0.42f);
        assertEquals(0.65f, s.getLambda(99L, 100L), 1e-6f);
        assertEquals(0.42f, s.getOtherDeficit(99L, 100L), 1e-6f);
    }
}
