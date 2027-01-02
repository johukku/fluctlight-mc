package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.Site;
import com.fluctlight.mc.core.village.VillageCloth;

/**
 * The town at the crossing: ten houses wall to wall on three chunks by three. One street leads through it from west to
 * east, a lane climbs behind the houses in the north from the street's level to eight above it, and in the south an
 * alley ends in a garden. Nobody has built a wall around it. The backs of the houses are the wall, and every way into
 * the town is a way out of it again.
 *
 * (0, 0, 0) is the north-western corner, on the height of the street; the street lies where z is 21 to 26.
 */
public final class DenseTownBlock {
    public static final String NAME = "DenseTownBlock";
    public static final int SIZE = 48;
    public static final Box BOUNDS = new Box(0, -6, 0, SIZE, 30, SIZE);
    /** Blocks between the corner of the town and the middle of its street. */
    public static final int STREET = 24;
    /** The lane in the north: feet at its lower and at its upper end. */
    static final int LOW = 4;
    static final int HIGH = 8;
    /** Where people meet, on the uppermost of three steps and under the open sky. */
    public static final int[] BELL = {24, LOW, 14};
    public static final int[] BANNER_SEAT = {BELL[0] - 3, BELL[1], BELL[2] - 3};
    public static final int MOST_BEDS = 14;
    /** The yarn the blueprint is drawn with, unless it is told another. */
    public static final VillageCloth CLOTH = VillageCloth.of(5, 0);
    /** The share of the ground that has to be built over. */
    public static final double BUILT = 0.50;

    private DenseTownBlock() {
    }

    public static Works draw() {
        return draw(CLOTH);
    }

    public static Works draw(VillageCloth cloth) {
        Works.Ledger ledger = new Works.Ledger();
        Draft d = new Draft(ArchStyle.FRONTIER);
        raise(new Craft(d, cloth, ledger));
        d.entry(0, 0, STREET).entry(SIZE - 1, 0, STREET);
        ArchBlueprint plan = d.finish(NAME, BOUNDS, Site.flat(0), Side.WEST, new int[]{0, SIZE, 0, 24}, new ArchBlueprint.Approach(-30.5, 1.62, STREET, 1.0, STREET));
        return Works.of(plan, BOUNDS, BUILT, ledger);
    }

    static void raise(Craft c) {
        c = c.in(ArchStyle.FRONTIER);
        ground(c);
        terraces(c);
        new TownHouses(c).raise();
        dais(c);
        street(c);
        alleys(c);
        garden(c);
        ways(c);
    }

    // ---- The ground -----------------------------------------------------------------------------------

    private static void ground(Craft c) {
        c.set(BlockRole.EARTH, 0, -1, 0, SIZE - 1, -1, SIZE - 1);
        // The street, worn in the middle, and a gutter on either side
        c.paint(0, -1, 21, SIZE - 1, -1, 26, (x, y, z) -> z == 21 || z == 26 ? BlockRole.WALKWAY : z == 23 || z == 24 ? c.dice(x, 0, z, 5) == 0 ? BlockRole.ROAD : BlockRole.RUT : BlockRole.ROAD);
        c.paint(16, -1, 11, 31, -1, 20, (x, y, z) -> (x + z) % 5 == 0 ? BlockRole.RUT : BlockRole.ROAD);
        c.paint(16, -1, 27, 18, -1, 47, (x, y, z) -> x == 17 ? BlockRole.ROAD : BlockRole.CURB);
        c.paint(0, -1, 37, SIZE - 1, -1, 39, (x, y, z) -> z == 38 ? BlockRole.ROAD : BlockRole.CURB);
    }

