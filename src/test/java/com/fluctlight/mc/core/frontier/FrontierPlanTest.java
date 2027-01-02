package com.fluctlight.mc.core.frontier;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchChunk;
import com.fluctlight.mc.core.arch.ArchCompiler;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.RouteGraph;
import com.fluctlight.mc.core.arch.kit.CanopyBridgePrototype;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrontierPlanTest {
    private static final FrontierPlan PLAN = FrontierPlan.get();

    // ---- The land -------------------------------------------------------------------------------------

    @Test
    void theGorgeIsTheOneTheBridgeWasDrawnFor() {
        Box b = CanopyBridgePrototype.BOUNDS;
        for (int x = b.x0() - 40; x < b.x1() + 40; x++) {
            for (int z = b.z0() - 4; z < b.z1() + 4; z++) {
                assertEquals(CanopyBridgePrototype.GORGE.surface(x, z), PLAN.ground().surface(x, z), "land at " + x + " " + z);
                assertEquals(CanopyBridgePrototype.GORGE.water(x, z), PLAN.ground().water(x, z), "water at " + x + " " + z);
            }
        }
    }

    @Test
    void bothFieldsAreLevelAndOpenForAnArmy() {
        for (int side = -1; side <= 1; side += 2) {
            for (int x = 176; x < FrontierPlan.GATE_FRONT; x++) {
                for (int z = -192; z < 192; z++) {
                    assertEquals(FrontierGround.PLAIN, PLAN.ground().surface(side * x, z), () -> "field");
                }
            }
        }
        assertEquals(288, FrontierPlan.GATE_FRONT - 176);
    }

    @Test
    void theRiverNeverLeavesItsBedAndTheGorgeNeverEnds() {
        for (int z = -6000; z <= 6000; z += 37) {
            int middle = (int) Math.round(FrontierGround.course(z));
            assertTrue(PLAN.ground().water(middle, z) == FrontierGround.RIVER && PLAN.ground().surface(middle, z) < FrontierGround.RIVER - 6, "dry at " + z);
            assertTrue(PLAN.ground().surface(middle - FrontierGround.RIM - 60, z) > FrontierGround.PLAIN - 12, "no western rim at " + z);
            assertTrue(PLAN.ground().surface(middle + FrontierGround.RIM + 60, z) > FrontierGround.PLAIN - 12, "no eastern rim at " + z);
        }
    }

    @Test
    void theSeedHasNoSayWhereAnybodyBuilds() {
        for (ArchBlueprint work : PLAN.works()) {
            Box b = work.bounds();
            assertTrue(FrontierGround.isSettled(b.x0(), b.z0()) && FrontierGround.isSettled(b.x1(), b.z1()), work.name());
            for (int[] at : new int[][]{{b.x0(), b.z0()}, {b.x1(), b.z1()}, {b.x0(), b.z1()}, {b.x1(), b.z0()}}) {
                assertEquals(PLAN.ground().surface(at[0], at[1]), PLAN.ground().surface(at[0], at[1], 1.0), work.name());
            }
        }
        assertTrue(PLAN.ground().surface(1500, 0, 1.0) > PLAN.ground().surface(1500, 0, -1.0) + 50);
    }

    @Test
    void wallsEndInHills() {
        for (int x : new int[]{FrontierPlan.WHITE_X, FrontierPlan.BLACK_X}) {
            assertEquals(FrontierGround.PLAIN, PLAN.ground().surface(x, 800));
            assertTrue(PLAN.ground().surface(x, 1098) > FrontierGround.PLAIN + 25 && PLAN.ground().surface(x, -1098) > FrontierGround.PLAIN + 25, "the wall just stops at " + x);
        }
    }

    // ---- What stands on it ----------------------------------------------------------------------------

    @Test
    void theVillageIsWhereItWasPromised() {
        List<int[]> bells = PLAN.settlement().fixtures().stream().filter(f -> f.kind() == FixtureKind.BELL).map(f -> new int[]{f.x(), f.y(), f.z()}).toList();
        assertEquals(1, bells.size());
        assertEquals(FrontierPlan.VILLAGE_X, bells.getFirst()[0]);
        assertEquals(FrontierGround.PLAIN + 12, bells.getFirst()[1]);
        assertEquals(FrontierPlan.VILLAGE_Z, bells.getFirst()[2]);
        // From the face of the white wall, which is 12 blocks in front of its middle line
        int fromWall = FrontierPlan.VILLAGE_X - FrontierPlan.WHITE_X - 12;
        assertTrue(fromWall >= 96 && fromWall <= 104, "bell " + fromWall + " from the wall");
        assertEquals(1, PLAN.works().stream().flatMap(w -> w.fixtures().stream()).filter(f -> f.kind() == FixtureKind.BELL).count());
        // Nothing of it reaches the field of battle
        assertTrue(PLAN.settlement().bounds().z1() <= -192, "the village ends at " + PLAN.settlement().bounds().z1());
    }

    @Test
    void noWildThingComesNear() {
        for (ArchBlueprint work : PLAN.works()) {
            Box b = work.bounds();
            for (int cx = b.x0() >> 4; cx <= b.x1() >> 4; cx++) {
                for (int cz = b.z0() >> 4; cz <= b.z1() >> 4; cz++) {
                    assertTrue(PLAN.isNearWorks(cx, cz));
                }
            }
        }
        for (int x = -460; x < 460; x += 3) {
            for (int z = -190; z < 190; z += 3) {
                assertTrue(!PLAN.mayGrow(x, z), "a tree in the way of an army at " + x + " " + z);
            }
        }
    }

    @Test
    void chunksDoNotCareWhoAsksFirst() {
        List<int[]> chunks = new ArrayList<>();
        // The seams between the bridge, the paths, the walls and the village
        for (int[] at : new int[][]{{-12, 0}, {-29, 0}, {28, 2}, {-9, -18}, {-32, -19}, {-25, -19}, {-21, -18}, {34, 20}, {-32, 62}, {-4, 7}}) {
            for (int i = 0; i < 4; i++) {
                chunks.add(new int[]{at[0] + (i & 1), at[1] + (i >> 1)});
            }
        }
        Map<String, Integer> first = prints(chunks, false);
        Collections.shuffle(chunks, new Random(3));
        assertEquals(first, prints(chunks, true));
    }

    private static Map<String, Integer> prints(List<int[]> chunks, boolean together) {
        List<ArchCompiler> masons = PLAN.works().stream().map(ArchCompiler::new).toList();
        return (together ? chunks.parallelStream() : chunks.stream())
                .collect(Collectors.toConcurrentMap(c -> Arrays.toString(c), c -> masons.stream().map(m -> m.chunk(c[0], c[1]).hashCode()).toList().hashCode()));
    }

    // ---- Ways -----------------------------------------------------------------------------------------

    @Test
    void onePathLeadsFromTheInnToTheKillingGroundOfTheBlackGate() {
        RouteGraph ways = PLAN.routes();
        String[] stops = {"inn", "path/rim/ramp", "path/dock", "bridge/west/north/tower/stair96", "bridge/under/middle", "bridge/deck/middle", "black/gate/road/court"};
        double length = 0.0;
        for (int i = 1; i < stops.length; i++) {
            RouteGraph.Route r = ways.route(ways.node(stops[i - 1]), ways.node(stops[i]), e -> true);
            assertNotNull(r, "no way from " + stops[i - 1] + " to " + stops[i]);
            length += r.nodes().size() < 2 ? 0.0 : walked(r);
        }
        double minutes = length / 4.3 / 60.0;
        assertTrue(minutes > 6.0 && minutes < 14.0, "it takes " + minutes + " minutes");
        // And a rider gets down to the river and up again without dismounting
        assertNotNull(ways.route(ways.node("path/village/edge"), ways.node("path/dock"), RouteGraph.Traveller.MOUNTED), "the ramp is not for riders");
    }

    private static double walked(RouteGraph.Route r) {
        double n = 0.0;
        for (int i = 1; i < r.nodes().size(); i++) {
            RouteGraph.Node a = r.nodes().get(i - 1);
            RouteGraph.Node b = r.nodes().get(i);
            n += Math.sqrt(Math.pow(a.x() - b.x(), 2) + Math.pow(a.y() - b.y(), 2) + Math.pow(a.z() - b.z(), 2));
        }
        return n;
    }

    /** What stands in the world around the village and the gorge, land included, as somebody on foot meets it. */
    private static final class Country {
        private final List<ArchCompiler> masons = PLAN.works().stream().map(ArchCompiler::new).toList();
        private final Map<Long, List<ArchChunk>> chunks = new HashMap<>();

        int cell(int x, int y, int z) {
            List<ArchChunk> here = chunks.computeIfAbsent((long) (x >> 4) << 32 | (z >> 4) & 0xFFFFFFFFL, k -> masons.stream().filter(m -> {
                Box b = m.plan().bounds();
                return (x >> 4) * 16 < b.x1() && (x >> 4) * 16 + 16 > b.x0() && (z >> 4) * 16 < b.z1() && (z >> 4) * 16 + 16 > b.z0();
            }).map(m -> m.chunk(x >> 4, z >> 4)).toList());
            int found = Cell.NONE;
            for (ArchChunk c : here) {
                int cell = c.cell(x & 15, y, z & 15);
                found = cell == Cell.NONE ? found : cell;
            }
            return found;
        }

        /** Twice the height of the top of what fills this block, from 0 for nothing to 2 for all of it. */
        int fill(int x, int y, int z) {
            int cell = cell(x, y, z);
            if (Cell.isVoid(cell)) {
                return cell == Cell.NONE && y < PLAN.ground().surface(x, z) ? 2 : 0;
            }
            return !Cell.isMass(cell) ? 0 : Cell.shape(cell) == BlockShape.SLAB_BOTTOM || Cell.shape(cell).isStair() ? 1 : 2;
        }

        boolean isWater(int x, int y, int z) {
            return y < PLAN.ground().water(x, z) && fill(x, y, z) == 0;
        }
    }

    /** On foot, no step higher than one block and no fall deeper than three. */
    private static boolean walks(Country land, int[] from, int[] to, Box within) {
        BitSet seen = new BitSet();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        open.add(from);
        while (!open.isEmpty()) {
            int[] at = open.poll();
            if (Math.abs(at[0] - to[0]) <= 1 && Math.abs(at[1] - to[1]) <= 1 && Math.abs(at[2] - to[2]) <= 1) {
                return true;
            }
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = at[0] + d[0];
                int z = at[2] + d[1];
                for (int y = at[1] + 1; y >= at[1] - 3; y--) {
                    if (!within.contains(x, y, z) || y > at[1] && land.fill(at[0], at[1] + 2, at[2]) > 0) {
                        continue;
                    }
                    boolean stands = land.fill(x, y - 1, z) > 0 && land.fill(x, y, z) < 2 && land.fill(x, y + 1, z) == 0 && !land.isWater(x, y, z);
                    if (stands) {
                        int i = ((x - within.x0()) * within.depth() + z - within.z0()) * within.height() + y - within.y0();
                        if (!seen.get(i)) {
                            seen.set(i);
                            open.add(new int[]{x, y, z});
                        }
                        break;
                    }
                    if (land.fill(x, y, z) == 2) {
                        break;
                    }
                }
            }
        }
        return false;
    }

    @Test
    void everyStepOfTheWayDownAndUpAgainCanBeWalked() {
        Country land = new Country();
        int[] inn = FrontierPlan.awakening();
        int[] rim = {-178, FrontierGround.PLAIN, GorgePath.RAMP_Z0 + 4};
        int[] dock = {-42, FrontierGround.BANK, -286};
        assertTrue(walks(land, inn, rim, new Box(FrontierPlan.VILLAGE_X - 90, 130, -380, -170, 170, -200)), "from the inn to the rim");
        assertTrue(walks(land, rim, dock, new Box(-182, 60, GorgePath.RAMP_Z0, -20, 150, GorgePath.RAMP_Z1 + 4)), "down the ramp to the dock");
        assertTrue(walks(land, new int[]{-194, FrontierGround.PLAIN, -228}, dock, new Box(-196, 60, -300, -20, 150, -224)), "down the stairs to the dock");
        RouteGraph ways = PLAN.routes();
        RouteGraph.Node pier = ways.node("bridge/west/north/tower/valley");
        RouteGraph.Node deck = ways.node("bridge/deck/west/north");
        assertTrue(walks(land, dock, new int[]{pier.x(), pier.y(), pier.z()}, new Box(-130, 60, -300, -20, 80, -100)), "along the river to the pier");
        assertTrue(walks(land, new int[]{pier.x(), pier.y(), pier.z()}, new int[]{deck.x(), deck.y(), deck.z()}, new Box(-100, 60, -150, -20, 150, -90)), "up through the pier to the square");
        assertTrue(walks(land, new int[]{-340, FrontierGround.PLAIN, 0}, new int[]{-150, FrontierGround.PLAIN, 0}, new Box(-345, 140, -30, -140, 150, 30)), "over the field onto the bridge");
        RouteGraph.Node court = ways.node("black/gate/road/court");
        assertTrue(walks(land, new int[]{-150, FrontierGround.PLAIN, 0}, new int[]{340, FrontierGround.PLAIN, 0}, new Box(-155, 140, -30, 345, 150, 30)), "across the whole bridge");
        assertTrue(walks(land, new int[]{340, FrontierGround.PLAIN, 0}, new int[]{court.x(), court.y(), court.z()}, new Box(335, 140, -30, court.x() + 4, 152, 30)), "into the killing ground of the black gate");
    }

    @Test
    void everyNeighbourHasRoomToStand() {
        Country land = new Country();
        assertTrue(FrontierPlan.neighbours().size() >= 10);
        for (int[] at : FrontierPlan.neighbours()) {
            assertTrue(land.fill(at[0], at[1] - 1, at[2]) == 2 && land.fill(at[0], at[1], at[2]) == 0 && land.fill(at[0], at[1] + 1, at[2]) == 0, "somebody is stuck at " + Arrays.toString(at));
        }
    }

    @Test
    void theRampFallsByOneInEightAndNeverByMoreThanHalfABlockAtOnce() {
        for (int leg = 0; leg < GorgePath.legs(); leg++) {
            int[] before = GorgePath.rampAt(leg, 0);
            for (int along = 1; along < GorgePath.legLength(); along++) {
                int[] now = GorgePath.rampAt(leg, along);
                assertTrue(before[1] - now[1] >= 0 && before[1] - now[1] <= 1, "leg " + leg + " at " + along);
                before = now;
            }
            if (leg + 1 < GorgePath.legs()) {
                assertEquals(before[1], GorgePath.rampAt(leg + 1, 0)[1], "turn after leg " + leg);
            } else {
                assertEquals(2 * FrontierGround.BANK, before[1]);
            }
        }
    }
}
