package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightState;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class EscapeMemoryTest {
    private static final int WORLD = 1;
    private final EscapeMemory memory = new EscapeMemory();
    private final EscapeTracker tracker = new EscapeTracker();

    /** Through a gap at (8, 0) to safety at (14, 0), away from a danger in the west. */
    private void learn(boolean witnessed, long now) {
        memory.learn(WORLD, 8, 64, 0, 14, 64, 0, witnessed, now);
    }

    private EscapeMemory.Route recall(long now) {
        return memory.recall(WORLD, 0, 64, 0, -6, 0, now);
    }

    // ---- Learning -------------------------------------------------------------------------------------

    @Test
    void aCornerWithTheDangerStillInFrontIsNoWayOut() {
        tracker.flee(0, 0, 0L);
        for (long now = 10L; now <= 500L; now += 10L) {
            tracker.stillInDanger(now);
            assertFalse(tracker.settle(WORLD, 14, 64, 0, memory, now));
        }
        assertTrue(tracker.settle(WORLD, 14, 64, 0, memory, 540L), "until it is really gone");
    }

    @Test
    void aWayIsLearnedOnceItReallySaved() {
        tracker.flee(0, 0, 0L);
        tracker.passGap(4, 64, 0);
        tracker.flee(5, 0, 20L);
        tracker.passGap(8, 64, 0);
        tracker.flee(10, 0, 30L);
        assertFalse(tracker.settle(WORLD, 14, 64, 0, memory, 69L), "too early to feel safe");
        assertEquals(0, memory.count());
        assertTrue(tracker.settle(WORLD, 14, 64, 0, memory, 70L));
        assertFalse(tracker.settle(WORLD, 14, 64, 0, memory, 71L), "one flight, one lesson");

        assertEquals(1, memory.count());
        EscapeMemory.Route r = memory.latest();
        assertEquals(8.0, r.gateX, "the last gap before safety");
        assertEquals(14.0, r.safeX);
        assertEquals(1.0f, r.trust);
    }

    @Test
    void withoutAGapThePlaceItselfIsRemembered() {
        tracker.passGap(3, 64, 3);
        tracker.flee(0, 0, 0L);
        assertTrue(tracker.settle(WORLD, 14, 64, 0, memory, 40L));
        assertEquals(14.0, memory.latest().gateX, "a gap passed at leisure has nothing to do with it");
    }

    @Test
    void aFlightThatProvesNothingTeachesNothing() {
        tracker.flee(0, 0, 0L);
        assertFalse(tracker.settle(WORLD, 5.9, 64, 0, memory, 40L), "it hardly got away");
        assertFalse(tracker.isFleeing());

        tracker.flee(0, 0, 100L);
        tracker.abort();
        assertFalse(tracker.settle(WORLD, 14, 64, 0, memory, 200L));

        for (long now = 300L; now <= 900L; now += 10L) {
            tracker.flee(0, 0, now);
        }
        assertFalse(tracker.settle(WORLD, 14, 64, 0, memory, 940L), "chased around for half a minute");
        assertEquals(0, memory.count());
    }

    @Test
    void whatWasOnlyWatchedCountsHalfAndNearbyGapsAreOne() {
        learn(true, 0L);
        assertEquals(0.5f, memory.latest().trust);
        memory.learn(WORLD, 10, 64, 1, 20, 64, 5, true, 10L);
        assertEquals(1, memory.count());
        assertEquals(1.0f, memory.latest().trust);
        assertEquals(14.0, memory.latest().safeX, "hearsay does not move the safe place");
        memory.learn(WORLD, 10, 64, 1, 20, 64, 5, false, 20L);
        assertEquals(2.0f, memory.latest().trust);
        assertEquals(20.0, memory.latest().safeX);
        assertEquals(20L, memory.latest().learnedAt);

        memory.learn(WORLD, 11.1, 64, 0, 20, 64, 5, false, 30L);
        memory.learn(WORLD + 1, 8, 64, 0, 14, 64, 0, false, 40L);
        assertEquals(3, memory.count());
    }

    @Test
    void theLeastValuedWayGivesRoomForANewOne() {
        for (int i = 0; i < EscapeMemory.SIZE; i++) {
            memory.learn(WORLD, 100 * i, 64, 0, 100 * i + 6, 64, 0, i == 2, i);
        }
        memory.learn(WORLD, 1000, 64, 0, 1006, 64, 0, false, 10L);
        assertEquals(EscapeMemory.SIZE, memory.count());
        for (int i = 0; i < memory.count(); i++) {
            assertNotEquals(200.0, memory.get(i).gateX);
        }
    }

    // ---- Recalling ------------------------------------------------------------------------------------

    @Test
    void recallsAWayOnlyWhereItHelps() {
        learn(false, 0L);
        assertNotNull(recall(10L));
        assertTrue(recall(10L).gateAhead(0, 0));
        assertFalse(recall(10L).gateAhead(11, 0), "already through");

        assertNull(memory.recall(WORLD + 1, 0, 64, 0, -6, 0, 10L), "another world");
        assertNull(memory.recall(WORLD, -20, 64, 0, -26, 0, 10L), "too far");
        assertNull(memory.recall(WORLD, 0, 40, 0, -6, 0, 10L), "far below");
        assertNull(memory.recall(WORLD, 0, 64, 0, 5, 1, 10L), "past the danger");
        assertNull(memory.recall(WORLD, 0, 64, 0, 17, 3, 10L), "the danger waits there");
        assertNotNull(recall(EscapeMemory.FORGOTTEN_AFTER));
        assertNull(recall(EscapeMemory.FORGOTTEN_AFTER + 1L), "forgotten");
    }

    @Test
    void prefersTheMoreTrustedOfTwoWays() {
        learn(true, 0L);
        memory.learn(WORLD, 0, 64, 9, 0, 64, 15, false, 0L);
        assertEquals(9.0, recall(10L).gateZ);
    }

    @Test
    void aWayFoundClosedTwiceIsNoWayAnyMore() {
        learn(false, 0L);
        memory.blocked(recall(10L));
        assertNotNull(recall(10L));
        learn(false, 20L);
        memory.blocked(recall(30L));
        assertNotNull(recall(30L), "it worked in between");
        memory.blocked(recall(30L));
        assertNull(recall(30L));
        assertEquals(0, memory.count());
    }

    @Test
    void forgettingOneWayKeepsTheOthers() {
        learn(false, 0L);
        memory.learn(WORLD, 0, 64, 12, 0, 64, 20, false, 5L);
        EscapeMemory.Route first = memory.get(0);
        memory.blocked(first);
        memory.blocked(first);
        assertEquals(1, memory.count());
        assertEquals(12.0, memory.latest().gateZ);
    }

    // ---- Personal -------------------------------------------------------------------------------------

    @Test
    void childrenInheritTemperamentButNoExperience() {
        FluctlightState parent = new FluctlightState();
        parent.initTemperament(0.9f, 0.9f, 0.9f, 0.9f);
        parent.escapes.learn(WORLD, 8, 64, 0, 14, 64, 0, false, 0L);
        parent.hunger = 0.9f;
        parent.allegiance.join(1L, 1L, CollectiveKind.PACK, 0.8f);
        parent.allegiance.grief = 0.5f;
        FluctlightState child = new FluctlightState();
        FluctlightState.inheritTemperament(parent, parent, child, new Random(1));
        assertTrue(child.boldness > 0.6f);
        assertEquals(0, child.escapes.count());
        assertEquals(new FluctlightState().hunger, child.hunger);
        assertFalse(child.allegiance.belongs());
        assertEquals(0.0f, child.allegiance.grief);
    }
}