    /** What the upper lane and the houses along it stand on. */
    private static void terraces(Craft c) {
        c.set(BlockRole.BED, 1, 0, 1, 46, LOW - 1, 10);
        c.set(BlockRole.BED, 15, LOW, 1, 46, HIGH - 1, 7).set(BlockRole.BED, 27, LOW, 8, 46, HIGH - 1, 10);
        c.paint(1, LOW - 1, 8, 22, LOW - 1, 10, (x, y, z) -> z == 9 ? BlockRole.ROAD : BlockRole.CURB);
        c.paint(27, HIGH - 1, 8, 46, HIGH - 1, 10, (x, y, z) -> z == 9 ? BlockRole.ROAD : BlockRole.CURB);
        c.steps(BlockRole.STEP, BlockRole.BED, 23, LOW, 8, 1, 0, HIGH - LOW, 3);
        // From the meadow in the west up to the lane
        c.clear(1, 0, 8, 4, LOW + 2, 10);
        c.steps(BlockRole.STEP, BlockRole.BED, 1, 0, 8, 1, 0, LOW, 3);
        // Seen from the north and from the east it is a wall, and has piers as one
        podium(c.at(14, 0, 1, Side.NORTH), 14, LOW);
        podium(c.at(46, 0, 1, Side.NORTH), 32, HIGH);
        podium(c.at(46, 0, 10, Side.EAST), 10, HIGH);
        podium(c.at(1, 0, 1, Side.WEST), 7, LOW);
        // At its upper end the lane looks out over the land
        c.set(BlockRole.PARAPET, 46, HIGH, 8, 46, HIGH, 10).put(FixtureKind.LANTERN, 46, HIGH + 1, 8).put(FixtureKind.FLOWER_POT, 46, HIGH + 1, 10);
        c.put(FixtureKind.BENCH, 45, HIGH, 9, Side.EAST);
    }

    /** A wall that holds earth, and a niche between every two of its piers. */
    static void podium(Craft f, int len, int tall) {
        f.set(BlockRole.BED, 0, 0, 0, len - 1, tall - 1, 0).set(BlockRole.PLINTH, 0, 0, 0, len - 1, 0, 0);
        int[] posts = Townhouse.posts(len);
        for (int i = 0; i < posts.length; i++) {
            f.set(BlockRole.PLINTH, posts[i], -3, 1, posts[i], tall - 3, 1).set(BlockRole.TRIM, BlockShape.stair(0, -1), posts[i], tall - 2, 1);
            if (i + 1 < posts.length) {
                int a = posts[i] + 1;
                int b = posts[i + 1] - 1;
                f.set(BlockRole.BELT, BlockShape.eave(0, -1), a, tall - 1, 1, b, tall - 1, 1);
                int mid = (a + b) / 2;
                f.set(f.dice(mid, 0, 0, 2) == 0 ? BlockRole.MOSS : BlockRole.RECESS, mid, 1, 0, mid, tall - 2, 0);
                if (i % 2 == 1 || posts.length == 2) {
                    f.put(FixtureKind.HANGING_LANTERN, mid, tall - 2, 1);
                } else if (tall > 6) {
                    f.put(FixtureKind.LEAVES, mid, tall - 2, 1).put(FixtureKind.LEAVES, mid, tall - 3, 1);
                }
            }
        }
    }

    // ---- The steps below the bell ---------------------------------------------------------------------

