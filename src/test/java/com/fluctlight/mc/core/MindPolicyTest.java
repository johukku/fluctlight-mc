package com.fluctlight.mc.core;

import com.fluctlight.mc.core.mind.CompanionScene;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.MindDecision;
import com.fluctlight.mc.core.mind.MindGaze;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindMemory;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.MindPolicy;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.mind.PathBudgetQueue;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.ProgressTracker;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.core.mind.Startle;
import com.fluctlight.mc.core.mind.WarpRules;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MindPolicyTest {
    private static final long OWNER = 7L;
    private static final long STRANGER = 8L;
    private static final long FOE = 9L;

    /** One animal at the origin, without a world. */
    private static final class Animal {
        final FluctlightState state = new FluctlightState();
        final MindPercept in = new MindPercept();
        final MindMemory memory;
        final MindDecision out = new MindDecision();

        Animal(int seed, float boldness, float warmth, float curiosity, float will) {
            memory = new MindMemory(seed);
            state.initTemperament(boldness, warmth, curiosity, will);
            state.initialized = true;
            in.canStroll = true;
        }

        static Animal pet(float lambda) {
            return pet(0.6f, 0.6f, 0.3f, 0.6f, lambda);
        }

        static Animal pet(float boldness, float warmth, float curiosity, float will, float lambda) {
            Animal a = new Animal(1, boldness, warmth, curiosity, will);
            a.in.tame = true;
            a.state.bindPrimaryPartner(OWNER, OWNER);
            a.state.forceSetLambda(OWNER, OWNER, lambda, lambda);
            return a;
        }

        Animal seesOwner(double x, double z, long now) {
            in.partner.look(Sight.VISIBLE, OWNER, OWNER, x, 0, z, 0, 0, now);
            return this;
        }

        Animal losesOwner(long now) {
            in.partner.look(Sight.HIDDEN, OWNER, OWNER, 0, 0, 0, 0, 0, now);
            return this;
        }

        Animal seesThreat(double x, double z, long now) {
            in.threat.look(Sight.VISIBLE, FOE, FOE, x, 0, z, 0, 0, now);
            return this;
        }

        MindDecision think(long now) {
            MindPolicy.decide(in, state, memory, now, out);
            return out;
        }

        MindDecision after(MindActionResult result, long now) {
            in.reportResult(result);
            return think(now);
        }
    }

    // ---- Losing sight ---------------------------------------------------------------------------------

    @Test
    void searchesWhereThePartnerWasLastSeenAndNeverLearnsTheTruePosition() {
        Animal a = Animal.pet(0.6f);
        a.seesOwner(12, 0, 100).think(100);
        assertEquals(MindIntent.FOLLOW, a.out.intent);

        // The owner runs behind a wall to (40, 40). The sense passes that along with HIDDEN: it must be dropped.
        a.in.partner.look(Sight.HIDDEN, OWNER, OWNER, 40, 0, 40, 1, 1, 130);
        MindDecision d = a.think(130);
        assertEquals(MindIntent.SEARCH_LAST_SEEN, d.intent);
        assertEquals(MindReason.PARTNER_OUT_OF_SIGHT, d.reason);
        assertEquals(12.0, d.x, 1e-9);
        assertEquals(0.0, d.z, 1e-9);
        assertEquals(OWNER, d.targetMost);
    }

    @Test
    void searchVisitsNearbyPlacesThenGivesUpWithoutFollowing() {
        Animal a = Animal.pet(0.6f);
        a.seesOwner(12, 0, 100).think(100);
        a.losesOwner(110);
        Set<MindReason> reasons = EnumSet.noneOf(MindReason.class);
        long gaveUpAt = -1L;
        for (long now = 110; now < 1200; now += 10) {
            MindDecision d = a.out.hasDestination && a.out.intent == MindIntent.SEARCH_LAST_SEEN
                    ? a.after(MindActionResult.SUCCEEDED, now) : a.think(now);
            reasons.add(d.reason);
            assertNotEquals(MindIntent.FOLLOW, d.intent);
            if (d.hasDestination) {
                assertTrue(Math.hypot(d.x - 12, d.z) <= 8.0, "must stay around the last seen place");
            }
            if (d.reason == MindReason.SEARCH_GIVEN_UP && gaveUpAt < 0L) {
                gaveUpAt = now;
            }
        }
        assertTrue(reasons.contains(MindReason.LOOKING_AROUND));
        assertTrue(gaveUpAt > 110L);

        // Seeing the owner again ends the search at once
        assertEquals(MindIntent.FOLLOW, a.seesOwner(15, 0, 1200).think(1200).intent);
    }

    @Test
    void unknownSightNeitherLosesNorFindsAnyone() {
        Sighting s = new Sighting();
        s.look(Sight.UNKNOWN, OWNER, OWNER, 5, 0, 5, 0, 0, 10);
        assertFalse(s.known(), "no raycast, no knowledge");

        s.look(Sight.VISIBLE, OWNER, OWNER, 5, 0, 5, 0, 0, 20);
        s.look(Sight.UNKNOWN, OWNER, OWNER, 99, 0, 99, 0, 0, 30);
        assertTrue(s.visible());
        assertEquals(5.0, s.x, 1e-9);
        assertEquals(20L, s.knownAt);
    }

    @Test
    void hearingIsCoarseAndNeverOverridesSight() {
        Sighting s = new Sighting();
        s.hear(OWNER, OWNER, 10.4, 64, 1.2, 10);
        assertTrue(s.known());
        assertFalse(s.visible());
        assertNotEquals(10.4, s.x, 1e-6);
        assertTrue(Math.abs(s.x - 10.4) <= Sighting.HEARING_CELL);

        s.look(Sight.VISIBLE, OWNER, OWNER, 1, 64, 1, 0, 0, 20);
        s.hear(OWNER, OWNER, 10.4, 64, 1.2, 21);
        assertEquals(1.0, s.x, 1e-9);
    }

    @Test
    void anotherPersonDoesNotInheritTheLastKnownPosition() {
        Sighting s = new Sighting();
        s.look(Sight.VISIBLE, OWNER, OWNER, 5, 0, 5, 0, 0, 20);
        s.look(Sight.HIDDEN, STRANGER, STRANGER, 50, 0, 50, 0, 0, 30);
        assertFalse(s.known());
    }

    @Test
    void anOldLookIsNoLongerSeeingHoweverLongTheServerOwesTheNextOne() {
        Sighting s = new Sighting();
        s.look(Sight.VISIBLE, OWNER, OWNER, 5, 0, 5, 0.2, 0, 100);
        s.look(Sight.UNKNOWN, OWNER, OWNER, 99, 0, 99, 0, 0, 100 + Sighting.STALE_AFTER);
        assertTrue(s.visible());
        s.look(Sight.UNKNOWN, OWNER, OWNER, 99, 0, 99, 0, 0, 101 + Sighting.STALE_AFTER);
        assertFalse(s.visible(), "without a raycast for this long nobody is in sight");
        assertTrue(s.known());
        assertEquals(5.0, s.x, 1e-9, "the refused look must not have told the real position");
        assertEquals(100L, s.seenAt);
    }

    @Test
    void positionsBetweenTwoLooksAreExpectedFromTheLastOneAlone() {
        Sighting s = new Sighting();
        s.look(Sight.VISIBLE, OWNER, OWNER, 5, 0, 5, 0.2, -0.1, 100);
        assertEquals(6.0, s.expectedX(105), 1e-9);
        assertEquals(4.5, s.expectedZ(105), 1e-9);
        assertEquals(s.expectedX(110), s.expectedX(139), 1e-9, "foresight is short");
        assertTrue(s.seenWithin(112, 12));
        assertFalse(s.seenWithin(113, 12));

        Sighting copy = new Sighting();
        copy.copyFrom(s);
        assertEquals(100L, copy.seenAt, "a copied look does not become younger");
        assertEquals(100L, copy.knownAt);

        s.look(Sight.HIDDEN, OWNER, OWNER, 0, 0, 0, 0, 0, 106);
        assertEquals(5.0, s.expectedX(106), 1e-9, "out of sight: only the last seen place remains");
        assertFalse(s.seenWithin(106, 12));
    }

    // ---- Blocked ways ---------------------------------------------------------------------------------

    @Test
    void blockedWayMeansWaitingWatchingAndTryingAgain() {
        Animal a = Animal.pet(0.6f);
        a.seesOwner(12, 0, 100).think(100);
        assertEquals(MindIntent.FOLLOW, a.out.intent);

        MindDecision d = a.seesOwner(12, 0, 110).after(MindActionResult.BLOCKED, 110);
        assertEquals(MindIntent.WAIT_BLOCKED, d.intent);
        assertEquals(MindReason.NO_WAY_THROUGH, d.reason);
        assertFalse(d.hasDestination, "waits instead of running into the wall");

        int wait = MindPolicy.blockedWaitTicks(a.state, 1);
        assertEquals(MindIntent.WAIT_BLOCKED, a.seesOwner(12, 0, 109 + wait).think(109 + wait).intent);
        assertEquals(MindIntent.FOLLOW, a.seesOwner(12, 0, 110 + wait).think(110 + wait).intent);
        assertTrue(MindPolicy.blockedWaitTicks(a.state, 2) > wait, "patience grows with every failure");
    }

    @Test
    void waitingForTheServerBudgetIsNotAFailure() {
        Animal a = Animal.pet(0.6f);
        a.seesOwner(12, 0, 100).think(100);
        for (long now = 102; now < 400; now += 2) {
            for (MindActionResult r : new MindActionResult[]{
                    MindActionResult.BUDGET_WAIT, MindActionResult.RUNNING, MindActionResult.CANCELLED}) {
                MindDecision d = a.seesOwner(12, 0, now).after(r, now);
                assertEquals(MindIntent.FOLLOW, d.intent);
                assertTrue(d.hasDestination);
            }
        }
    }

    @Test
    void blockedRescuePausesBrieflyAndResumes() {
        Animal a = Animal.pet(0.6f);
        a.in.scene = CompanionScene.RESCUE;
        assertEquals(MindIntent.RESCUE, a.seesOwner(6, 0, 100).think(100).intent);
        assertTrue(a.out.firm);
        assertEquals(MindIntent.WAIT_BLOCKED, a.after(MindActionResult.BLOCKED, 104).intent);
        assertEquals(MindIntent.RESCUE, a.think(134).intent);
    }

    @Test
    void pathBudgetIsSharedFairlyAndNeverExceeded() {
        PathBudgetQueue queue = new PathBudgetQueue(2);
        int[] granted = new int[12];
        for (long tick = 0; tick < 600; tick++) { // well past the longest handicap
            queue.beginTick(tick);
            for (int id = 0; id < granted.length; id++) {
                if (queue.request(id, id < 6 ? PathLane.URGENT : PathLane.AMBIENT)) {
                    granted[id]++;
                }
            }
            assertTrue(queue.usedThisTick() <= 2);
        }
        for (int id = 0; id < granted.length; id++) {
            assertTrue(granted[id] > 0, "mob " + id + " starved");
        }
        assertTrue(granted[5] > granted[11], "urgent requests go first");
    }

    /** Lets many mobs ask again and again in the same lane, each every {@code askEvery} ticks. */
    private static int[] serve(PathBudgetQueue queue, int mobs, int ticks, int askEvery, PathLane lane) {
        int[] granted = new int[mobs];
        for (long tick = 0; tick < ticks; tick++) {
            queue.beginTick(tick);
            for (int id = 0; id < mobs; id++) {
                if ((tick + id) % askEvery == 0 && queue.request(id, lane)) {
                    granted[id]++;
                }
            }
            assertTrue(queue.usedThisTick() <= 2);
        }
        return granted;
    }

    private static void assertNobodyStarved(int[] granted) {
        for (int id = 0; id < granted.length; id++) {
            assertTrue(granted[id] > 0, "mob " + id + " starved");
        }
    }

    @Test
    void strollersAloneDoNotStarveEachOther() {
        int[] granted = serve(new PathBudgetQueue(2), 12, 240, 1, PathLane.AMBIENT);
        assertNobodyStarved(granted);
        int total = 0;
        for (int g : granted) {
            assertTrue(g >= 10, "a turn is due about every 12 ticks");
            total += g;
        }
        assertTrue(total <= 240, "one token per tick stays free for those who need it more");
    }

    @Test
    void moreThanSixtyFourWaitingMobsAreAllServed() {
        for (PathLane lane : PathLane.values()) {
            assertNobodyStarved(serve(new PathBudgetQueue(2), 200, 900, 1, lane));
        }
    }

    @Test
    void aRequestKeepsItsPlaceWhenItsReservationWasMissed() {
        // The goal selector asks only every second tick: half of all reservations meet a mob that is not asking
        assertNobodyStarved(serve(new PathBudgetQueue(2), 100, 900, 2, PathLane.AMBIENT));

        PathBudgetQueue queue = new PathBudgetQueue(2);
        queue.beginTick(0);
        assertTrue(queue.request(1, PathLane.AMBIENT));
        assertFalse(queue.request(2, PathLane.AMBIENT));
        queue.beginTick(1); // reserved for 2, who is in mid-air
        assertFalse(queue.request(3, PathLane.AMBIENT), "a reserved token counts as spent");
        queue.beginTick(2);
        assertFalse(queue.request(3, PathLane.AMBIENT), "2 still waits longer");
        assertTrue(queue.request(2, PathLane.AMBIENT));
    }

    @Test
    void someoneWhoStoppedAskingDoesNotBlockTheOthers() {
        PathBudgetQueue queue = new PathBudgetQueue(2);
        queue.beginTick(0);
        for (int id = 0; id < 10; id++) {
            queue.request(id, PathLane.AMBIENT);
        }
        int granted = 0;
        for (long tick = 1; tick <= 60; tick++) {
            queue.beginTick(tick);
            granted += queue.request(99, PathLane.AMBIENT) ? 1 : 0;
        }
        assertTrue(granted >= 30, "granted only " + granted);
    }

    @Test
    void strollersNeverTakeTheLastTokenFromSomeoneInNeed() {
        PathBudgetQueue queue = new PathBudgetQueue(2);
        for (long tick = 0; tick < 100; tick++) {
            queue.beginTick(tick);
            for (int id = 0; id < 20; id++) {
                queue.request(id, PathLane.AMBIENT);
            }
            assertTrue(queue.request(500, PathLane.URGENT), "tick " + tick);
        }
    }

    @Test
    void standingStillWhileWalkingIsNoticed() {
        ProgressTracker p = new ProgressTracker();
        p.issued(0, 0, 0, 10, 100);
        assertFalse(p.stalled(0.1, 0, 0, 120));
        assertTrue(p.stalled(0.1, 0, 0, 140));
        p.issued(0, 0, 0, 10, 200);
        assertFalse(p.stalled(3, 0, 0, 240));
        assertTrue(p.gained(7));
        assertFalse(p.gained(9.5));
    }

    // ---- Letting go -----------------------------------------------------------------------------------

    @Test
    void releasedAnimalLivesOnItsOwn() {
        Animal a = Animal.pet(0.2f);
        a.state.bondReleased = true;
        a.in.hasHome = true;
        a.in.homeX = 2;
        Set<MindIntent> seen = EnumSet.noneOf(MindIntent.class);
        double[] ownerX = {30, 14, 8, 6, 20};
        for (long now = 100; now < 6100; now += 10) {
            double x = ownerX[(int) (now / 500 % ownerX.length)];
            a.in.partnerMoving = now % 1000 < 500;
            a.in.night = now % 2000 < 1000;
            if (now % 700 < 350) {
                a.seesOwner(x, 0, now);
            } else {
                a.losesOwner(now);
            }
            MindDecision d = a.think(now);
            seen.add(d.intent);
            if (d.roam) {
                assertEquals(2.0, d.x, 1e-9, "strolls around its own territory, not around the owner");
            }
        }
        assertEquals(EnumSet.of(MindIntent.INDEPENDENT_LIFE), seen);
    }

    @Test
    void releasedAnimalKeepsAwayButDoesNotDefendOrApproachItsFormerPartner() {
        Animal a = Animal.pet(0.5f);
        a.state.bondReleased = true;
        assertEquals(MindIntent.KEEP_DISTANCE, a.seesOwner(2, 0, 100).think(100).intent);

        a.seesOwner(9, 0, 110);
        a.in.threatOnWard = true;
        a.in.threatHarmedWard = true;
        a.in.canFight = true;
        a.seesThreat(11, 0, 110);
        assertEquals(MindIntent.INDEPENDENT_LIFE, a.think(110).intent);

        a.in.focusIsPartner = true;
        for (IntentCommand drive : new IntentCommand[]{IntentCommand.SHARE_OR_APPROACH, IntentCommand.STALK_AND_BETRAY,
                IntentCommand.PROTECT_ALLY, IntentCommand.INVESTIGATE_CURIOSITY}) {
            a.in.drive = drive;
            assertEquals(MindIntent.INDEPENDENT_LIFE, a.think(120).intent, drive.name());
        }
    }

    @Test
    void lettingGoEndsAWalkAfterTheOwnerWithTheNextThought() {
        for (boolean searching : new boolean[]{false, true}) {
            Animal a = Animal.pet(0.6f);
            assertEquals(MindIntent.FOLLOW, a.seesOwner(14, 0, 100).think(100).intent);
            if (searching) {
                a.losesOwner(110);
                assertEquals(MindIntent.SEARCH_LAST_SEEN, a.think(110).intent);
            }
            a.state.bondReleased = true;
            for (long now = 111; now < 400; now += 10) {
                MindDecision d = a.think(now);
                assertNotEquals(MindIntent.FOLLOW, d.intent);
                assertNotEquals(MindIntent.SEARCH_LAST_SEEN, d.intent);
                assertFalse(d.hasDestination && Math.abs(d.x - 14) < 4.0, "no way leads to the former owner");
            }
        }
    }

    @Test
    void aReleasedAnimalMayNeitherFollowNorWarpWhateverElseHolds() {
        assertTrue(WarpRules.mayFollowOwner(false));
        assertFalse(WarpRules.mayFollowOwner(true));
        for (double distance = 0; distance < 200; distance += 4) {
            for (Sight sight : Sight.values()) {
                for (float lambda : new float[]{-1.0f, 0.0f, 0.5f, 1.0f}) {
                    assertFalse(WarpRules.mayWarp(distance * distance, sight, lambda, true, false));
                }
            }
        }
    }

    @Test
    void ownerTeleportIsOnlyAnInsuranceForBondedCompanions() {
        double near = 13 * 13;
        double far = 25 * 25;
        double lost = 33 * 33;
        assertFalse(WarpRules.mayWarp(near, Sight.HIDDEN, 0.6f, false, false), "vanilla's 12 m warp is gone");
        assertFalse(WarpRules.mayWarp(far, Sight.VISIBLE, 0.6f, false, false));
        assertFalse(WarpRules.mayWarp(far, Sight.UNKNOWN, 0.6f, false, false), "no raycast, no warp");
        assertTrue(WarpRules.mayWarp(far, Sight.HIDDEN, 0.6f, false, false));
        assertTrue(WarpRules.mayWarp(lost, Sight.VISIBLE, 0.6f, false, false));
        assertFalse(WarpRules.mayWarp(lost, Sight.HIDDEN, 0.6f, true, false), "released: never");
        assertFalse(WarpRules.mayWarp(lost, Sight.HIDDEN, 0.6f, false, true), "distance it chose itself");
        assertFalse(WarpRules.mayWarp(lost, Sight.HIDDEN, 0.1f, false, false), "no bond");
        assertTrue(WarpRules.isDeliberate(MindIntent.FAREWELL));
        assertTrue(WarpRules.isDeliberate(MindIntent.INDEPENDENT_LIFE));
        assertTrue(WarpRules.isDeliberate(MindIntent.KEEP_DISTANCE));
        assertFalse(WarpRules.isDeliberate(MindIntent.FOLLOW));
    }

    // ---- Vanilla first --------------------------------------------------------------------------------

    @Test
    void bodilyDangerYieldsAtOnceEvenInTheMiddleOfAScene() {
        for (CompanionScene scene : CompanionScene.values()) {
            for (int danger = 0; danger < 4; danger++) {
                Animal a = Animal.pet(0.6f);
                a.in.scene = scene;
                a.seesOwner(12, 0, 100).seesThreat(3, 0, 100);
                assertFalse(a.think(100).yields());
                a.in.burning = danger == 0;
                a.in.inLava = danger == 1;
                a.in.suffocating = danger == 2;
                a.in.hurtBySurroundings = danger == 3;
                MindDecision d = a.think(101);
                assertTrue(d.yields());
                assertEquals(MindReason.BODY_DANGER, d.reason);
                assertFalse(d.firm);
                assertFalse(d.hasDestination);
            }
        }
    }

    @Test
    void ordersBreedingAndWorkBelongToVanilla() {
        Animal a = Animal.pet(0.6f);
        a.in.scene = CompanionScene.RESCUE;
        a.seesOwner(12, 0, 100);
        a.in.orderedToSit = true;
        assertEquals(MindReason.OWNER_HOLD, a.think(100).reason);
        a.in.orderedToSit = false;
        a.in.leashed = true;
        assertEquals(MindReason.OWNER_HOLD, a.think(101).reason);
        a.in.leashed = false;
        a.in.riding = true;
        assertEquals(MindReason.OWNER_HOLD, a.think(102).reason);
        a.in.riding = false;
        a.in.inLove = true;
        assertEquals(MindReason.BREEDING, a.think(103).reason);
        a.in.inLove = false;
        a.in.vanillaDuty = true;
        assertEquals(MindReason.VANILLA_DUTY, a.think(104).reason);
        assertTrue(a.out.yields());
        a.in.vanillaDuty = false;
        assertEquals(MindIntent.RESCUE, a.think(105).intent);
    }

    /**
     * The check right before a bodily command must know every reason for which the mind itself steps aside;
     * otherwise the last decision would go on until the next thought.
     */
    @Test
    void theCheckBeforeEveryCommandAgreesWithTheMind() throws IllegalAccessException, NoSuchFieldException {
        String[] holds = {"burning", "inLava", "suffocating", "hurtBySurroundings",
                "orderedToSit", "leashed", "riding", "inLove", "vanillaDuty"};
        for (CompanionScene scene : CompanionScene.values()) {
            for (String hold : holds) {
                Animal a = Animal.pet(0.6f);
                a.in.scene = scene;
                a.seesOwner(12, 0, 100).seesThreat(3, 0, 100);
                assertFalse(a.think(100).yields());
                assertFalse(a.in.mustYield());

                Field f = MindPercept.class.getField(hold);
                f.setBoolean(a.in, true);
                assertTrue(a.in.mustYield(), hold);
                assertTrue(a.think(101).yields(), hold + " during " + scene);
                f.setBoolean(a.in, false);
                assertFalse(a.in.mustYield(), hold);
            }
        }
    }

    @Test
    void theOneToAttackIsFixedWhenTheDecisionIsMade() {
        Animal a = Animal.pet(0.9f, 0.5f, 0.3f, 0.6f, 0.6f);
        a.in.canFight = true;
        a.in.threatOnWard = true;
        a.in.threatHarmedWard = true;
        MindDecision d = a.seesOwner(3, 0, 100).seesThreat(5, 0, 100).think(100);
        assertTrue(d.engage);
        assertEquals(FOE, d.engageMost);

        // The senses turn to someone else before the next thought: the bite still belongs to the first one
        a.in.threat.look(Sight.VISIBLE, STRANGER, STRANGER, 4, 0, 0, 0, 0, 102);
        assertEquals(FOE, d.engageMost);
        assertEquals(FOE, d.engageLeast);

        a.in.threat.forget();
        a.in.threatOnWard = false;
        a.in.threatHarmedWard = false;
        assertFalse(a.think(110).engage);
        assertEquals(0L, a.out.engageMost);
    }

    // ---- Temperament ----------------------------------------------------------------------------------

    @Test
    void theBoldShieldAndTheTimidShelterBehind() {
        Animal bold = Animal.pet(0.9f, 0.5f, 0.3f, 0.6f, 0.6f);
        Animal timid = Animal.pet(0.05f, 0.5f, 0.3f, 0.6f, 0.6f);
        for (Animal a : new Animal[]{bold, timid}) {
            a.seesOwner(4, 0, 100).seesThreat(10, 0, 100);
            a.in.threatOnWard = true;
            a.think(100);
        }
        assertEquals(MindIntent.GUARD, bold.out.intent);
        assertEquals(MindReason.SHIELDING, bold.out.reason);
        assertTrue(bold.out.x > 4, "between the owner and the danger");
        assertEquals(MindReason.SHELTERING_BEHIND, timid.out.reason);
        assertTrue(timid.out.x < 4, "the owner between itself and the danger");
    }

    @Test
    void theTimidRetreatFromWhatTheBoldIgnore() {
        Animal bold = new Animal(1, 0.9f, 0.5f, 0.3f, 0.5f);
        Animal timid = new Animal(1, 0.1f, 0.5f, 0.3f, 0.5f);
        bold.seesThreat(5, 0, 100).think(100);
        timid.seesThreat(5, 0, 100).think(100);
        assertNotEquals(MindIntent.RETREAT, bold.out.intent);
        assertEquals(MindIntent.RETREAT, timid.out.intent);
        assertTrue(timid.out.x < 0, "away from it");
        assertTrue(MindPolicy.dangerRadius(timid.state) > MindPolicy.dangerRadius(bold.state));

        // With every way blocked it stands and faces the danger instead of trembling against a wall
        for (int i = 1; i <= 3; i++) {
            timid.seesThreat(5, 0, 100 + i).after(MindActionResult.BLOCKED, 100 + i);
        }
        assertEquals(MindReason.CORNERED, timid.out.reason);
        assertEquals(MindGaze.THREAT, timid.out.gaze);
    }

    @Test
    void theCuriousVisitAndTheIndifferentDoNot() {
        Animal curious = new Animal(1, 0.6f, 0.5f, 0.95f, 0.5f);
        Animal dull = new Animal(1, 0.6f, 0.5f, 0.05f, 0.5f);
        int visits = 0;
        int strolls = 0;
        int dullStrolls = 0;
        for (long now = 100; now < 4100; now += 10) {
            for (Animal a : new Animal[]{curious, dull}) {
                a.in.person.look(Sight.VISIBLE, STRANGER, STRANGER, 8, 0, 0, 0, 0, now);
                int serial = a.out.serial;
                MindDecision d = a.out.roam ? a.after(MindActionResult.SUCCEEDED, now) : a.think(now);
                boolean fresh = d.serial != serial;
                if (a == curious) {
                    visits += fresh && d.intent == MindIntent.INVESTIGATE ? 1 : 0;
                    strolls += fresh && d.roam ? 1 : 0;
                } else {
                    assertNotEquals(MindIntent.INVESTIGATE, d.intent);
                    dullStrolls += fresh && d.roam ? 1 : 0;
                }
            }
        }
        assertTrue(visits > 0);
        assertTrue(strolls > dullStrolls, strolls + " vs " + dullStrolls);
    }

    @Test
    void theStubbornSearchLongerAndRetrySooner() {
        FluctlightState stubborn = new FluctlightState();
        stubborn.initTemperament(0.5f, 0.5f, 0.5f, 0.95f);
        FluctlightState meek = new FluctlightState();
        meek.initTemperament(0.5f, 0.5f, 0.5f, 0.05f);
        assertTrue(MindPolicy.searchPatienceTicks(stubborn) > 2 * MindPolicy.searchPatienceTicks(meek));
        assertTrue(MindPolicy.blockedWaitTicks(stubborn, 1) < MindPolicy.blockedWaitTicks(meek, 1));
    }

    @Test
    void warmthAndBondSetTheComfortDistance() {
        Animal warm = Animal.pet(0.5f, 0.95f, 0.3f, 0.5f, 0.8f);
        Animal cold = Animal.pet(0.5f, 0.05f, 0.3f, 0.5f, 0.1f);
        assertTrue(MindPolicy.comfortDistance(warm.state) + 1.5f < MindPolicy.comfortDistance(cold.state));
        // The same 6.5 m are too far for the one and fine for the other
        assertEquals(MindIntent.FOLLOW, warm.seesOwner(6.5, 0, 100).think(100).intent);
        assertNotEquals(MindIntent.FOLLOW, cold.seesOwner(6.5, 0, 100).think(100).intent);
    }

    @Test
    void weaponReactionPassesThroughTheMind() {
        Animal a = Animal.pet(0.6f);
        a.seesOwner(3, 0, 100);
        a.in.startle = Startle.TIMID;
        a.in.startleUntil = 112;
        assertEquals(MindReason.WEAPON_TIMID, a.think(100).reason);
        assertEquals(MindGaze.LOWERED, a.out.gaze);
        assertNotEquals(MindReason.WEAPON_TIMID, a.think(112).reason);
    }

    @Test
    void equalInputsGiveEqualDecisions() {
        Animal a = Animal.pet(0.5f);
        Animal b = Animal.pet(0.5f);
        for (long now = 100; now < 3000; now += 10) {
            for (Animal x : new Animal[]{a, b}) {
                x.seesOwner(3 + now / 200 % 9, 1, now).think(now);
            }
            assertEquals(a.out.intent, b.out.intent);
            assertEquals(a.out.x, b.out.x);
            assertEquals(a.out.gaze, b.out.gaze);
        }
    }

    // ---- The math core stays clean --------------------------------------------------------------------

    @Test
    void decidingNeverWritesTheRelationship() throws IllegalAccessException {
        Animal acting = Animal.pet(0.6f);
        Animal control = Animal.pet(0.6f);
        assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, acting.state.rewardFreeze);
        Random dice = new Random(5);
        MindActionResult[] results = MindActionResult.values();
        IntentCommand[] drives = IntentCommand.values();
        CompanionScene[] scenes = CompanionScene.values();
        Random stepA = new Random(9);
        Random stepB = new Random(9);
        for (long now = 100; now < 4100; now += 10) {
            acting.in.drive = drives[dice.nextInt(drives.length)];
            acting.in.scene = dice.nextInt(4) == 0 ? scenes[dice.nextInt(scenes.length)] : CompanionScene.NONE;
            acting.in.focusIsPartner = dice.nextBoolean();
            acting.in.threatOnWard = dice.nextBoolean();
            acting.in.burning = dice.nextInt(20) == 0;
            acting.in.hp = dice.nextFloat();
            acting.seesOwner(dice.nextInt(20), 0, now);
            if (dice.nextBoolean()) {
                acting.losesOwner(now);
            }
            if (dice.nextInt(3) == 0) {
                acting.seesThreat(dice.nextInt(16), 3, now);
            }
            acting.after(results[dice.nextInt(results.length)], now);
            assertSameState(control.state, acting.state);

            // Learning goes on identically, during and after the reward freeze
            FluctlightMath.step(acting.state, 0.2f, 0.0f, 0.5f, 0, stepA);
            FluctlightMath.step(control.state, 0.2f, 0.0f, 0.5f, 0, stepB);
            assertSameState(control.state, acting.state);
        }
    }

    private static void assertSameState(Object expected, Object actual) throws IllegalAccessException {
        for (Field f : expected.getClass().getFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            Object e = f.get(expected);
            Object a = f.get(actual);
            if (e != null && e.getClass().isArray()) {
                for (int i = 0; i < Array.getLength(e); i++) {
                    assertEquals(Array.get(e, i), Array.get(a, i), f.getName() + "[" + i + "]");
                }
            } else if (e != null && e.getClass().getPackageName().startsWith("com.fluctlight") && !e.getClass().isEnum()) {
                assertSameState(e, a);
            } else {
                assertEquals(e, a, f.getName());
            }
        }
    }

    @Test
    void theBudgetMayGrowAndShrinkFromTheNextTickOn() {
        PathBudgetQueue queue = new PathBudgetQueue(2);
        long tick = 0;
        for (int capacity : new int[]{2, 6, 12, 1, 2}) {
            queue.setCapacity(capacity);
            for (int i = 0; i < 5; i++) {
                queue.beginTick(++tick);
                int granted = 0;
                for (int id = 0; id < 40; id++) {
                    granted += queue.request(id, PathLane.URGENT) ? 1 : 0;
                }
                assertEquals(capacity, granted, "capacity " + capacity);
                assertEquals(capacity, queue.usedThisTick());
            }
        }
    }

    @Test
    void aRaisedBudgetDoesNotReachIntoTheRunningTick() {
        PathBudgetQueue queue = new PathBudgetQueue(1);
        queue.beginTick(0);
        queue.setCapacity(5);
        assertTrue(queue.request(1, PathLane.URGENT));
        assertFalse(queue.request(2, PathLane.URGENT));
        queue.beginTick(1);
        assertTrue(queue.request(2, PathLane.URGENT));
        assertTrue(queue.request(3, PathLane.URGENT));
    }
}
