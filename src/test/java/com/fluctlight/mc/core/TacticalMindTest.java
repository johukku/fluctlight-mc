package com.fluctlight.mc.core;

import com.fluctlight.mc.core.mind.FireLane;
import com.fluctlight.mc.core.mind.FlankMemory;
import com.fluctlight.mc.core.mind.FlankMemory.Cause;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.MindDecision;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindMemory;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.MindPolicy;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.mind.Waypoint;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TacticalMindTest {
    private static final long FOE = 9L;
    private static final long GOLEM = 11L;

    // ---- Not shooting friends -------------------------------------------------------------------------

    private static boolean blocks(double px, double low, double pz) {
        return FireLane.isBlockedBy(0, 1.7, 0, 10, 1.0, 0, px, low, low + 1.8, pz);
    }

    @Test
    void theLaneWidensWithDistanceAndInaccuracy() {
        assertEquals(FireLane.HALF_WIDTH, FireLane.halfWidth(1.0, 6.0));
        assertTrue(FireLane.halfWidth(4.8, 6.0) > 1.2, "a crossbow bolt strays this far on the way");
        assertTrue(FireLane.halfWidth(4.8, 2.0) < FireLane.halfWidth(4.8, 6.0));
        assertTrue(FireLane.halfWidth(3.5, 12.0) > 1.0, "a snowball strays even farther");
        assertTrue(FireLane.halfWidth(6.0, 12.0, 0.6, true) > 0.6 + 0.0172275 * 12.0 * 6.0, "the careful leave nothing to chance");
        assertEquals(FireLane.halfWidth(6.0, 12.0), FireLane.halfWidth(6.0, 12.0, 0.6, false), "a slim friend changes nothing");
        assertTrue(FireLane.halfWidth(4.0, 6.0, 1.95, false) > FireLane.halfWidth(4.0, 6.0) + 0.6, "a ravager is broad");
        assertTrue(FireLane.halfWidth(15.0, 10.0) <= 1.5, "but nobody waits for a whole field to clear");
    }

    @Test
    void onlyWhoeverStandsBetweenShooterAndTargetIsInTheWay() {
        assertTrue(blocks(5, 0, 0));
        assertTrue(blocks(5, 0, 0.8));
        assertFalse(blocks(5, 0, 1.5), "beside the lane");
        assertFalse(blocks(-2, 0, 0), "behind the shooter");
        assertFalse(blocks(12, 0, 0), "behind the target");
        assertFalse(blocks(5, 5, 0), "on a roof above the lane");
        assertFalse(blocks(5, -4, 0), "in a pit below the lane");
    }

    @Test
    void steppingAsideReallyClearsTheLane() {
        for (double px = 1.0; px <= 6.0; px += 1.0) {
            for (double pz = -0.9; pz <= 0.9; pz += 0.3) {
                int side = FireLane.clearSide(0, 0, 10, 0, px, pz, 1);
                double step = FireLane.stepLength(0, 0, 10, 0, px, pz, side);
                Waypoint to = TacticalMind.sidestep(0, 0, 10, 0, side, step, new Waypoint());
                assertFalse(FireLane.isBlockedBy(to.x, 1.7, to.z, 10, 1, 0, px, 0, 1.8, pz),
                        "friend at " + px + ", " + pz + " still in the way from " + to.x + ", " + to.z);
            }
        }
    }

    @Test
    void theShorterWayAsideIsPreferred() {
        int left = FireLane.clearSide(0, 0, 10, 0, 5, 0.6, 1);
        assertEquals(-left, FireLane.clearSide(0, 0, 10, 0, 5, -0.6, 1));
        assertTrue(FireLane.stepLength(0, 0, 10, 0, 5, 0.6, left) <= FireLane.stepLength(0, 0, 10, 0, 5, 0.6, -left));
        assertEquals(-1, FireLane.clearSide(0, 0, 10, 0, 5, 0, -1), "dead center: as the shooter likes");
    }

    // ---- The second time is different -----------------------------------------------------------------

    @Test
    void aSingleFailureTurnsTheNextApproachToTheOtherSide() {
        FlankMemory m = new FlankMemory();
        assertEquals(1, m.choose(1, FOE, FOE, 0, 0, 0.0, 100));
        m.failed(Cause.WAY, 1, FOE, FOE, 0, 0, 0.0, 100);
        assertEquals(-1, m.choose(1, FOE, FOE, 1, 1, 0.2, 200));
        assertEquals(-1, m.choose(-1, FOE, FOE, 1, 1, 0.2, 200));
    }

    @Test
    void afterBothSidesFailedTheOlderFailureIsTriedAgain() {
        FlankMemory m = new FlankMemory();
        m.failed(Cause.WAY, 1, FOE, FOE, 0, 0, 0.0, 100);
        m.failed(Cause.WAY, -1, FOE, FOE, 0, 0, 0.0, 200);
        assertEquals(1, m.choose(1, FOE, FOE, 0, 0, 0.0, 300));
        assertEquals(1, m.choose(-1, FOE, FOE, 0, 0, 0.0, 300));
    }

    @Test
    void aWallIsForgottenElsewhereAndWithTime() {
        FlankMemory m = new FlankMemory();
        m.failed(Cause.WAY, 1, FOE, FOE, 0, 0, 0.0, 100);
        assertEquals(1, m.choose(1, FOE, FOE, 30, 0, 0.0, 200), "another place");
        assertEquals(1, m.choose(1, FOE, FOE, 0, 0, Math.PI, 200), "from the other direction");
        assertEquals(1, m.choose(1, FOE, FOE, 0, 0, 0.0, 100 + FlankMemory.LASTS), "a minute later");
        assertEquals(-1, m.choose(1, 77L, 77L, 0, 0, 0.0, 200), "the wall is there for everyone");
    }

    @Test
    void aShieldIsRememberedWithItsBearerWhereverTheyGo() {
        FlankMemory m = new FlankMemory();
        m.failed(Cause.GUARD, 1, FOE, FOE, 0, 0, 0.0, 100);
        assertTrue(m.isGuarded(FOE, FOE, 200));
        assertFalse(m.isGuarded(77L, 77L, 200));
        assertEquals(-1, m.choose(1, FOE, FOE, 50, 50, 2.0, 200));
        assertEquals(1, m.choose(1, 77L, 77L, 0, 0, 0.0, 200));
        assertFalse(m.isGuarded(FOE, FOE, 100 + FlankMemory.LASTS));
    }

    @Test
    void theOldestMemoryMakesRoomForAFifth() {
        FlankMemory m = new FlankMemory();
        for (int i = 0; i <= FlankMemory.CAPACITY; i++) {
            m.failed(Cause.WAY, 1, FOE, FOE, i * 100, 0, 0.0, 100 + i);
        }
        assertEquals(-1L, m.failedAt(1, FOE, FOE, 0, 0, 0.0, 200));
        assertEquals(101L, m.failedAt(1, FOE, FOE, 100, 0, 0.0, 200));
    }

    // ---- Pincer ---------------------------------------------------------------------------------------

    @Test
    void aloneItGoesStraightAhead() {
        assertEquals(0.7, TacticalMind.pincerAngle(0.7, new double[4], 0), 1e-9);
    }

    @Test
    void theSecondAttackerComesFromTheSideOrBehind() {
        double wanted = TacticalMind.pincerAngle(0.0, new double[]{0.0}, 1);
        assertTrue(Math.abs(TacticalMind.wrap(wanted)) >= Math.toRadians(90), "was " + Math.toDegrees(wanted));
        assertFalse(TacticalMind.onStation(0.0, wanted));
    }

    @Test
    void whoAlreadyStandsOppositeStaysThere() {
        assertTrue(TacticalMind.onStation(Math.PI, TacticalMind.pincerAngle(Math.PI, new double[]{0.0}, 1)));
    }

    @Test
    void theThirdAttackerTakesTheGapBetweenTheOtherTwo() {
        double wanted = TacticalMind.pincerAngle(0.3, new double[]{0.0, Math.PI}, 2);
        assertEquals(90.0, Math.abs(Math.toDegrees(TacticalMind.wrap(wanted))), 30.0);
    }

    @Test
    void theWayAroundKeepsItsDistanceAndItsSide() {
        for (int side = -1; side <= 1; side += 2) {
            double own = 0.0;
            int legs = 0;
            Waypoint wp = new Waypoint();
            while (!TacticalMind.onStation(own, Math.PI) && legs++ < 10) {
                TacticalMind.around(3, 4, own, Math.PI, side, 3.0, wp);
                assertEquals(3.0, Math.hypot(wp.x - 3, wp.z - 4), 1e-9);
                double next = TacticalMind.angleTo(3, 4, wp.x, wp.z);
                assertEquals(side, (int) Math.signum(TacticalMind.wrap(next - own)), "turned back");
                own = next;
            }
            assertTrue(legs <= 3);
        }
    }

    // ---- Patience -------------------------------------------------------------------------------------

    @Test
    void deepHatredDoesNotWaitAndNoGrudgeWaitsForever() {
        assertEquals(0, TacticalMind.stalkPatienceTicks(0.0f, -0.85f));
        assertEquals(60, TacticalMind.stalkPatienceTicks(1.0f, -0.4f));
        assertEquals(140, TacticalMind.stalkPatienceTicks(0.0f, -0.4f));
    }

    // ---- Running to someone strong --------------------------------------------------------------------

    private final FluctlightState self = new FluctlightState();
    private final MindPercept in = new MindPercept();
    private final MindMemory memory = new MindMemory(1);
    private final MindDecision out = new MindDecision();

    private void frightened(float boldness, float trust) {
        self.initTemperament(boldness, 0.5f, 0.3f, 0.5f);
        self.initialized = true;
        self.forceSetLambda(GOLEM, GOLEM, trust, trust);
        in.drive = IntentCommand.FLEE;
        in.threat.look(Sight.VISIBLE, FOE, FOE, 4, 0, 0, 0, 0, 100);
        in.protector.look(Sight.VISIBLE, GOLEM, GOLEM, 0, 0, 12, 0, 0, 100);
    }

    @Test
    void theTimidRunBehindTheStrongestFriendInsteadOfJustAway() {
        frightened(0.2f, 0.6f);
        MindPolicy.decide(in, self, memory, 100, out);
        assertEquals(MindIntent.RETREAT, out.intent);
        assertEquals(MindReason.SHELTERING_BEHIND, out.reason);
        assertTrue(Math.hypot(out.x - 0, out.z - 12) < 3.0);
        assertTrue(Math.hypot(out.x - 4, out.z) > Math.hypot(4, 12), "the friend stands between");
    }

    @Test
    void theBoldTheDistrustfulAndTheCutOffRunAway() {
        frightened(0.8f, 0.6f);
        MindPolicy.decide(in, self, memory, 100, out);
        assertNotEquals(MindReason.SHELTERING_BEHIND, out.reason);

        frightened(0.2f, 0.3f);
        MindPolicy.decide(in, self, memory, 100, out);
        assertNotEquals(MindReason.SHELTERING_BEHIND, out.reason);

        frightened(0.2f, 0.6f);
        in.protector.look(Sight.VISIBLE, GOLEM, GOLEM, 12, 0, 0, 0, 0, 100); // right behind the threat
        MindPolicy.decide(in, self, memory, 100, out);
        assertEquals(MindIntent.RETREAT, out.intent);
        assertNotEquals(MindReason.SHELTERING_BEHIND, out.reason);
        assertTrue(out.x < 0);
    }

    @Test
    void ifTheWayToTheFriendIsBlockedItRunsAwayInstead() {
        frightened(0.2f, 0.6f);
        MindPolicy.decide(in, self, memory, 100, out);
        in.reportResult(MindActionResult.BLOCKED);
        MindPolicy.decide(in, self, memory, 104, out);
        assertEquals(MindIntent.RETREAT, out.intent);
        assertNotEquals(MindReason.SHELTERING_BEHIND, out.reason);
    }

    @Test
    void theStrongTheNearAndTheTrustedAreWorthMore() {
        float golem = TacticalMind.protectorScore(0.6f, 1.0f, 1.0f, 8);
        assertTrue(golem > TacticalMind.protectorScore(0.6f, 0.1f, 1.0f, 8));
        assertTrue(golem > TacticalMind.protectorScore(0.6f, 1.0f, 1.0f, 15));
        assertTrue(golem > TacticalMind.protectorScore(0.4f, 1.0f, 1.0f, 8));
        assertEquals(0.0f, TacticalMind.protectorScore(0.35f, 1.0f, 1.0f, 8));
        assertEquals(0.0f, TacticalMind.protectorScore(0.6f, 1.0f, 0.2f, 8), "half dead itself");
    }
}