    private static void dais(Craft c) {
        // Two blocks above the square, and two more
        c.set(BlockRole.ASHLAR, 16, 0, 11, 28, 1, 19).set(BlockRole.PLINTH, 16, 0, 19, 28, 0, 19);
        c.set(BlockRole.ASHLAR, 16, 2, 11, 28, 3, 16);
        c.set(BlockRole.WALKWAY, 16, 1, 17, 28, 1, 19).set(BlockRole.WALKWAY, 16, 3, 11, 28, 3, 16);
        c.steps(BlockRole.STEP, BlockRole.ASHLAR, 23, 0, 20, 0, -1, 4, 3);
        // A great spool in the paving below the bell, thread and all
        for (int x = 20; x <= 28; x++) {
            for (int z = 11; z <= 16; z++) {
                double r = Math.hypot(x - BELL[0], z - BELL[2]);
                if (r <= 2.9) {
                    c.set(r > 2.1 ? BlockRole.COPPER : Math.floorMod(x + z, 2) == 0 ? BlockRole.RECESS : BlockRole.WALKWAY, x, 3, z);
                }
            }
        }
        c.put(FixtureKind.BELL, BELL[0], BELL[1], BELL[2], Side.SOUTH);
        // The rim of the uppermost step, open where the stairs arrive
        for (int x = 16; x <= 28; x++) {
            if (x < 22 || x > 26) {
                c.set(BlockRole.PARAPET, x % 3 == 1 ? BlockShape.FULL : BlockShape.SLAB_BOTTOM, x, 4, 16);
            }
        }
        for (int x : new int[]{22, 26}) {
            c.set(BlockRole.TRIM, x, 2, 17, x, 4, 17).put(FixtureKind.LANTERN, x, 5, 17);
            c.set(BlockRole.TRIM, x, 0, 20, x, 2, 20).put(FixtureKind.LANTERN, x, 3, 20);
        }
        c.set(BlockRole.PARAPET, BlockShape.SLAB_BOTTOM, 28, 4, 11, 28, 4, 15);
        c.put(FixtureKind.LANTERN, 16, 4, 15).put(FixtureKind.LANTERN, 27, 4, 11);
        // On the middle step old people sit among flowers
        for (int[] bed : new int[][]{{17, 20}, {27, 28}}) {
            c.set(BlockRole.TURF, bed[0], 2, 17, bed[1], 2, 17);
            c.row(FixtureKind.FLOWER, bed[0], 3, 17, bed[1], 17, Side.SOUTH, bed[0] < 20 ? 14 : 4);
        }
        c.set(BlockRole.ASHLAR, 21, 2, 17);
        c.row(FixtureKind.BENCH, 18, 2, 18, 20, 18, Side.SOUTH).put(FixtureKind.BENCH, 28, 2, 18, Side.SOUTH);
        for (int x = 16; x <= 28; x += 3) {
            if (x != 25 && x != 22) {
                c.set(BlockRole.TRIM, x, 0, 19, x, 2, 19);
            }
        }
        c.put(FixtureKind.FLOWER_POT, 16, 3, 19).put(FixtureKind.LANTERN, 19, 3, 19).put(FixtureKind.FLOWER_POT, 28, 3, 19);
        for (int x : new int[]{17, 20}) {
            c.set(BlockRole.BARS, BlockShape.THIN_X, x + 1, 1, 19).set(BlockRole.BARS, BlockShape.THIN_X, x, 2, 19);
        }
        // Between the steps and the baker: water for everybody, and a stall
        fountain(c);
        stall(c.at(30, 0, 17, Side.EAST), 1);
    }

    /** Water runs out of the wall of the upper lane into a trough, and stays there. */
    private static void fountain(Craft c) {
        c.set(BlockRole.ASHLAR, 29, 0, 11, 31, 0, 12).set(BlockRole.WATER, 30, 0, 11, 30, 0, 11).set(BlockRole.TRIM, 29, 0, 11, 29, 1, 11).set(BlockRole.TRIM, 31, 0, 11, 31, 1, 11);
        c.set(BlockRole.TRIM, 29, 2, 11, 29, 5, 11).set(BlockRole.TRIM, 31, 2, 11, 31, 5, 11).set(BlockRole.TRIM, BlockShape.stair(0, -1), 29, 6, 11, 31, 6, 11);
        c.set(BlockRole.RECESS, 30, 1, 10, 30, 4, 10).set(BlockRole.ACCENT, 30, 2, 10);
        c.set(BlockRole.TRIM, 30, 5, 11).put(FixtureKind.HANGING_LANTERN, 30, 4, 11);
    }

    /** Two blocks deep and three wide, with its back to a wall; whoever buys stands in the south. */
    static void stall(Craft s, int goods) {
        stall(s, goods, 2);
    }

    /** @param tall how high the cloth hangs */
    static void stall(Craft s, int goods, int tall) {
        s.row(FixtureKind.FENCE, -1, 0, 1, -1, 1, Side.SOUTH).row(FixtureKind.FENCE, 1, 0, 1, 1, 1, Side.SOUTH);
        for (int y = 1; y < tall; y++) {
            s.put(FixtureKind.FENCE, -1, y, 1).put(FixtureKind.FENCE, 1, y, 1);
        }
        s.awning(-1, 1, tall, 0, 1);
        s.put(FixtureKind.TABLE, 0, 0, 1).put(FixtureKind.BARREL, -1, 0, 0).put(FixtureKind.CRATE, 1, 0, 0, Side.SOUTH);
        FixtureKind[] first = {FixtureKind.CAKE, FixtureKind.FLOWER_POT, FixtureKind.PUMPKIN_HEAD, FixtureKind.POT};
        FixtureKind[] second = {FixtureKind.HAY, FixtureKind.CANDLES, FixtureKind.POT, FixtureKind.CANDLES};
        s.put(first[goods & 3], 0, 1, 1).put(second[goods & 3], -1, 1, 0);
        s.put(FixtureKind.HANGING_LANTERN, 1, tall - 1, 0);
    }

