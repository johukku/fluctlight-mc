package com.fluctlight.mc.core;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class FluctlightMathTest {

    @Test
    void forceSetLambdaPreventsRewardHackingAndSkipsRAvgUpdate() {
        FluctlightState s = new FluctlightState();
        s.rAvg = 0.35f;
        s.beginObservationWindow();
        s.markObserved(1L, 1L, 10, 0.8f, 0.9f);
        s.addEligibility(1L, 1L, 0.8f, 1.0f);
        s.syncSnapshots();

        // Next observation sees the same entity with high pain
        s.beginObservationWindow();
        s.markObserved(1L, 1L, 10, 0.8f, 0.9f);

        // External intervention flips lambda to -0.9; rewardFreeze must zero out reward & delta
        // and leave rAvg untouched
        s.forceSetLambda(1L, 1L, 0.0f, -0.9f);
        assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, s.rewardFreeze);

        FluctlightMath.step(s, 0.1f, 0.0f, 0.5f, 0, new Random(42));
        assertEquals(0.0f, s.lastReward, 1e-6f);
        assertEquals(0.0f, s.lastDelta, 1e-6f);
        assertEquals(0.35f, s.rAvg, 1e-6f, "rAvg must not be polluted during rewardFreeze");
    }

    @Test
    void threeFactorLearningRespondsToHelpAndHarm() {
        FluctlightState s = new FluctlightState();
        s.beginObservationWindow();
        s.markObserved(2L, 2L, 20, 0.0f, 0.2f);
        s.addDirectCredit(2L, 2L, 0.0f, 0.6f);
        FluctlightMath.step(s, 0.0f, 0.0f, 0.5f, 0, new Random(1));
        assertTrue(s.lambda[0] > 0.25f, "Positive credit should raise lambda");

        // Now harm from a different entity using separated harmTrace with negative RPE
        FluctlightState h = new FluctlightState();
        h.beginObservationWindow();
        h.markObserved(3L, 3L, 30, 0.0f, 0.1f);
        h.addHarmEligibility(3L, 3L, 0.0f, 0.9f);
        h.xPrev = 0.0f;
        h.rAvg = 0.0f;
        h.threatRaw = 0.9f;
        FluctlightMath.step(h, 0.6f, 0.0f, 0.5f, 0, new Random(2));
        assertTrue(h.lambda[0] < 0.0f, "Harm paired with negative RPE should lower lambda");
    }

    @Test
    void threatDecayDoesNotCreditAttackerViaHarmTrace() {
        FluctlightState s = new FluctlightState();
        s.beginObservationWindow();
        s.markObserved(77L, 77L, 77, 0.0f, 0.0f);
        s.addHarmEligibility(77L, 77L, 0.0f, 1.0f);
        s.xPrev = 0.0f;
        s.rAvg = 0.0f;
        s.threatRaw = 1.0f;

        // Step 1: being hit produces negative RPE and lowers attacker's lambda
        FluctlightMath.step(s, 0.5f, 0.0f, 0.5f, 0, new Random(11));
        float lambdaAfterHit = s.lambda[0];
        assertTrue(lambdaAfterHit < 0.0f, "Attacker lambda should drop on hit");

        // Pin baseline to current lambda so baseline relaxation does not mask trace learning
        s.baselineLambda[0] = lambdaAfterHit;
        s.harmTrace[0] = 1.0f;
        s.rAvg = -0.2f;

        // Step 2..6: threat decays -> positive reward / positive delta -> harmTrace must NOT raise lambda
        for (int i = 0; i < 6; i++) {
            s.beginObservationWindow();
            s.markObserved(77L, 77L, 77, 0.0f, 0.0f);
            FluctlightMath.step(s, 0.0f, 0.0f, 0.5f, 0, new Random(12 + i));
            assertTrue(s.lambda[0] <= lambdaAfterHit + 1e-6f,
                    "Threat decay positive RPE must never credit attacker via harmTrace");
        }
    }

    @Test
    void lod0AndLod1CrisisAccumulationMatchAcrossTimeSteps() {
        FluctlightState lod0 = new FluctlightState();
        FluctlightState lod1 = new FluctlightState();
        lod0.rewriteThreshold = 2.5f;
        lod1.rewriteThreshold = 2.5f;
        lod0.beaconDeficit = 0.85f;
        lod1.beaconDeficit = 0.85f;

        lod0.beginObservationWindow();
        lod0.markObserved(5L, 5L, 50, 0.90f, 0.90f);
        lod0.syncSnapshots();

        lod1.beginObservationWindow();
        lod1.markObserved(5L, 5L, 50, 0.90f, 0.90f);
        lod1.syncSnapshots();

        Random rng0 = new Random(99);
        Random rng1 = new Random(99);

        // Simulate 5.0 seconds: 10 steps at dt=0.5s vs 5 steps at dt=1.0s
        for (int sec = 0; sec < 5; sec++) {
            // Keep lambda constant so pressure is identical at both LODs
            lod0.lambda[0] = 0.90f;
            lod0.lambdaEval[0] = 0.90f;
            lod0.baselineLambda[0] = 0.90f;
            lod1.lambda[0] = 0.90f;
            lod1.lambdaEval[0] = 0.90f;
            lod1.baselineLambda[0] = 0.90f;

            for (int half = 0; half < 2; half++) {
                lod0.beginObservationWindow();
                lod0.markObserved(5L, 5L, 50, 0.90f, 0.90f);
                FluctlightMath.step(lod0, 0.50f, 0.0f, 0.5f, 0, rng0);
            }

            lod1.beginObservationWindow();
            lod1.markObserved(5L, 5L, 50, 0.90f, 0.90f);
            FluctlightMath.step(lod1, 0.50f, 0.0f, 1.0f, 1, rng1);

            assertEquals(lod0.crisisAcc, lod1.crisisAcc, 1e-3f,
                    "LOD0 (0.5s) and LOD1 (1.0s) crisisAcc must match at t=" + (sec + 1) + "s");
        }
        assertTrue(lod0.crisisAcc > 0.5f, "Crisis accumulator should have grown meaningfully");
    }

    @Test
    void cmdDwellPreventsTargetUuidSplitBrain() {
        FluctlightState s = new FluctlightState();
        s.integrity = 0.80f;

        // First establish PROTECT_ALLY on ally (100, 100)
        s.beginObservationWindow();
        s.markObserved(100L, 100L, 10, 0.90f, 0.90f);
        s.cmdDwell = FluctlightMath.MIN_CMD_DWELL_TICKS;
        FluctlightMath.step(s, 0.0f, 0.0f, 0.25f, 0, new Random(3));
        assertEquals(IntentCommand.PROTECT_ALLY, s.command());
        assertEquals(100L, s.targetUuidMost);
        assertEquals(100L, s.targetUuidLeast);

        // Immediately introduce a strong enemy (200, 200) while cmdDwell < 20
        s.fractureCount = 2;
        s.beginObservationWindow();
        s.markObserved(100L, 100L, 10, 0.90f, 0.40f);
        s.markObserved(200L, 200L, 20, -0.95f, 0.95f);
        s.lambda[1] = -0.95f;
        s.lambdaEval[1] = -0.95f;
        FluctlightMath.step(s, 0.0f, 0.0f, 0.25f, 0, new Random(4));

        // Dwell is still below 20 ticks: command stays PROTECT_ALLY AND target must NOT flip to enemy!
        assertEquals(IntentCommand.PROTECT_ALLY, s.command());
        assertEquals(100L, s.targetUuidMost, "Target UUID must not split-brain during cmdDwell");
        assertEquals(100L, s.targetUuidLeast, "Target UUID must not split-brain during cmdDwell");

        // Advance past dwell threshold: now command and target switch atomically together
        s.cmdDwell = FluctlightMath.MIN_CMD_DWELL_TICKS;
        s.beginObservationWindow();
        s.markObserved(100L, 100L, 10, 0.90f, 0.40f);
        s.markObserved(200L, 200L, 20, -0.95f, 0.95f);
        FluctlightMath.step(s, 0.0f, 0.0f, 0.25f, 0, new Random(5));
        assertEquals(IntentCommand.STALK_AND_BETRAY, s.command());
        assertEquals(200L, s.targetUuidMost);
        assertEquals(200L, s.targetUuidLeast);
    }

    @Test
    void strongBondsSurviveSixtySecondEvictionAndRestoreFromArchive() {
        FluctlightState s = new FluctlightState();
        s.bindPrimaryPartner(1L, 1L);

        // Insert partner with high lambda and 7 weak acquaintances
        int pSlot = s.findOrInsertSlot(1L, 1L, 0.90f);
        s.lastSeenAge[pSlot] = 180.0f; // 3 minutes unseen (> 60s)
        for (int i = 2; i <= 8; i++) {
            int slot = s.findOrInsertSlot(i, i, 0.05f);
            s.lastSeenAge[slot] = 75.0f;
        }

        // Insert 9th entity: must NOT evict the strong bond (1, 1) despite age=180s
        s.findOrInsertSlot(9L, 9L, 0.05f);
        assertTrue(s.findSlot(1L, 1L) >= 0, "Partner / |lambda|>=0.30 must not be evicted by 60s rule");

        // Now fill ALL 8 slots with strong bonds (>= 0.35), so a 9th forces an archive eviction
        FluctlightState full = new FluctlightState();
        full.bindPrimaryPartner(1L, 1L);
        full.findOrInsertSlot(1L, 1L, 0.95f);
        for (int i = 2; i <= 8; i++) {
            full.findOrInsertSlot(i, i, 0.35f + 0.05f * i);
        }
        // Entity (2, 2) has lowest strong lambda (0.45f) among non-partners
        full.findOrInsertSlot(99L, 99L, 0.10f);
        assertTrue(full.findSlot(1L, 1L) >= 0, "Primary partner must stay active");
        assertEquals(-1, full.findSlot(2L, 2L), "Weakest non-partner should move to archive");
        assertTrue(full.findArchiveSlot(2L, 2L) >= 0, "Evicted strong bond must be archived");
        assertEquals(0.45f, full.getLambda(2L, 2L), 1e-5f, "Archived lambda should remain queryable");

        // Reunion: re-observing (2, 2) restores its archived lambda instead of resetting to baseline 0.0
        full.beginObservationWindow();
        full.markObserved(2L, 2L, 222, 0.0f, 0.1f);
        int restoredSlot = full.findSlot(2L, 2L);
        assertTrue(restoredSlot >= 0);
        assertEquals(0.45f, full.lambda[restoredSlot], 1e-5f, "Reunion must restore archived lambda");
        assertEquals(-1, full.findArchiveSlot(2L, 2L), "Restored entry should leave archive");
    }

    @Test
    void uninjuredFeedingSpamDoesNotAddGraceOrCancelBurden() {
        FluctlightState s = new FluctlightState();
        s.bindPrimaryPartner(42L, 42L);
        s.findOrInsertSlot(42L, 42L, 0.70f);
        s.recordRescueWound(0.40f, 1, "Alex");
        assertEquals(0.40f, s.unhealedRescueDamage, 1e-6f);

        // Spam zero-heal or negligible-heal feeding
        for (int i = 0; i < 20; i++) {
            s.recordPartnerCare(0.0f, 1, "Alex");
            s.recordPartnerCare(0.005f, 1, "Alex");
        }
        assertEquals(0.0f, s.todayGrace, 1e-6f, "Zero-heal spam must not add todayGrace");
        assertEquals(0.40f, s.unhealedRescueDamage, 1e-6f, "Zero-heal spam must not clear rescue wound");
        assertEquals(0, s.helpedCount);
        assertEquals(1, s.factCount);

        // Real healing (0.40 HP restored) reduces wound at 1.0x and adds grace
        s.recordPartnerCare(0.40f, 1, "Alex");
        assertEquals(0.0f, s.unhealedRescueDamage, 1e-6f);
        assertEquals(0.40f, s.todayBurden, 1e-6f);
        assertEquals(0.32f, s.todayGrace, 1e-6f);
        assertEquals(1, s.helpedCount);
    }

    @Test
    void evaluateNightChoiceIsDeterministicRequiresTwoAvertNightsAndRunsOncePerDay() {
        FluctlightState a = new FluctlightState();
        FluctlightState b = new FluctlightState();
        for (FluctlightState s : new FluctlightState[]{a, b}) {
            s.initTemperament(0.6f, 0.7f, 0.5f, 0.35f);
            s.bindPrimaryPartner(7L, 7L);
            s.findOrInsertSlot(7L, 7L, 0.50f);
        }

        // Day 1: first heavy burden -> HESITATE (margin in [-0.05, 0.05]), never RELEASE
        a.todayBurden = 1.0f;
        b.todayBurden = 1.0f;
        NightChoiceOutcome day1A = FluctlightMath.evaluateNightChoice(a, 1L, 0.0f, "Steve");
        NightChoiceOutcome day1B = FluctlightMath.evaluateNightChoice(b, 1L, 0.0f, "Steve");
        assertEquals(NightChoiceOutcome.HESITATE, day1A);
        assertEquals(day1A, day1B);
        assertEquals(0, a.avertNights);
        assertFalse(a.bondReleased);

        // Same-day re-evaluation (bed skip / duplicate call) must be a strict no-op
        a.todayBurden = 1.0f;
        NightChoiceOutcome dup = FluctlightMath.evaluateNightChoice(a, 1L, 0.0f, "Steve");
        assertEquals(NightChoiceOutcome.HESITATE, dup);
        assertEquals(0, a.avertNights, "Same day must not mutate avertNights");
        assertEquals(1, a.totalCompanionDays, "Same day must not double-count companion days");

        // Day 2: sustained heavy burden -> AVERT #1 (still < 2 avertNights, never RELEASE)
        a.todayBurden = 1.0f;
        b.todayBurden = 1.0f;
        NightChoiceOutcome day2A = FluctlightMath.evaluateNightChoice(a, 2L, 0.0f, "Steve");
        NightChoiceOutcome day2B = FluctlightMath.evaluateNightChoice(b, 2L, 0.0f, "Steve");
        assertEquals(NightChoiceOutcome.AVERT, day2A);
        assertEquals(day2A, day2B);
        assertEquals(1, a.avertNights);
        assertFalse(a.bondReleased);

        // Day 3: still only 1 prior avert night -> AVERT #2, never RELEASE yet
        a.todayBurden = 1.0f;
        b.todayBurden = 1.0f;
        NightChoiceOutcome day3A = FluctlightMath.evaluateNightChoice(a, 3L, 0.0f, "Steve");
        NightChoiceOutcome day3B = FluctlightMath.evaluateNightChoice(b, 3L, 0.0f, "Steve");
        assertEquals(NightChoiceOutcome.AVERT, day3A);
        assertEquals(day3A, day3B);
        assertEquals(2, a.avertNights);
        assertFalse(a.bondReleased);

        // Day 4: now avertNights >= 2 -> RELEASE is unlocked and chosen deterministically
        a.todayBurden = 1.0f;
        b.todayBurden = 1.0f;
        NightChoiceOutcome day4A = FluctlightMath.evaluateNightChoice(a, 4L, 0.0f, "Steve");
        NightChoiceOutcome day4B = FluctlightMath.evaluateNightChoice(b, 4L, 0.0f, "Steve");
        assertEquals(NightChoiceOutcome.RELEASE, day4A);
        assertEquals(day4A, day4B);
        assertTrue(a.bondReleased);
        assertTrue(a.pendingFarewell);
        assertEquals(0.0f, a.partnerLambda(), 1e-6f);
        assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, a.rewardFreeze);
        assertEquals(a.rollingBurden, b.rollingBurden, 1e-6f);

        // Released bond halves positive direct credit on future rebonding
        a.addDirectCredit(7L, 7L, 0.0f, 0.40f);
        assertEquals(0.20f, a.directCredit[a.findSlot(7L, 7L)], 1e-6f);
    }

    @Test
    void targetRestingDistanceAlwaysStaysWithinSafeNonTeleportBounds() {
        FluctlightState s = new FluctlightState();
        s.bindPrimaryPartner(1L, 2L);
        int slot = s.findOrInsertSlot(1L, 2L, 0.0f);

        for (NightChoiceOutcome outcome : NightChoiceOutcome.values()) {
            s.nightOutcome = outcome.id();
            for (boolean released : new boolean[]{false, true}) {
                s.bondReleased = released;
                for (float l = -1.0f; l <= 1.0f; l += 0.25f) {
                    s.lambda[slot] = l;
                    float dist = s.targetRestingDistance();
                    assertTrue(dist >= 1.8f && dist <= 8.5f,
                            "Resting distance " + dist + " must stay in [1.8, 8.5] to avoid 12m teleport");
                }
            }
        }
    }

    @Test
    void shouldReturnOnPartnerCrisisRespectsLambdaAndAvertParity() {
        FluctlightState s = new FluctlightState();
        s.bindPrimaryPartner(5L, 6L);
        int slot = s.findOrInsertSlot(5L, 6L, 0.20f);
        assertFalse(FluctlightMath.shouldReturnOnPartnerCrisis(s, 1L, 10));

        s.lambda[slot] = 0.60f;
        s.nightOutcome = NightChoiceOutcome.HOLD.id();
        assertTrue(FluctlightMath.shouldReturnOnPartnerCrisis(s, 1L, 10));
        assertTrue(FluctlightMath.shouldReturnOnPartnerCrisis(s, 2L, 10));

        s.nightOutcome = NightChoiceOutcome.AVERT.id();
        assertTrue(FluctlightMath.shouldReturnOnPartnerCrisis(s, 2L, 10));  // (2+10)&1 == 0
        assertFalse(FluctlightMath.shouldReturnOnPartnerCrisis(s, 3L, 10)); // (3+10)&1 == 1
    }

    @Test
    void trialDeficitIsSeparatedFromBeaconDeficit() {
        FluctlightState s = new FluctlightState();
        s.beaconDeficit = 0.0f;
        s.trialDeficit = 0.80f;
        FluctlightMath.step(s, 0.0f, 0.0f, 0.5f, 0, new Random(19));
        assertEquals(0.80f, s.x, 1e-5f, "trialDeficit must contribute to x even when beaconDeficit is 0");
    }

    @Test
    void baldwinianInheritanceCopiesTemperamentOnly() {
        FluctlightState pA = new FluctlightState();
        FluctlightState pB = new FluctlightState();
        pA.initTemperament(0.8f, 0.9f, 0.7f, 0.8f);
        pB.initTemperament(0.6f, 0.7f, 0.5f, 0.6f);
        pA.findOrInsertSlot(1L, 1L, 0.95f);
        pA.fractureCount = 3;

        FluctlightState child = new FluctlightState();
        FluctlightState.inheritTemperament(pA, pB, child, new Random(123));
        assertTrue(child.temperamentInitialized);
        assertTrue(child.boldness >= 0.0f && child.boldness <= 1.0f);
        assertEquals(0, child.count, "Acquired lambda links must not be inherited");
        assertEquals(0, child.fractureCount, "Acquired fractures must not be inherited");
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

    @Test
    void repeatedHitsOnOneDayAreOneMemory() {
        FluctlightState s = new FluctlightState();
        s.recordEpisode(FactType.HEALED_WOUND, 1, "Alex", true);
        s.recordEpisode(FactType.STRUCK_BY_PARTNER, 1, "Alex", true);
        for (int i = 0; i < 20; i++) {
            s.recordRescueWound(0.05f, 2, "Alex");
        }
        assertEquals(3, s.factCount, "A long fight must not flush the older memories");
        assertEquals(3, s.lifeRecordCount);
        assertEquals(FactType.HEALED_WOUND.id(), s.factTypes[0]);
        assertEquals(FactType.RETURNED_TO_RESCUE.id(), s.factTypes[2]);

        // The same thing on another day is a new memory
        s.recordRescueWound(0.05f, 3, "Alex");
        assertEquals(4, s.lifeRecordCount);
        assertEquals(3, s.factCount);
        assertEquals(FactType.STRUCK_BY_PARTNER.id(), s.factTypes[0]);
    }

    @Test
    void commandLeaseExpiresOnlyAtItsDeadline() {
        FluctlightState s = new FluctlightState();
        assertFalse(s.isCommandExpired(1_000L), "0 means no deadline was set");
        s.cmdExpiryTick = 500L;
        assertFalse(s.isCommandExpired(499L));
        assertTrue(s.isCommandExpired(500L));
    }
}
