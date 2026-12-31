package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementMindTest {
    static final Outlook BORDER = new Outlook().near(NationId.CANDELIS, 1.0f).near(NationId.ORDVARG, 1.0f);
    private long ids = 1000L;

    static SettlementMind village(float lambda) {
        return SettlementMind.found(0x1234L, NationId.CANDELIS, lambda, 0.55f, 10);
    }

    private void lay(SettlementMind m, IncidentKind kind) {
        RealmLedger.cause(m, new Incident(ids += 4L, kind, NationId.CANDELIS, 0L, 5L, m.day()));
    }

    /** One letter for every dawn, with these things happening every day. */
    private String live(SettlementMind m, Outlook outlook, int days, IncidentKind... daily) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < days && m.sovereign() == NationId.CANDELIS; i++) {
            for (IncidentKind k : daily) {
                lay(m, k);
            }
            RealmLedger.dawn(m, outlook);
            out.append("H?AR".charAt(m.stage().id()));
        }
        return out.toString();
    }

    // The numbers from the design, tried out with the formula as it is

    @Test
    void lightTaxesAreBorne() {
        assertEquals("HHHHHHHHHH", live(village(0.6f), BORDER, 10));
        assertEquals("HHHHHHHHHH", live(village(0.6f), BORDER, 10, IncidentKind.REQUISITION, IncidentKind.FOOD));
    }

    /** The table in the design has H???AAR here. With the formula as it is, that takes a will of 0.73 or more. */
    @Test
    void trustingVillageLetsGoOnTheSixthDawnAndStubbornOneLater() {
        assertEquals("H??AAR", live(village(0.6f), BORDER, 12, IncidentKind.NEGLECT));
        SettlementMind stubborn = SettlementMind.found(5L, NationId.CANDELIS, 0.6f, 0.75f, 10);
        assertEquals("H???AAR", live(stubborn, BORDER, 12, IncidentKind.NEGLECT));
    }

    @Test
    void distantVillageLetsGoOnTheFifth() {
        assertEquals("??AAR", live(village(0.25f), BORDER, 12, IncidentKind.NEGLECT));
    }

    @Test
    void helpThatReallyComesHoldsIt() {
        assertEquals("HHHHHHHHHHHH", live(village(0.6f), BORDER, 12, IncidentKind.NEGLECT, IncidentKind.AID));
    }

    @Test
    void sufferingRealmIsForgivenMore() {
        Outlook hard = BORDER.copy().hardship(NationId.CANDELIS, 1.0f);
        String poor = live(village(0.6f), hard, 14, IncidentKind.NEGLECT, IncidentKind.HARM);
        String rich = live(village(0.6f), BORDER, 14, IncidentKind.NEGLECT, IncidentKind.HARM);
        assertEquals("H??AAR", poor);
        assertEquals("?AAR", rich);
    }

    /** Never without warning: two dawns at half-mast at least, whatever happens. */
    @Test
    void halfMastForTwoDawnsAtLeast() {
        for (float lambda = 0.0f; lambda <= 1.0f; lambda += 0.05f) {
            for (float will = 0.0f; will <= 1.0f; will += 0.1f) {
                SettlementMind m = SettlementMind.found(7L, NationId.CANDELIS, lambda, will, 0);
                String days = live(m, BORDER, 30, IncidentKind.NEGLECT, IncidentKind.HARM, IncidentKind.REQUISITION);
                assertTrue(days.endsWith("AAR") || days.matches("[H?A]*A[H?A]*AR"), days);
                assertEquals(1, days.chars().filter(c -> c == 'R').count());
            }
        }
    }

    @Test
    void bareMastForOneDayThenAnotherBanner() {
        SettlementMind m = village(0.25f);
        for (int i = 0; i < 6; i++) {
            RealmLedger.cause(m, new Incident(ids += 4L, IncidentKind.FOOD, NationId.ORDVARG, 0L, 8L, m.day()));
            live(m, BORDER, 1, IncidentKind.NEGLECT);
            if (m.sovereign() == NationId.NONE) {
                break;
            }
        }
        assertEquals(BannerStage.RELEASE, m.stage());
        assertEquals(NationId.NONE, m.controller());
        assertEquals(NationId.CANDELIS, m.former());
        assertTrue(m.formerLambda() > 0.2f && m.isDissentDue());
        assertNotNull(m.folded());
        BannerChange next = RealmLedger.dawn(m, BORDER);
        assertNotNull(next);
        assertEquals(BannerChange.Turn.CHOSE, next.how());
        assertEquals(NationId.ORDVARG, m.sovereign());
        assertEquals(NationId.ORDVARG, m.controller());
        assertEquals(BannerStage.HOLD, m.stage());
        assertEquals(0, m.avertNights());
        assertEquals("HHHH", quiet(m, 4), "a new banner is not blamed for the old one");
    }

    private static String quiet(SettlementMind m, int days) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < days; i++) {
            RealmLedger.dawn(m, BORDER);
            out.append("H?AR".charAt(m.stage().id()));
        }
        return out.toString();
    }

    @Test
    void nobodyNearMeansFree() {
        SettlementMind m = village(0.25f);
        live(m, new Outlook(), 12, IncidentKind.NEGLECT);
        assertEquals("RRRRR", quiet0(m));
        assertEquals(NationId.NONE, m.sovereign());
    }

    private static String quiet0(SettlementMind m) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            RealmLedger.dawn(m, new Outlook());
            out.append("H?AR".charAt(m.stage().id()));
        }
        return out.toString();
    }

    /** Taken is not won. */
    @Test
    void occupationDoesNotTouchTheHeart() {
        SettlementMind m = village(0.6f);
        RealmLedger.occupy(m, NationId.ORDVARG);
        assertTrue(m.isOccupied());
        assertEquals(NationId.CANDELIS, m.sovereign());
        assertEquals(0.6f, m.links().lambda(NationId.CANDELIS));
        assertEquals("HHHHHH", quiet(m, 6));
        assertTrue(m.isOccupied(), "waiting wins nobody over");
        BannerChange freed = RealmLedger.occupy(m, NationId.CANDELIS);
        assertEquals(BannerChange.Turn.FREED, freed.how());
        assertFalse(m.isOccupied());
        assertNull(RealmLedger.occupy(m, NationId.CANDELIS));
    }

    @Test
    void letterIsAnsweredOnceAndPromisesAreKept() {
        SettlementMind m = village(0.6f);
        ReliefCall letter = RealmLedger.write(m);
        assertFalse(RealmLedger.hear(m, letter.id() + 4L, NationId.CANDELIS, 1L, 1L), "somebody else's letter");
        assertTrue(RealmLedger.hear(m, letter.id(), NationId.CANDELIS, 1L, 1L));
        assertFalse(RealmLedger.hear(m, letter.id(), NationId.CANDELIS, 1L, 1L), "a copy");
        assertFalse(RealmLedger.hear(m, letter.id(), NationId.ORDVARG, 1L, 1L), "a copy for the others");
        assertEquals(0.15f, m.ledger().graceOf(NationId.CANDELIS), 1.0e-6f);
        assertFalse(RealmLedger.relieved(m, NationId.ORDVARG, 2L, 2L), "they were not asked");
        assertTrue(RealmLedger.relieved(m, NationId.CANDELIS, 2L, 2L));
        assertNull(m.call());
        assertEquals(0.65f, m.ledger().graceOf(NationId.CANDELIS), 1.0e-6f);
        assertEquals("HHHH", quiet(m, 4));
        assertEquals(0.0f, m.burden(), "blamed for a promise that was kept");
    }

    @Test
    void brokenPromiseWeighs() {
        SettlementMind m = village(0.6f);
        RealmLedger.hear(m, RealmLedger.write(m).id(), NationId.CANDELIS, 1L, 1L);
        RealmLedger.dawn(m, BORDER);
        assertNotNull(m.call());
        assertEquals(0.0f, m.burden());
        RealmLedger.dawn(m, BORDER);
        assertNull(m.call());
        assertEquals(0.24f, m.burden(), 1.0e-5f);
        SettlementMind silent = village(0.6f);
        RealmLedger.write(silent);
        quiet(silent, 5);
        assertEquals(0.0f, silent.burden(), "nobody can answer a letter nobody has brought");
    }

    @Test
    void invitedNeighbourMayStay() {
        SettlementMind m = SettlementMind.found(9L, NationId.NONE, 0.0f, 0.5f, 0);
        RealmLedger.dawn(m, new Outlook());
        assertEquals(NationId.NONE, m.sovereign());
        RealmLedger.hear(m, RealmLedger.write(m).id(), NationId.ORDVARG, 1L, 1L);
        RealmLedger.dawn(m, new Outlook());
        assertEquals(NationId.ORDVARG, m.sovereign(), "whoever is asked and says yes is welcome to a free village");
    }

    @Test
    void foldedBannerComesHomeOnce() {
        SettlementMind m = village(0.25f);
        live(m, BORDER, 12, IncidentKind.NEGLECT);
        FoldedBanner cloth = m.folded();
        assertTrue(cloth.due());
        assertFalse(RealmLedger.bringHome(m, cloth.serial(), NationId.CANDELIS, 1L, 1L), "it is still on the mast");
        RealmLedger.handOut(m);
        assertTrue(m.fear(NationId.CANDELIS) > 0.3f);
        assertFalse(RealmLedger.bringHome(m, cloth.serial(), NationId.ORDVARG, 1L, 1L));
        assertFalse(RealmLedger.bringHome(m, cloth.serial() + 4L, NationId.CANDELIS, 1L, 1L));
        assertTrue(RealmLedger.bringHome(m, cloth.serial(), NationId.CANDELIS, 1L, 1L));
        assertFalse(RealmLedger.bringHome(m, cloth.serial(), NationId.CANDELIS, 1L, 1L));
        assertEquals(0.0f, m.fear(NationId.CANDELIS), "parted in peace");
    }

    @Test
    void threeDissentersAtMostAndOnlyThoseWhoMeanIt() {
        SettlementMind m = village(0.6f);
        List<Dissenter> people = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            people.add(new Dissenter(1L, i, "p" + i, 0.40f + 0.02f * i, 0.45f + 0.02f * i));
        }
        RealmLedger.divide(m, people);
        assertEquals(List.of("p9", "p8", "p7"), m.dissenters().stream().map(Dissenter::name).toList());
        RealmLedger.depart(m, 1L, 8L);
        assertTrue(m.dissenters().get(1).departed());
        RealmLedger.divide(m, List.of(new Dissenter(1L, 1L, "a", 0.9f, 0.2f), new Dissenter(1L, 2L, "b", 0.44f, 0.9f)));
        assertTrue(m.dissenters().isEmpty());
    }

    @Test
    void copyLivesItsOwnLife() {
        SettlementMind m = village(0.25f);
        live(m, BORDER, 2, IncidentKind.NEGLECT);
        RealmLedger.write(m);
        String before = m.toString();
        SettlementMind c = m.copy();
        assertEquals(before, c.toString());
        RealmLedger.force(c, NationId.ORDVARG);
        quiet(c, 5);
        RealmLedger.cause(c, new Incident(4L, IncidentKind.HARM, NationId.ORDVARG, 1L, 1L, 12));
        assertEquals(before, m.toString());
    }

    @Test
    void clockStandsStillWhileNobodyIsThere() {
        MarchClock c = new MarchClock();
        assertFalse(c.pass(100L, 5000L));
        assertTrue(c.pass(101L, 29_000L));
        assertEquals(1, c.day());
        assertEquals(24_000L, c.ticks());
        c.rest();
        assertFalse(c.pass(180L, 1_900_000L), "aged while nobody was looking");
        assertTrue(c.pass(182L, 1_900_010L));
        assertEquals(3, c.day());
        assertEquals(24_010L, c.ticks());
        assertFalse(c.pass(3L, 1_900_020L), "somebody has turned the sun back");
        assertTrue(c.pass(4L, 1_900_030L));
        assertEquals(4, c.day());
    }
}
