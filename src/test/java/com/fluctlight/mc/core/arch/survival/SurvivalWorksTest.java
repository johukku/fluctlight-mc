package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.ArchAudit;
import com.fluctlight.mc.core.arch.ArchGrid;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureAudit;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.RouteGraph;
import com.fluctlight.mc.core.village.VillageCloth;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The places people are meant to live in: full, lit, furnished, and small enough to walk through. */
class SurvivalWorksTest {
    private static final Map<Works, ArchGrid> ALL = new LinkedHashMap<>();
    private static Works town;
    private static Works bridge;
    private static Works white;
    private static Works black;
    private static Works slice;

    @BeforeAll
    static void draw() {
        town = DenseTownBlock.draw();
        bridge = TwoTierStoneBridge.draw();
        white = CompactWhiteGatehouse.draw();
        black = CompactBlackGatehouse.draw();
        slice = SurvivalBorderSlice.draw();
        for (Works w : List.of(town, bridge, white, black, slice)) {
            ALL.put(w, ArchGrid.build(w.plan()));
        }
    }

    @Test
    void everyGateIsPassed() {
        ALL.forEach((works, grid) -> {
            ArchAudit.Report report = works.audit(grid);
            System.out.println(report);
            assertTrue(report.passed(), report.name() + ": " + report.failures());
        });
    }

    @Test
    void theTownIsFullOfHouses() {
        assertTrue(town.houses().size() >= 8 && town.houses().size() <= 10, town.houses().size() + " houses");
        ArchAudit.Report report = town.audit(ALL.get(town));
        assertTrue(report.gate("built over").value() >= 0.50);
        assertTrue(report.gate("empty floor").value() <= 10);
        assertTrue(report.gate("blank run").value() <= 8);
        assertEquals(48, DenseTownBlock.BOUNDS.width());
        assertEquals(48, DenseTownBlock.BOUNDS.depth());
        int inn = town.houses().stream().mapToInt(ArchAudit.House::ridge).max().orElseThrow() / 2; // ridges are measured in half blocks
        assertTrue(inn >= 22 && inn <= 26, "the inn is " + inn + " blocks tall");
    }

    @Test
    void oneBellUnderTheSkyAndASeatForTheBanner() {
        for (Works w : List.of(town, slice)) {
            ArchGrid grid = ALL.get(w);
            assertEquals(1, w.plan().fixtures().stream().filter(f -> f.kind() == FixtureKind.BELL).count());
            int[] bell = w.bell();
            assertTrue(w.beds().size() <= DenseTownBlock.MOST_BEDS && w.beds().size() >= 8, w.beds().size() + " beds");
            Set<String> taken = new HashSet<>();
            w.plan().fixtures().forEach(f -> FixtureAudit.places(f).forEach(p -> taken.add(p[0] + " " + p[1] + " " + p[2])));
            int x = bell[0] - 3;
            int z = bell[2] - 3;
            assertEquals(ArchGrid.Body.FULL, grid.body(x, bell[1] - 1, z), "nothing to stand the mast on");
            for (int y = bell[1]; y < w.plan().bounds().y1(); y++) {
                assertTrue(Cell.isVoid(grid.cell(x, y, z)) && !taken.contains(x + " " + y + " " + z), "above the seat at " + y);
                assertTrue(Cell.isVoid(grid.cell(bell[0], y, bell[2])), "a roof over the bell at " + y);
            }
        }
        assertArrayEquals(DenseTownBlock.BELL, town.bell());
        assertEquals(0, bridge.beds().size() + white.beds().size() + black.beds().size());
        assertNull(bridge.bell());
        assertNull(white.bell());
        assertNull(black.bell());
    }

