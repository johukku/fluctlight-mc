package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.RealmLedger.Door;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.fluctlight.mc.core.realm.SettlementMindTest.BORDER;
import static com.fluctlight.mc.core.realm.SettlementMindTest.village;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RealmLedgerTest {
    /** Whoever asks has changed nothing by asking. */
    @Test
    void previewTouchesNothing() {
        SettlementMind m = village(0.41f);
        RealmLedger.cause(m, new Incident(8L, IncidentKind.HARM, NationId.CANDELIS, 1L, 1L, 10));
        RealmLedger.write(m);
        String before = m.toString();
        String outlook = BORDER.toString();
        for (Door d : Door.values()) {
            assertNotNull(RealmLedger.preview(m, d, NationId.ORDVARG, BORDER));
            RealmLedger.preview(m, d, NationId.ORDVARG, BORDER);
        }
        assertEquals(before, m.toString());
        assertEquals(outlook, BORDER.toString());
    }

    /** And what was foretold is what comes, dawn by dawn, for villages of every character. */
    @Test
    void previewIsWhatHappens() {
        int flips = 0;
        for (float lambda = 0.05f; lambda < 1.0f; lambda += 0.1f) {
            for (float will = 0.1f; will < 1.0f; will += 0.2f) {
                for (Door door : List.of(Door.CAUSE, Door.PREPARE)) {
                    SettlementMind m = SettlementMind.found(Float.floatToIntBits(lambda * will) | 1L, NationId.CANDELIS, lambda, will, 3);
                    Forecast told = RealmLedger.preview(m, door, NationId.ORDVARG, BORDER);
                    assertEquals(told, RealmLedger.preview(m, door, NationId.ORDVARG, BORDER), "says something else every time");
                    if (door == Door.CAUSE) {
                        RealmLedger.abandon(m);
                    } else {
                        RealmLedger.prepare(m, NationId.ORDVARG, RealmLedger.PREPARED_DAYS);
                    }
                    for (Forecast.Step step : told.steps()) {
                        RealmLedger.dawn(m, BORDER);
                        assertEquals(step.stage(), m.stage(), "dawn " + step.in() + " of " + told);
                        assertEquals(step.sovereign(), m.sovereign());
                        if (step.in() == told.releaseIn()) {
                            assertEquals(BannerStage.RELEASE, m.stage());
                        }
                    }
                    if (told.raiseIn() > 0) {
                        flips++;
                        assertEquals(NationId.ORDVARG, m.sovereign());
                        assertEquals(told.releaseIn() + 1, told.raiseIn(), "one day of a bare mast");
                        assertTrue(told.releaseIn() - told.avertIn() >= 2, "without warning: " + told.sequence());
                    }
                }
            }
        }
        assertTrue(flips >= 20, "only " + flips + " villages chose another banner");
    }

    @Test
    void preparedVillageGoesThroughAllFourStages() {
        Forecast f = RealmLedger.preview(village(0.6f), Door.PREPARE, NationId.ORDVARG, BORDER);
        assertEquals("H??AARH", f.sequence());
        assertEquals(4, f.avertIn());
        assertEquals(6, f.releaseIn());
        assertEquals(7, f.raiseIn());
        assertEquals(NationId.ORDVARG, f.banner());
        assertTrue(f.attraction() >= SettlementMind.DRAWN);
    }

    /** One broken word alone does not cost anyone a village that trusts them. */
    @Test
    void oneEventLeavesTheChoiceToTheVillage() {
        Forecast f = RealmLedger.preview(village(0.6f), Door.CAUSE, NationId.ORDVARG, BORDER);
        assertEquals(-1, f.releaseIn());
        assertEquals("H".repeat(RealmLedger.HORIZON), f.sequence());
    }

    @Test
    void forceIsSeenAndFreezes() {
        SettlementMind m = village(0.6f);
        int memories = m.lifeRecords();
        BannerChange change = RealmLedger.force(m, NationId.ORDVARG);
        assertEquals(BannerChange.Turn.FORCED, change.how());
        assertEquals(20, FluctlightMath.REWARD_FREEZE_TICKS);
        assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, m.rewardFreeze());
        assertEquals(NationId.ORDVARG, m.sovereign());
        assertEquals(NationId.ORDVARG, m.controller());
        assertEquals(BannerStage.HOLD, m.stage());
        assertEquals(memories, m.lifeRecords(), "made to remember what never was");
        assertEquals(NationId.CANDELIS, m.former());
        assertEquals(0.6f, m.formerLambda(), 1.0e-6f);
        assertTrue(m.isDissentDue());
        assertNull(m.folded(), "nobody has folded anything");
        assertNull(RealmLedger.force(m, NationId.ORDVARG), "it is so already");

        float trust = m.links().lambda(NationId.ORDVARG);
        assertEquals(IncidentLedger.Verdict.NEW, RealmLedger.cause(m, new Incident(40L, IncidentKind.AID, NationId.ORDVARG, 1L, 1L, m.day())));
        assertEquals(trust, m.links().lambda(NationId.ORDVARG), "learned while it was numb");
        RealmLedger.thaw(m, 19);
        assertEquals(1, m.rewardFreeze());
        RealmLedger.thaw(m, 10);
        assertEquals(0, m.rewardFreeze());
        RealmLedger.cause(m, new Incident(44L, IncidentKind.AID, NationId.ORDVARG, 1L, 2L, m.day()));
        assertTrue(m.links().lambda(NationId.ORDVARG) > trust);
        assertEquals(0, RealmLedger.preview(village(0.6f), Door.FORCE, NationId.ORDVARG, BORDER).raiseIn());
    }

    @Test
    void freedByForceStaysFreeUntilSomebodyDrawsIt() {
        SettlementMind m = village(0.6f);
        RealmLedger.force(m, NationId.NONE);
        assertEquals(FluctlightMath.REWARD_FREEZE_TICKS, m.rewardFreeze());
        assertEquals(BannerStage.RELEASE, m.stage());
        RealmLedger.dawn(m, new Outlook());
        assertEquals(NationId.NONE, m.sovereign());
    }

    @Test
    void sameThingToldTwiceIsOneThing() {
        SettlementMind m = village(0.6f);
        Incident food = new Incident(12L, IncidentKind.FOOD, NationId.ORDVARG, 1L, 1L, m.day());
        assertEquals(IncidentLedger.Verdict.NEW, RealmLedger.cause(m, food));
        float once = m.links().lambda(NationId.ORDVARG);
        assertEquals(IncidentLedger.Verdict.KNOWN, RealmLedger.cause(m, food));
        assertEquals(once, m.links().lambda(NationId.ORDVARG));
    }

    @Test
    void severalNightsAtOnceAreLivedOneByOne() {
        SettlementMind one = village(0.6f);
        SettlementMind many = village(0.6f);
        RealmLedger.prepare(one, NationId.ORDVARG, 10);
        RealmLedger.prepare(many, NationId.ORDVARG, 10);
        for (int i = 0; i < 9; i++) {
            RealmLedger.dawn(one, BORDER);
        }
        List<BannerChange> changes = RealmLedger.dawnUntil(many, many.day() + 9, BORDER);
        assertEquals(one.toString(), many.toString());
        assertEquals(2, changes.size());
        RealmLedger.dawnUntil(many, many.day() + 100_000, BORDER);
        assertEquals(one.day() + 100_000, many.day());
    }
}
