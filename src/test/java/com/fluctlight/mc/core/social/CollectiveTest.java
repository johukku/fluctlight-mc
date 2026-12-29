package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.RewriteEvent;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CollectiveTest {
    private static final long G = 77L;

    private static FluctlightState member(float deficit, float bond) {
        FluctlightState s = new FluctlightState();
        s.initTemperament(0.5f, 0.5f, 0.5f, 0.55f);
        s.x = deficit;
        s.allegiance.join(G, G, CollectiveKind.HERD, bond);
        return s;
    }

    private static Collective group(CollectiveKind kind, int members, FluctlightState each, long now) {
        Collective c = new Collective(G, G, kind);
        reportAll(c, members, each, now);
        return c;
    }

    private static void reportAll(Collective c, int members, FluctlightState each, long now) {
        for (int i = 1; i <= members; i++) {
            c.report(i, i, each, true, now);
        }
    }

    @Test
    void theSameTypeServesEveryKindOfGroup() {
        FluctlightState s = member(0.1f, 0.4f);
        for (CollectiveKind kind : CollectiveKind.values()) {
            Collective c = group(kind, kind.maxMembers(), s, 0L);
            assertEquals(kind.maxMembers(), c.size(), kind.name());
            assertTrue(c.isFull());
            assertFalse(c.report(999L, 999L, s, true, 0L), "no room for one more");
            assertTrue(c.report(1L, 1L, s, true, 0L), "a member may always report");
            assertEquals(kind.maxMembers(), c.size());

            assertNull(c.feel(0L, new Random(1)));
            assertEquals(0.1f, c.mind.x, 1e-4f);
            assertEquals(0.7f, c.unity(), 0.01f);

            c.remove(1L, 1L);
            assertFalse(c.contains(1L, 1L));
            assertTrue(c.report(999L, 999L, s, true, 0L));
            assertSame(kind, CollectiveKind.fromId(kind.id()));
        }
    }

    @Test
    void aKindFromALaterVersionIsNotMistakenForAHerd() {
        assertNull(CollectiveKind.fromId((byte) 99));
    }

    @Test
    void oneThatStaysSilentIsNoLongerCounted() {
        FluctlightState s = member(0.1f, 0.4f);
        Collective c = group(CollectiveKind.HERD, 4, s, 0L);
        c.setLeader(4L, 4L);
        Opportunity watch = c.board.open(CollectiveRole.SENTINEL, 0L, 0L, 0, c.epoch(), 0L, 0L, 5000L);
        c.board.offer(watch, 4L, 4L, 1.0f, c.epoch(), 0L);
        assertTrue(watch.isHeldBy(4L, 4L));

        reportAll(c, 3, s, 150L);
        c.feel(Collective.SILENT_AFTER, new Random(1));
        assertEquals(4, c.size());
        c.feel(Collective.SILENT_AFTER + 40L, new Random(1));
        assertEquals(3, c.size());
        assertFalse(c.contains(4L, 4L));
        assertFalse(c.hasLeader());
        assertFalse(watch.isTaken(), "its duty is open again");
    }

    @Test
    void theDeathOfTheLeaderOpensTheLeadAndNothingElse() {
        FluctlightState s = member(0.1f, 0.4f);
        Collective c = group(CollectiveKind.SQUAD, 5, s, 0L);
        c.setLeader(1L, 1L);
        Opportunity front = c.board.open(CollectiveRole.VANGUARD, 9L, 9L, 0, c.epoch(), 0L, 0L, 5000L);
        c.board.offer(front, 1L, 1L, 1.0f, c.epoch(), 0L);
        Opportunity side = c.board.open(CollectiveRole.FLANKER, 9L, 9L, 0, c.epoch(), 0L, 0L, 5000L);
        c.board.offer(side, 2L, 2L, 1.0f, c.epoch(), 0L);
        int epoch = c.epoch();

        c.remove(1L, 1L);
        assertFalse(c.hasLeader());
        assertFalse(c.isLeader(0L, 0L));
        assertFalse(front.isTaken());
        assertTrue(side.isHeldBy(2L, 2L), "the others keep their duties");
        assertEquals(epoch, c.epoch(), "still the same group");

        Opportunity lead = c.board.open(CollectiveRole.LEADER, 0L, 0L, 0, c.epoch(), 10L, 40L, 100L);
        c.board.offer(lead, 3L, 3L, 0.4f, c.epoch(), 10L);
        c.board.offer(lead, 4L, 4L, 0.6f, c.epoch(), 20L);
        assertNotNull(c.board.heldBy(4L, 4L, 50L));
        c.setLeader(lead.holderMost(), lead.holderLeast());
        assertTrue(c.isLeader(4L, 4L));
    }

    @Test
    void largerAndUneasyHerdsKeepMoreEyesOpen() {
        FluctlightState calm = member(0.05f, 0.4f);
        assertEquals(0, group(CollectiveKind.HERD, 1, calm, 0L).watchSeats());
        assertEquals(1, group(CollectiveKind.HERD, 8, calm, 0L).watchSeats());
        assertEquals(2, group(CollectiveKind.HERD, 9, calm, 0L).watchSeats());

        Collective uneasy = group(CollectiveKind.HERD, 9, member(0.5f, 0.4f), 0L);
        uneasy.feel(0L, new Random(1));
        assertEquals(3, uneasy.watchSeats());

        Collective nursery = new Collective(G, G, CollectiveKind.HERD);
        nursery.report(1L, 1L, calm, true, 0L);
        for (int i = 2; i < 12; i++) {
            nursery.report(i, i, calm, false, 0L);
        }
        assertEquals(1, nursery.adults());
        assertEquals(0, nursery.watchSeats(), "the only grown one must eat, too");
    }

    @Test
    void longSufferingHardensSomeGroupsAndBreaksOthersButNeverTouchesTheMembers() {
        int broke = 0;
        int hardened = 0;
        for (int seed = 0; seed < 60; seed++) {
            FluctlightState s = member(0.85f, 0.8f);
            s.forceSetLambda(5L, 5L, 0.3f, 0.3f);
            Collective c = group(CollectiveKind.SQUAD, 5, s, 0L);
            // Neighboring small seeds all begin with nearly the same number
            Random rng = new Random(seed * 0x9E3779B97F4A7C15L);
            for (long now = 0; now < 2400L && !c.isBroken(); now += 40L) {
                reportAll(c, 5, s, now);
                Opportunity duty = c.board.open(CollectiveRole.VANGUARD, 9L, 9L, 0, c.epoch(), now, 0L, 5000L);
                c.board.offer(duty, 1L, 1L, 1.0f, c.epoch(), now);
                float before = c.unity();
                RewriteEvent e = c.feel(now, rng);
                if (e == null) {
                    continue;
                }
                if (e.crystallized()) {
                    hardened++;
                    assertTrue(c.unity() >= before);
                    assertFalse(c.isBroken());
                    assertTrue(duty.isTaken());
                } else {
                    broke++;
                    assertTrue(c.isBroken());
                    assertTrue(c.unity() < 0.0f);
                    assertEquals(2, c.epoch(), "whatever was agreed on is void");
                    assertNull(c.board.heldBy(1L, 1L, now));
                    assertFalse(c.report(1L, 1L, s, true, now));
                    assertNull(c.feel(now + 40L, rng));
                }
            }
            assertEquals(0.8f, s.allegiance.groupLambda);
            assertEquals(0.3f, s.getLambda(5L, 5L));
        }
        assertTrue(broke > 0 && hardened > 0, broke + " broke, " + hardened + " hardened");
    }

    @Test
    void aGroupThatIsWellNeverBreaks() {
        FluctlightState s = member(0.2f, 0.8f);
        Collective c = group(CollectiveKind.HERD, 6, s, 0L);
        Random rng = new Random(3);
        for (long now = 0; now < 40_000L; now += 40L) {
            reportAll(c, 6, s, now);
            assertNull(c.feel(now, rng));
        }
    }

    /** "Its bond to itself is what they feel for the group", also when that changes later on. */
    @Test
    void unityFollowsWhatTheMembersFeel() {
        FluctlightState s = member(0.1f, Allegiance.NEWCOMER);
        Collective c = group(CollectiveKind.HERD, 6, s, 0L);
        Random rng = new Random(3);
        c.feel(0L, rng);
        float young = c.unity();
        s.allegiance.groupLambda = 0.95f;
        for (long now = 40L; now < 100_000L; now += 40L) {
            reportAll(c, 6, s, now);
            c.feel(now, rng);
        }
        assertTrue(c.unity() > young + 0.2f, young + " -> " + c.unity());
    }
}
