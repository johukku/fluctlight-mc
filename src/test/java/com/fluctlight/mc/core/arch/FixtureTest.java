package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.ArchBlueprint.Approach;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.Draft.Masonry;
import com.fluctlight.mc.core.arch.FixtureAudit.Report;
import com.fluctlight.mc.core.arch.kit.MonumentalKit;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** What people have put into a building holds on to something, and is in nobody's way. */
class FixtureTest {
    /** A room of 12 by 12, its door in the south. */
    private static Report room(Consumer<Draft> things) {
        ArchBlueprint plan = plan(things);
        return FixtureAudit.audit(plan, ArchGrid.build(plan));
    }

    private static ArchBlueprint plan(Consumer<Draft> things) {
        Draft d = new Draft(ArchStyle.CANDELIS);
        d.mass(new Box(-8, -1, -8, 8, 8, 8), Masonry.of(BlockRole.ASHLAR)).carve(new Box(-6, 0, -6, 6, 5, 6)).carve(new Box(-1, 0, 6, 1, 3, 8));
        d.door("door", 0, 0, 8, 0, 0, 5);
        d.place("door", 0, 0, 7, RouteGraph.Layer.INTERIOR).place("hearth", 0, 0, 0, RouteGraph.Layer.INTERIOR).way("door", "hearth", RouteGraph.Layer.INTERIOR, 2, 3, false);
        things.accept(d);
        return d.finish("room", new Box(-8, -1, -8, 8, 8, 8), Site.flat(0), Side.SOUTH, new int[]{-8, 8, 0, 8}, new Approach(0, 1.62, 200, 0, 0));
    }

    @Test
    void aTurnedRoomTurnsItsFurnitureToo() {
        for (int i = 0; i < 4; i++) {
            int turns = i;
            ArchBlueprint plan = plan(d -> d.turn(turns).furnish(FixtureKind.BENCH, 3, 0, 5, Side.NORTH));
            Fixture f = plan.fixtures().getFirst();
            // It stood with its back to the south wall, and looks toward the middle still
            assertTrue(f.dx() * (f.x() + 0.5) + f.dz() * (f.z() + 0.5) < 0, f.toString());
            assertEquals(5.5, Math.max(Math.abs(f.x() + 0.5), Math.abs(f.z() + 0.5)));
        }
        Fixture mirrored = plan(d -> d.mirror().furnish(FixtureKind.HOOK, 5, 2, 0, Side.WEST)).fixtures().getFirst();
        assertEquals(new Fixture(FixtureKind.HOOK, -6, 2, 0, Side.EAST), mirrored);
    }

    @Test
    void aRoomSomebodyLivesInPasses() {
        Report r = room(d -> d.furnish(FixtureKind.TABLE, -4, 0, -4, Side.SOUTH).furnish(FixtureKind.CANDLE, -4, 1, -4, Side.SOUTH).furnish(FixtureKind.BUNK, 4, 0, -3, Side.NORTH)
                .furnish(FixtureKind.HOOK, 5, 2, 2, Side.WEST).furnish(FixtureKind.HANGING_LANTERN, 2, 4, 2, Side.SOUTH).furnish(FixtureKind.CARPET, 0, 0, 2, Side.SOUTH, 14));
        assertTrue(r.passes(), r.toString());
        assertEquals(6, r.count());
        assertEquals(0, r.beds(), "a bunk is no bed");
    }

    @Test
    void whatHangsInTheAirOrStandsInTheWayIsFound() {
        Report r = room(d -> d.furnish(FixtureKind.LANTERN, 3, 2, 3, Side.SOUTH).furnish(FixtureKind.HOOK, 2, 2, 2, Side.WEST)
                .furnish(FixtureKind.BARREL, 0, 0, 3, Side.SOUTH).furnish(FixtureKind.BARREL, 0, 0, 7, Side.SOUTH).furnish(FixtureKind.SHELF, 7, 0, 0, Side.WEST)
                .furnish(FixtureKind.CARPET, 4, 0, 4, Side.SOUTH).furnish(FixtureKind.STOOL, 4, 0, 4, Side.SOUTH));
        assertEquals(List.of(FixtureKind.LANTERN, FixtureKind.HOOK), r.floating().stream().map(Fixture::kind).toList());
        assertEquals(2, r.intruding().size());
        assertEquals(List.of(FixtureKind.SHELF, FixtureKind.STOOL), r.buried().stream().map(Fixture::kind).toList());
        assertFalse(r.passes());
    }

    @TestFactory
    Stream<DynamicTest> theGreatBuildingsAreFurnishedWithCare() {
        return MonumentalKit.all().stream().map(plan -> DynamicTest.dynamicTest(plan.name(), () -> {
            Report r = FixtureAudit.audit(plan, ArchGrid.build(plan));
            System.out.println(r);
            assertTrue(r.passes(), r.toString());
            assertTrue(r.beds() <= FixtureAudit.MOST_BEDS, r.toString());
            assertEquals(0, r.bells(), "villagers would gather there");
        }));
    }
}