    // ---- Streets --------------------------------------------------------------------------------------

    private static void street(Craft c) {
        // Carts and heaps on the side where no pillars stand
        c.put(FixtureKind.BARREL, 2, 0, 21).put(FixtureKind.CRATE, 2, 1, 21, Side.SOUTH).put(FixtureKind.HAY, 3, 0, 21);
        c.put(FixtureKind.POT, 33, 0, 21).put(FixtureKind.CRATE, 45, 0, 21, Side.SOUTH).put(FixtureKind.BARREL, 46, 0, 21).put(FixtureKind.LANTERN, 46, 1, 21);
        // Lines of lamps and washing from house to house, above everybody who rides
        line(c, 13, 7);
        line(c, 37, 11);
        line(c, 42, 7);
        // And one over the square, from the smith to the baker
        c.row(FixtureKind.ROPE, 16, 7, 20, 31, 20, Side.SOUTH);
        for (int x : new int[]{18, 22, 26, 30}) {
            c.put(FixtureKind.HANGING_LANTERN, x, 6, 20);
        }
        c.put(FixtureKind.WOOL, 20, 6, 20, Side.SOUTH, c.cloth.dye()).put(FixtureKind.WOOL, 28, 6, 20, Side.SOUTH, c.cloth.dye());
    }

    private static void line(Craft c, int x, int y) {
        c.row(FixtureKind.ROPE, x, y, 22, x, 25, Side.EAST);
        c.put(FixtureKind.HANGING_LANTERN, x, y - 1, 23).put(FixtureKind.WOOL, x, y - 1, 24, Side.EAST, c.cloth.dye());
    }

    private static void alleys(Craft c) {
        // Arches brace the houses of the narrow alley against each other
        for (int z : new int[]{28, 36}) {
            brace(c, z, 3);
        }
        brace(c, 41, 3);
        brace(c, 46, 4);
        c.put(FixtureKind.HANGING_LANTERN, 17, 2, 28).put(FixtureKind.HANGING_LANTERN, 17, 2, 36).put(FixtureKind.HANGING_LANTERN, 17, 2, 41).put(FixtureKind.HANGING_LANTERN, 17, 3, 46);
        for (int x : new int[]{4, 11, 24, 31, 42}) {
            c.beamZ(x, 3, 37, 38).put(FixtureKind.HANGING_LANTERN, x, 2, 38);
        }
        c.put(FixtureKind.BARREL, 16, 0, 34).put(FixtureKind.BARREL, 16, 0, 35).put(FixtureKind.CRATE, 16, 1, 35, Side.EAST);
        c.put(FixtureKind.POT, 18, 0, 30).put(FixtureKind.FLOWER_POT, 18, 0, 29);
        c.put(FixtureKind.CRATE, 1, 0, 37, Side.SOUTH).put(FixtureKind.CRATE, 2, 0, 37, Side.SOUTH).put(FixtureKind.BARREL, 1, 1, 37);
        c.put(FixtureKind.BARREL, 27, 0, 37).put(FixtureKind.BARREL, 28, 0, 37).put(FixtureKind.COMPOSTER, 33, 0, 37).put(FixtureKind.HAY, 38, 0, 37).put(FixtureKind.BENCH, 8, 0, 37, Side.SOUTH).put(FixtureKind.BENCH, 9, 0, 37, Side.SOUTH);
        // On the upper lane
        c.put(FixtureKind.FLOWER_POT, 10, LOW, 10).put(FixtureKind.BARREL, 9, LOW, 10);
        c.set(BlockRole.PARAPET, BlockShape.SLAB_BOTTOM, 27, HIGH, 10, 31, HIGH, 10);
        c.put(FixtureKind.POT, 33, HIGH, 8).put(FixtureKind.CRATE, 34, HIGH, 8, Side.SOUTH);
    }

