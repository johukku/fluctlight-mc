package com.fluctlight.mc.core.social;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ObservationTest {
    private static final long SEER = 1L;
    private static final long WOLF = 9L;

    private static Observation seen(double x, double z, int hops) {
        return Observation.seen(Observation.Kind.DANGER, SEER, SEER, 3, WOLF, WOLF, x, 64.0, z, 100L, 60L, hops);
    }

    private static void assertSameReport(Observation a, Observation b) {
        assertEquals(a.x, b.x);
        assertEquals(a.y, b.y);
        assertEquals(a.z, b.z);
        assertEquals(a.towardX, b.towardX, 1e-9);
        assertEquals(a.towardZ, b.towardZ, 1e-9);
    }

    @Test
    void theSameReportIsNewsOnlyOnce() {
        Observation o = seen(20, 0, 3);
        ObservationLog log = new ObservationLog(2L, 2L);
        assertTrue(log.accept(o.calledFrom(0, 64, 0), 101L));
        assertFalse(log.accept(o.calledFrom(0, 64, 0), 102L));
        assertFalse(log.accept(o.calledFrom(0, 64, 0).calledFrom(30, 64, 9), 103L), "another caller, the same story");
        assertFalse(log.accept(o.told(), 104L));
        assertFalse(log.accept(o, 105L));

        assertTrue(log.accept(Observation.seen(Observation.Kind.DANGER, SEER, SEER, 4, WOLF, WOLF, 20, 64, 0, 106L, 60L, 1), 106L));
        assertTrue(log.accept(Observation.seen(Observation.Kind.DANGER, 3L, 3L, 3, WOLF, WOLF, 20, 64, 0, 106L, 60L, 1), 106L));
    }

    @Test
    void nobodyIsAlarmedByTheEchoOfItsOwnCall() {
        ObservationLog log = new ObservationLog(SEER, SEER);
        assertFalse(log.accept(seen(20, 0, 3).calledFrom(0, 64, 0).calledFrom(5, 64, 5), 101L));
    }

    @Test
    void passingItOnNeitherRefreshesNorProlongsIt() {
        Observation o = seen(20, 0, 2);
        Observation twice = o.calledFrom(0, 64, 0).told();
        assertEquals(o.bornAt, twice.bornAt);
        assertEquals(o.expiresAt, twice.expiresAt);
        assertTrue(o.calledFrom(0, 64, 0).mayBePassedOn(159L));
        assertFalse(o.calledFrom(0, 64, 0).mayBePassedOn(160L));
        assertFalse(twice.mayBePassedOn(101L), "two hops are used up");
        assertTrue(twice.isFresh(159L));
        assertFalse(twice.isFresh(160L));
        assertFalse(new ObservationLog(2L, 2L).accept(twice, 160L));
    }

    @Test
    void aCallTellsNeitherWhoNorExactlyWhere() {
        Observation call = seen(20.3, 0.4, 2).calledFrom(0.2, 64.7, 0.1);
        assertSame(Observation.Channel.SOUND, call.channel);
        assertEquals(0L, call.subjectMost);
        assertEquals(0L, call.subjectLeast);
        assertEquals(1.0, call.towardX, 1e-9);
        assertEquals(0.0, call.towardZ, 1e-9);

        assertSameReport(call, seen(17.0, 3.0, 2).calledFrom(2.9, 64.1, 2.9));
        assertNotEquals(call.x, seen(20, 0, 2).calledFrom(3.1, 64, 0).x);
        for (int deg = 0; deg < 360; deg += 7) {
            double a = Math.toRadians(deg);
            Observation c = seen(30 * Math.cos(a), 30 * Math.sin(a), 1).calledFrom(0, 64, 0);
            double heard = Math.toDegrees(Math.atan2(c.towardZ, c.towardX));
            assertEquals(0.0, Math.IEEEremainder(heard, 45.0), 1e-6);
            assertTrue(Math.abs(Math.IEEEremainder(heard - deg, 360.0)) <= 22.5 + 1e-6);
        }
    }

    @Test
    void aTaleTellsTheRoughPlaceOnly() {
        Observation tale = seen(20.3, 0.4, 2).told();
        assertSame(Observation.Channel.CONTACT, tale.channel);
        assertEquals(0L, tale.subjectMost);
        assertEquals(0L, tale.subjectLeast);
        assertSameReport(tale, seen(18.1, 2.9, 2).told());
        assertNotEquals(tale.x, seen(21.1, 0.4, 2).told().x);
        assertTrue(Math.abs(tale.x - 20.3) <= Observation.CELL);
    }

    @Test
    void whoPassesACallOnKnowsNoMoreThanTheCall() {
        Observation relay = seen(20, 0, 2).calledFrom(0, 64, 0).calledFrom(0, 64, 12);
        assertEquals(1.0, relay.towardX, 1e-9, "the side it was told, not where the danger really is from here");
        assertEquals(0.0, relay.towardZ, 1e-9);
        assertEquals(0L, relay.subjectMost);
    }
}