    private static Box solid(Works w, String part) {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        ArchGrid grid = ALL.get(w);
        Box lot = w.lot();
        for (int x = lot.x0(); x < lot.x1(); x++) {
            for (int z = lot.z0(); z < lot.z1(); z++) {
                for (int y = 0; y < lot.y1(); y++) {
                    if (Cell.isMass(grid.cell(x, y, z))) {
                        b = new int[]{Math.min(b[0], x), Math.min(b[1], y), Math.min(b[2], z), Math.max(b[3], x + 1), Math.max(b[4], y + 1), Math.max(b[5], z + 1)};
                    }
                }
            }
        }
        assertTrue(b[0] < b[3], part);
        return new Box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    @Test
    void theGatesAreCompactAndNeitherIsAMirrorOfAnything() {
        for (Works w : List.of(white, black)) {
            Box b = solid(w, w.plan().name());
            System.out.println(w.plan().name() + " " + b);
            assertTrue(b.width() >= 26 && b.width() <= 34, "wide " + b.width());
            assertTrue(b.depth() >= 20 && b.depth() <= 26, "deep " + b.depth());
            assertTrue(b.y1() >= 34 && b.y1() <= 41, "tall " + b.y1());
            ArchGrid grid = ALL.get(w);
            int same = 0;
            int all = 0;
            for (int x = 1; x < 16; x++) {
                for (int z = b.z0(); z < b.z1(); z++) {
                    for (int y = 0; y < b.y1(); y++) {
                        boolean right = Cell.isMass(grid.cell(x, y, z));
                        boolean left = Cell.isMass(grid.cell(-x, y, z));
                        all += right || left ? 1 : 0;
                        same += right && left ? 1 : 0;
                    }
                }
            }
            assertTrue(same < 0.6 * all, w.plan().name() + " looks the same from both sides: " + same + " of " + all);
        }
    }

    @Test
    void theBridgeHasASecondStreetBelow() {
        assertEquals(40, 2 * TwoTierStoneBridge.HALF);
        assertEquals(-8, TwoTierStoneBridge.PATH);
        ArchGrid grid = ALL.get(bridge);
        boolean water = false;
        for (int z = -20; z <= 20; z++) {
            water |= Cell.role(grid.cell(0, TwoTierStoneBridge.PATH - 3, z)) == BlockRole.WATER;
        }
        assertTrue(water, "no river");
    }

    @Test
    void everybodyGetsFromOneEndToTheOther() {
        RouteGraph routes = SurvivalBorderSlice.routes();
        RouteGraph.Node west = routes.nearest(SurvivalBorderSlice.WEST_END, 0, 0);
        RouteGraph.Node east = routes.nearest(SurvivalBorderSlice.EAST_END, 0, 0);
        assertNotNull(west);
        assertNotNull(east);
        RouteGraph.Route route = routes.route(west, east, e -> true);
        assertNotNull(route, "no way from " + west + " to " + east);
        int length = SurvivalBorderSlice.EAST_END - SurvivalBorderSlice.WEST_END + 1;
        assertTrue(length >= 120 && length <= 145, length + " blocks long");
        assertTrue(route.length() >= 100.0, "only " + route.length());
    }

    /** Whoever lives there mends with their own yarn, and nothing else about the town changes with it. */
    @Test
    void theClothIsTheOnlyThingThatChanges() {
        Works other = DenseTownBlock.draw(VillageCloth.of(9, 1));
        assertEquals(ALL.get(town), ArchGrid.build(other.plan()));
        assertEquals(town.plan().fixtures().size(), other.plan().fixtures().size());
        boolean differs = false;
        for (int i = 0; i < town.plan().fixtures().size(); i++) {
            Fixture a = town.plan().fixtures().get(i);
            Fixture b = other.plan().fixtures().get(i);
            assertEquals(a.kind(), b.kind());
            differs |= a.tint() != b.tint();
        }
        assertTrue(differs, "the awnings are the same in every town");
    }

    /** A town is no stock of iron, and a smithy no lake of fire. */
    @Test
    void theWorkshopsHaveWhatTheyWorkWith() {
        Set<String> rooms = new HashSet<>();
        town.rooms().forEach(r -> rooms.add(r.name()));
        System.out.println(rooms);
        for (FixtureKind kind : List.of(FixtureKind.ANVIL, FixtureKind.LOOM, FixtureKind.OVEN, FixtureKind.BED, FixtureKind.LANTERN, FixtureKind.FLOWER_BOX, FixtureKind.SIGN_BOARD)) {
            assertTrue(town.plan().fixtures().stream().anyMatch(f -> f.kind() == kind), "no " + kind);
        }
        Set<Integer> dyes = new HashSet<>();
        town.plan().fixtures().stream().filter(f -> f.kind() == FixtureKind.WOOL).forEach(f -> dyes.add(f.tint()));
        dyes.remove(Fixture.PLAIN);
        assertEquals(16, dyes.size(), "colours at the tailor's: " + dyes);
    }
}
