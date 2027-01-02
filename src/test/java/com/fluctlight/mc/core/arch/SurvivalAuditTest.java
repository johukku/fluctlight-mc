package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.ArchAudit.House;
import com.fluctlight.mc.core.arch.ArchAudit.Report;
import com.fluctlight.mc.core.arch.ArchBlueprint.Approach;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.SurvivalAudit.Room;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/** An auditor who lets everything pass is no use: each of these huts has one thing wrong with it. */
class SurvivalAuditTest {
    private static final Box ROOM = new Box(1, 0, 1, 7, 4, 7);

    /** Eight by eight, with a door in the south, on a yard of the given size. */
    private static Report hut(int yard, double built, Consumer<Draft> inside) {
        Draft d = new Draft(ArchStyle.FRONTIER);
        d.fit(new Box(0, -1, 0, yard, 0, yard), BlockRole.ROAD);
        d.fit(new Box(0, 0, 0, 8, 5, 8), BlockRole.ASHLAR);
        d.fit(ROOM, BlockRole.CLEAR);
        d.fit(new Box(4, 0, 7, 5, 2, 8), BlockRole.CLEAR);
        inside.accept(d);
        d.entry(4, 0, 8);
        Box bounds = new Box(0, -1, 0, yard, 6, yard);
        ArchBlueprint plan = d.finish("Hut", bounds, Site.flat(0), Side.SOUTH, new int[]{0, 8, 0, 5}, new Approach(4, 1.62, 30, 4, 0));
        return SurvivalAudit.audit(plan, ArchGrid.build(plan), List.of(new House("hut", new Box(0, 0, 0, 8, 5, 8), 5)), List.of(new Room("hut", ROOM)), bounds, built);
    }

    private static void furnish(Draft d) {
        d.furnish(FixtureKind.LANTERN, 2, 0, 2, Side.SOUTH).furnish(FixtureKind.BARREL, 1, 0, 1, Side.SOUTH).furnish(FixtureKind.STOOL, 5, 0, 2, Side.SOUTH).furnish(FixtureKind.WORKBENCH, 1, 0, 5, Side.SOUTH);
    }

    private static boolean passes(Report r, String gate) {
        return r.gate(gate).passed();
    }

    @Test
    void aFurnishedHutIsFine() {
        Report r = hut(9, 0.5, SurvivalAuditTest::furnish);
        for (String gate : List.of("built over", "empty floor", "empty rooms", "dark rooms", "rooms shut", "floating fixtures", "buried fixtures")) {
            assertTrue(passes(r, gate), r.toString());
        }
    }

    @Test
    void anEmptyRoomIsSeen() {
        Report r = hut(9, 0.5, d -> {
        });
        assertFalse(passes(r, "empty rooms"), r.toString());
        assertFalse(passes(r, "dark rooms"), r.toString());
    }

    @Test
    void aRoomWithoutALampIsDark() {
        Report r = hut(9, 0.5, d -> d.furnish(FixtureKind.BARREL, 1, 0, 1, Side.SOUTH).furnish(FixtureKind.STOOL, 5, 0, 2, Side.SOUTH).furnish(FixtureKind.WORKBENCH, 1, 0, 5, Side.SOUTH));
        assertTrue(passes(r, "empty rooms"), r.toString());
        assertFalse(passes(r, "dark rooms"), r.toString());
    }

    @Test
    void aHutOnAParadeGroundIsTooLittleTown() {
        Report r = hut(30, 0.5, SurvivalAuditTest::furnish);
        assertFalse(passes(r, "built over"), r.toString());
        assertFalse(passes(r, "empty floor"), r.toString());
    }

    @Test
    void aWalledUpDoorShutsTheRoom() {
        Report r = hut(9, 0.5, d -> {
            furnish(d);
            d.fit(new Box(4, 0, 7, 5, 2, 8), BlockRole.ASHLAR);
        });
        assertFalse(passes(r, "rooms shut"), r.toString());
    }

    @Test
    void aLampInTheAirFloats() {
        Report r = hut(9, 0.5, d -> {
            furnish(d);
            d.furnish(FixtureKind.LANTERN, 4, 2, 4, Side.SOUTH);
        });
        assertFalse(passes(r, "floating fixtures"), r.toString());
    }
}