    private static void brace(Craft c, int z, int y) {
        c.set(BlockRole.ASHLAR, 16, y, z, 18, y, z);
        c.set(BlockRole.TRIM, BlockShape.eave(-1, 0), 16, y - 1, z).set(BlockRole.TRIM, BlockShape.eave(1, 0), 18, y - 1, z);
    }

    /** What the herb woman and the innkeeper share. A gap in the hedge leads to the woods. */
    private static void garden(Craft c) {
        c.set(BlockRole.TURF, 36, -1, 41, 46, -1, 46).set(BlockRole.ROAD, 41, -1, 40, 41, -1, 47).set(BlockRole.ROAD, 37, -1, 43, 45, -1, 43);
        for (int x0 : new int[]{36, 43}) {
            c.set(BlockRole.EARTH, x0, -1, 45, x0 + 3, -1, 46);
            for (int i = 0; i < 4; i++) {
                c.put(i % 2 == 0 ? FixtureKind.FLOWER : FixtureKind.LEAVES, x0 + i, 0, 45, Side.SOUTH, x0 < 40 ? 11 : 4);
                c.put(FixtureKind.LEAVES, x0 + i, 0, 46);
            }
        }
        c.row(FixtureKind.LEAVES, 46, 0, 40, 46, 44, Side.SOUTH);
        // The well
        c.set(BlockRole.ASHLAR, 43, -4, 40, 45, 0, 42).clear(44, 0, 41, 44, 0, 41).set(BlockRole.WATER, 44, -3, 41, 44, -1, 41);
        c.post(43, 1, 2, 41).post(45, 1, 2, 41).beamX(43, 45, 3, 41).put(FixtureKind.CHAIN, 44, 2, 41);
        c.set(BlockRole.TILE, BlockShape.stair(0, 1), 43, 3, 40, 45, 3, 40).set(BlockRole.TILE, BlockShape.stair(0, -1), 43, 3, 42, 45, 3, 42).set(BlockRole.RIDGE, BlockShape.SLAB_BOTTOM, 43, 4, 41, 45, 4, 41);
        c.tree(38, 0, 41, 4, 2).put(FixtureKind.BENCH, 39, 0, 42, Side.EAST).put(FixtureKind.BENCH, 39, 0, 41, Side.EAST);
        c.lamp(40, 0, 46, 1, 0).lamp(42, 0, 44, -1, 0);
        c.put(FixtureKind.WATER_CAULDRON, 36, 0, 41).put(FixtureKind.COMPOSTER, 36, 0, 42);
    }

    // ---- Who gets where -------------------------------------------------------------------------------

    private static void ways(Craft c) {
        c.place("west end", 1, 0, 24, Layer.ROAD).place("square", 24, 0, 22, Layer.ROAD).place("east end", 46, 0, 24, Layer.ROAD);
        c.place("crossing", 17, 0, 24, Layer.ROAD).place("back alley", 17, 0, 38, Layer.ROAD).place("south gap", 17, 0, 47, Layer.ROAD);
        c.place("garden gate", 41, 0, 39, Layer.ROAD).place("garden", 41, 0, 43, Layer.ROAD);
        c.place("meadow", 0, 0, 9, Layer.ROAD).place("lower lane", 12, LOW, 9, Layer.ROAD).place("head of the lane", 19, LOW, 9, Layer.ROAD).place("upper lane", 36, HIGH, 9, Layer.ROAD);
        c.place("bell", 24, LOW, 16, Layer.ROAD).place("upper step", 19, LOW, 13, Layer.ROAD).place("outlook", 44, HIGH, 9, Layer.ROAD);
        c.way(Layer.ROAD, 4, 6, true, "west end", "crossing").way(Layer.ROAD, 4, 6, true, "crossing", "east end");
        c.way(Layer.ROAD, 2, 2, false, "crossing", "back alley", "south gap").way(Layer.ROAD, 2, 2, false, "back alley", "garden gate", "garden");
        c.way(Layer.ROAD, 3, 3, false, "crossing", "square", "bell", "upper step", "head of the lane", "upper lane", "outlook").way(Layer.ROAD, 3, 3, false, "meadow", "lower lane", "head of the lane");
        c.d.lane("street", 0, 23, SIZE, 26, 0, 6);
    }

}
