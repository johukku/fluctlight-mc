package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.IncidentLedger.Verdict;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IncidentLedgerTest {
    private static Incident of(long id, IncidentKind kind, long who, int day) {
        return new Incident(id, kind, NationId.ORDVARG, 0L, who, day);
    }

    /** However many people tell of it, it has happened once. */
    @Test
    void hearsayAddsNothing() {
        IncidentLedger l = new IncidentLedger();
        assertEquals(Verdict.NEW, l.record(of(1L, IncidentKind.HARM, 7L, 3)));
        assertEquals(Verdict.KNOWN, l.record(of(1L, IncidentKind.HARM, 7L, 3)));
        assertEquals(Verdict.KNOWN, l.record(of(1L, IncidentKind.HARM, 9L, 5)), "the same event, told wrongly");
        assertEquals(Verdict.KNOWN, l.record(of(2L, IncidentKind.HARM, 7L, 3)), "the same deed of the same one on the same day");
        assertEquals(0.45f, l.burdenOf(NationId.ORDVARG), 1.0e-6f);
        assertEquals(Verdict.NEW, l.record(of(3L, IncidentKind.HARM, 8L, 3)), "somebody else did it too");
        assertEquals(Verdict.NEW, l.record(of(4L, IncidentKind.HARM, 7L, 4)), "and again on the next day");
        assertEquals(1.35f, l.burdenOf(NationId.ORDVARG), 1.0e-6f);
        assertEquals(0.0f, l.burdenOf(NationId.CANDELIS));
        assertEquals(0.0f, l.graceOf(NationId.ORDVARG));
    }

    @Test
    void sleptOnceIsSleptOn() {
        IncidentLedger l = new IncidentLedger();
        l.record(of(1L, IncidentKind.FOOD, 1L, 1));
        l.settle();
        assertEquals(0.0f, l.graceOf(NationId.ORDVARG));
        assertEquals(Verdict.KNOWN, l.record(of(1L, IncidentKind.FOOD, 1L, 1)), "weighed, but not forgotten");
        assertEquals(1, l.size());
    }

    @Test
    void oldNewsAreNoNews() {
        IncidentLedger l = new IncidentLedger();
        l.record(of(1L, IncidentKind.FOOD, 1L, 5));
        l.settle();
        l.record(of(2L, IncidentKind.FOOD, 1L, 40));
        assertEquals(1, l.size(), "history is not kept in this book");
        assertEquals(Verdict.STALE, l.record(of(1L, IncidentKind.FOOD, 1L, 5)));
    }

    @Test
    void neverGrowsAndNeverLosesWhatIsOpen() {
        IncidentLedger l = new IncidentLedger();
        for (int i = 0; i < IncidentLedger.CAPACITY; i++) {
            assertEquals(Verdict.NEW, l.record(of(i + 1L, IncidentKind.REQUISITION, i, 1)));
        }
        assertEquals(Verdict.TOO_MUCH, l.record(of(999L, IncidentKind.HARM, 1L, 1)));
        assertEquals(IncidentLedger.CAPACITY, l.size());
        l.settle();
        assertEquals(Verdict.NEW, l.record(of(999L, IncidentKind.HARM, 1L, 2)));
        assertEquals(IncidentLedger.CAPACITY, l.size());
        assertEquals(0.45f, l.burdenOf(NationId.ORDVARG), 1.0e-6f);
    }

    @Test
    void latestAndHeaviestComesFirst() {
        IncidentLedger l = new IncidentLedger();
        l.record(of(1L, IncidentKind.NEGLECT, 1L, 1));
        l.record(of(2L, IncidentKind.REQUISITION, 1L, 2));
        l.record(of(3L, IncidentKind.AID, 1L, 2));
        assertEquals(IncidentKind.AID, l.top(2).getFirst().kind());
        assertEquals(2, l.top(2).size());
        assertEquals(3, l.top(9).size());
    }

    @Test
    void everyKindIsEitherGoodOrBad() {
        for (IncidentKind k : IncidentKind.values()) {
            assertTrue(k.burden() > 0.0f != k.grace() > 0.0f, k.key());
            assertEquals(k, IncidentKind.fromId(k.id()));
        }
    }
}
