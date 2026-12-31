package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WeaponBeatTest {
    @Test
    void everyBlowLandsOnceAndWhileItIsStillGoingOn() {
        for (WeaponBeat beat : WeaponBeat.values()) {
            int landed = 0;
            for (long age = -50L; age < 200L; age++) {
                if (beat.isHitTick(age)) {
                    landed++;
                    assertFalse(beat.isOver(age), beat + " lands after it is over");
                }
            }
            assertEquals(beat.hitTicks().length, landed, beat.name());
            for (int i = 1; i < beat.hitTicks().length; i++) {
                assertTrue(beat.hitTicks()[i] > beat.hitTicks()[i - 1], beat.name());
            }
            assertEquals(beat.hitTicks().length == 0 ? -1 : beat.hitTicks()[0], beat.firstHit());
        }
    }

    @Test
    void everyOrdinaryBlowLandsExactlyOnce() {
        for (LegionClass arm : LegionClass.values()) {
            assertEquals(1, arm.blow().hitTicks().length, arm.name());
            assertTrue(arm.blow().halfArc() > 0.0, arm.name());
        }
    }

    @Test
    void theCleaverIsHeavy() {
        assertEquals(12, WeaponBeat.CLEAVE.firstHit());
        assertEquals(24, WeaponBeat.CLEAVE.recovery());
        assertEquals(12 + 1 + 24, WeaponBeat.CLEAVE.duration());
    }

    @Test
    void theShieldKnocksTwiceBeforeTheWallOpens() {
        assertArrayEquals(new int[] {4, 10}, WeaponBeat.SHIELD_TAP.hitTicks());
        assertTrue(WeaponBeat.SHIELD_TAP.hitTicks()[1] < VolleyDrill.OPENS_AT);
    }

    @Test
    void drawingTheSwordTakesSixTicksAndHurtsNobody() {
        assertEquals(6, WeaponBeat.SWORD_DRAW.duration());
        assertEquals(0, WeaponBeat.SWORD_DRAW.hitTicks().length);
        assertEquals(0, WeaponBeat.SWORD_DRAW.recovery());
    }

    @Test
    void theHalberdStandsWhenTheChargeSaysItDoes() {
        assertEquals(CavalryCharge.BRACE_SET, WeaponBeat.HALBERD_BRACE.duration());
        assertEquals(CavalryCharge.BRACE_HALF_ANGLE, WeaponBeat.HALBERD_BRACE.halfArc());
        assertEquals(0, WeaponBeat.HALBERD_BRACE.hitTicks().length);
    }

    @Test
    void nobodyCanChangeTheTimeTable() {
        WeaponBeat.CLEAVE.hitTicks()[0] = 3;
        assertEquals(12, WeaponBeat.CLEAVE.firstHit());
    }

    @Test
    void lancesStrikeInPassing() {
        for (WeaponBeat beat : WeaponBeat.values()) {
            assertEquals(beat == WeaponBeat.LANCE_THRUST || beat == WeaponBeat.LANCE_SWEEP_RIGHT || beat == WeaponBeat.LANCE_SWEEP_LEFT,
                    beat.isPassing(), beat.name());
        }
        // Both are begun and over while the horse is still among them: a squad is some six blocks deep
        int both = WeaponBeat.LANCE_THRUST.duration() + WeaponBeat.LANCE_SWEEP_RIGHT.firstHit() - WeaponBeat.LANCE_THRUST.firstHit();
        assertTrue(both * CavalryCharge.TOP_SPEED < 6.0, "through before the second blow lands: " + both);
    }

    /** Two blows that differ in nothing but the side. */
    @Test
    void aSweepGoesToOneSideAndLastsAsLongAsSomeonePassesBy() {
        for (WeaponBeat beat : WeaponBeat.values()) {
            assertEquals(beat == WeaponBeat.LANCE_SWEEP_RIGHT ? 1 : beat == WeaponBeat.LANCE_SWEEP_LEFT ? -1 : 0, beat.side(), beat.name());
            assertEquals(beat.side() != 0, beat.isSweep(), beat.name());
        }
        assertSame(WeaponBeat.LANCE_SWEEP_RIGHT, WeaponBeat.sweepTo(1));
        assertSame(WeaponBeat.LANCE_SWEEP_RIGHT, WeaponBeat.sweepTo(0));
        assertSame(WeaponBeat.LANCE_SWEEP_LEFT, WeaponBeat.sweepTo(-1));
        assertArrayEquals(WeaponBeat.LANCE_SWEEP_RIGHT.hitTicks(), WeaponBeat.LANCE_SWEEP_LEFT.hitTicks());
        assertEquals(WeaponBeat.LANCE_SWEEP_RIGHT.duration(), WeaponBeat.LANCE_SWEEP_LEFT.duration());
        assertEquals(3, WeaponBeat.LANCE_SWEEP_RIGHT.hitTicks().length);
        assertTrue(WeaponBeat.LANCE_SWEEP_RIGHT.halfArc() > 90.0 && WeaponBeat.LANCE_SWEEP_RIGHT.halfArc() < 180.0);
    }

    /** They are saved and sent: a number that has been given out stays. */
    @Test
    void idsStayWhatTheyAre() {
        Set<Byte> beats = new HashSet<>();
        for (WeaponBeat beat : WeaponBeat.values()) {
            assertTrue(beats.add(beat.id()), beat.name());
            assertSame(beat, WeaponBeat.fromId(beat.id()));
        }
        assertSame(WeaponBeat.NONE, WeaponBeat.fromId(99));
        assertSame(WeaponBeat.NONE, WeaponBeat.fromId(-1));
        WeaponBeat[] order = {WeaponBeat.NONE, WeaponBeat.LANCE_IMPACT, WeaponBeat.SWORD_DRAW, WeaponBeat.LONGSWORD_SLASH,
                WeaponBeat.GLADIUS_STAB, WeaponBeat.HALBERD_THRUST, WeaponBeat.HALBERD_BRACE, WeaponBeat.CLEAVE,
                WeaponBeat.SHIELD_TAP, WeaponBeat.CROSSBOW_SHOT, WeaponBeat.BOW_SHOT, WeaponBeat.LANCE_THRUST,
                WeaponBeat.LANCE_SWEEP_RIGHT, WeaponBeat.LANCE_SWEEP_LEFT};
        assertEquals(order.length, WeaponBeat.values().length);
        for (int i = 0; i < order.length; i++) {
            assertEquals(i, order[i].id(), order[i].name());
        }

        Set<String> keys = new HashSet<>();
        LegionClass[] arms = {LegionClass.LAMPBEARER_LANCER, LegionClass.VIGIL_SHIELD, LegionClass.BELL_ARCHER, LegionClass.OBSIDIAN_VANGUARD,
                LegionClass.IRONGATE_HALBERDIER, LegionClass.OBSIDIAN_CLEAVER, LegionClass.SILENT_VOLLEY, LegionClass.STANDARD_BEARER};
        assertEquals(arms.length, LegionClass.values().length);
        for (int i = 0; i < arms.length; i++) {
            assertEquals(i, arms[i].id(), arms[i].name());
            assertSame(arms[i], LegionClass.fromId(i));
            assertTrue(keys.add(arms[i].key()));
        }

        NationId[] nations = {NationId.NONE, NationId.CANDELIS, NationId.ORDVARG, NationId.TIDEMARE, NationId.SWAIN};
        assertEquals(nations.length, NationId.values().length);
        for (int i = 0; i < nations.length; i++) {
            assertEquals(i, nations[i].id());
            assertSame(nations[i], NationId.fromId(i));
            assertSame(nations[i], NationId.fromKey(nations[i].key()));
        }
        assertSame(NationId.NONE, NationId.fromKey(null));
        assertSame(NationId.NONE, NationId.fromKey("atlantis"));
    }
}
