package com.fluctlight.mc.core.legion;

import com.fluctlight.mc.core.legion.RelationPolicy.Kind;
import com.fluctlight.mc.core.legion.RelationPolicy.Relation;
import com.fluctlight.mc.core.legion.TreatyLedger.Stance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RelationPolicyTest {
    private final TreatyLedger treaties = new TreatyLedger();

    private Relation white(NationId other, Kind kind, float lambda, boolean provoked) {
        return RelationPolicy.of(treaties, NationId.CANDELIS, other, kind, lambda, provoked);
    }

    @Test
    void whiteAndBlackAreAtWarFromTheStart() {
        assertEquals(Relation.HOSTILE, white(NationId.ORDVARG, Kind.SOLDIER, 0.0f, false));
        assertEquals(Relation.HOSTILE, RelationPolicy.of(treaties, NationId.ORDVARG, NationId.CANDELIS, Kind.SOLDIER, 0.0f, false));
        assertEquals(Relation.NEUTRAL, white(NationId.TIDEMARE, Kind.SOLDIER, 0.0f, false));
        assertEquals(Relation.NEUTRAL, white(NationId.NONE, Kind.PLAYER, 0.0f, false));
    }

    @Test
    void comradesStayComradesEvenAfterAStrayBlow() {
        assertEquals(Relation.FRIEND, white(NationId.CANDELIS, Kind.SOLDIER, -1.0f, true));
    }

    @Test
    void whoServesNobodyIsNoComradeOfOthersWhoDo() {
        assertEquals(Relation.NEUTRAL, RelationPolicy.of(treaties, NationId.NONE, NationId.NONE, Kind.SOLDIER, 0.0f, false));
        assertEquals(Relation.HOSTILE, RelationPolicy.of(treaties, NationId.NONE, NationId.NONE, Kind.SOLDIER, 0.0f, true));
    }

    @Test
    void civiliansAreSparedWhateverTheirNation() {
        assertEquals(Relation.PROTECTED, white(NationId.ORDVARG, Kind.CIVILIAN, -1.0f, true));
    }

    @Test
    void someoneWhoMeansSomethingIsNotStruck() {
        assertEquals(Relation.HOSTILE, white(NationId.ORDVARG, Kind.SOLDIER, RelationPolicy.SPARED, false));
        assertEquals(Relation.NEUTRAL, white(NationId.ORDVARG, Kind.SOLDIER, 0.16f, true));
        assertEquals(Relation.PROTECTED, white(NationId.ORDVARG, Kind.SOLDIER, VisorPolicy.TRUST, false));
        assertEquals(Relation.HOSTILE, white(NationId.ORDVARG, Kind.SOLDIER, Float.NaN, false), "a broken number spares nobody");
    }

    @Test
    void monstersAndThoseWhoStrikeFirstAreFought() {
        assertEquals(Relation.HOSTILE, white(NationId.NONE, Kind.MONSTER, 0.0f, false));
        assertEquals(Relation.HOSTILE, white(NationId.NONE, Kind.PLAYER, 0.0f, true));
        assertEquals(Relation.NEUTRAL, white(NationId.NONE, Kind.BEAST, 0.0f, false));
    }

    @Test
    void everyRealChangeGivesANewRevision() {
        int first = treaties.revision();
        treaties.set(NationId.CANDELIS, NationId.ORDVARG, Stance.WAR);
        treaties.set(NationId.CANDELIS, NationId.CANDELIS, Stance.WAR);
        treaties.set(NationId.NONE, NationId.ORDVARG, Stance.WAR);
        assertEquals(first, treaties.revision(), "nothing has changed");

        treaties.set(NationId.ORDVARG, NationId.CANDELIS, Stance.PEACE);
        assertTrue(treaties.revision() > first);
        assertEquals(Stance.PEACE, treaties.between(NationId.CANDELIS, NationId.ORDVARG));
        assertEquals(Stance.ALLIED, treaties.between(NationId.CANDELIS, NationId.CANDELIS));
        assertEquals(Stance.PEACE, treaties.between(NationId.NONE, NationId.NONE));

        int second = treaties.revision();
        treaties.reset();
        assertTrue(treaties.revision() > second, "an old order must not look like a new one");
        assertEquals(Stance.WAR, treaties.between(NationId.CANDELIS, NationId.ORDVARG));
    }

    @Test
    void aBoltInTheAirHarmsNobodyWithWhomPeaceWasMade() {
        int ordered = treaties.revision();
        assertTrue(RelationPolicy.mayHarm(ordered, treaties.revision(), white(NationId.ORDVARG, Kind.SOLDIER, 0.0f, false)));

        treaties.set(NationId.CANDELIS, NationId.ORDVARG, Stance.PEACE);
        assertFalse(RelationPolicy.mayHarm(ordered, treaties.revision(), white(NationId.ORDVARG, Kind.SOLDIER, 0.0f, false)));
        treaties.set(NationId.CANDELIS, NationId.ORDVARG, Stance.ALLIED);
        assertEquals(Relation.FRIEND, white(NationId.ORDVARG, Kind.SOLDIER, 0.0f, false));
        assertFalse(RelationPolicy.mayHarm(ordered, treaties.revision(), white(NationId.ORDVARG, Kind.SOLDIER, 0.0f, false)));
        treaties.set(NationId.CANDELIS, NationId.ORDVARG, Stance.WAR);
        assertTrue(RelationPolicy.mayHarm(ordered, treaties.revision(), white(NationId.ORDVARG, Kind.SOLDIER, 0.0f, false)), "at war again");
    }

    @Test
    void underTheSameTreatyOnlyFriendsAndTheProtectedAreSafe() {
        assertTrue(RelationPolicy.mayHarm(4, 4, Relation.HOSTILE));
        assertTrue(RelationPolicy.mayHarm(4, 4, Relation.NEUTRAL));
        assertFalse(RelationPolicy.mayHarm(4, 4, Relation.FRIEND));
        assertFalse(RelationPolicy.mayHarm(4, 4, Relation.PROTECTED));
        assertFalse(RelationPolicy.mayHarm(4, 5, Relation.NEUTRAL));
    }
}
