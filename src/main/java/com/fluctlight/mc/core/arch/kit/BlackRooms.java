package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.FixtureKind;

/**
 * Who lives behind the black gate. Every room has three things no inventory asks for: something somebody has just put
 * down, something that belongs to one person and comes from a village, and a floor worn where everybody walks.
 *
 * The rooms of the keep lie at x 34..49 and z -14..1 on every floor, the stairs behind z = -14 between x 38 and 45; the
 * rooms of a bastion at x -11..11 and z -2..14, the stairs at x -4..3.
 */
final class BlackRooms {
    private static final Side N = Side.NORTH;
    private static final Side E = Side.EAST;
    private static final Side S = Side.SOUTH;
    private static final Side W = Side.WEST;
    private static final int WHITE = 0;
    private static final int ORANGE = 1;
    private static final int YELLOW = 4;
    private static final int GRAY = 7;
    private static final int CYAN = 9;
    private static final int BLUE = 11;
    private static final int RED = 14;
    private static final int BLACK = 15;

    private BlackRooms() {
    }

    static void keep(Draft k, boolean east) {
        if (east) {
            hall(k);
            mapRoom(k, 64);
        } else {
            fieldForge(k);
            quarters(k, 64);
        }
        barracks(k, 20, east ? CYAN : YELLOW);
        barracks(k, 44, east ? ORANGE : BLUE);
        furnace(k, 78, east);
        loft(k, 115, east);
        for (int y : new int[]{0, 20, 44, 64, 78}) {
            // In the pilasters, where nobody walks into them
            for (int[] at : new int[][]{{34, -9}, {34, -3}, {48, -9}, {39, 0}, {45, 0}}) {
                k.paint(new Box(at[0], y + 4, at[1], at[0] + 1, y + 5, at[1] + 1), BlockRole.LAMP);
            }
        }
    }

    static void bastion(Draft t, boolean east) {
        armory(t, east);
        ballista(t, 16, false);
        ballista(t, 28, true);
        ballista(t, 40, false);
        winch(t, 56);
        for (int y : new int[]{0, 16, 28, 40, 56}) {
            for (int[] at : new int[][]{{-11, 9}, {10, 3}, {10, 9}, {-6, 13}, {0, 13}, {6, 13}, {6, -2}}) {
                t.paint(new Box(at[0], y + 4, at[1], at[0] + 1, y + 5, at[1] + 1), BlockRole.LAMP);
            }
        }
    }

    private static void wear(Draft d, int x0, int z0, int x1, int z1, int y) {
        d.paint(new Box(x0, y - 1, z0, x1, y, z1), BlockRole.RUT);
    }

    /** A lantern that hangs so low that it lights faces; the ceiling is eight above the floor. */
    private static void lantern(Draft d, int x, int y, int z, int ceiling, int down) {
        for (int i = 1; i < down; i++) {
            d.furnish(FixtureKind.CHAIN, x, y + ceiling - i, z, N);
        }
        d.furnish(FixtureKind.HANGING_LANTERN, x, y + ceiling - down, z, N);
    }

    // ---- The keep -------------------------------------------------------------------------------------

    /** Ground floor of the east side: whoever comes off watch leaves the wet things here. */
    private static void hall(Draft k) {
        wear(k, 36, -9, 46, -7, 0);
        lantern(k, 40, 0, -4, 9, 4);
        for (int x = 36; x <= 38; x++) {
            k.furnish(FixtureKind.LANCE, x, 0, 0, N);
        }
        k.furnish(FixtureKind.BENCH, 41, 0, 0, N).furnish(FixtureKind.BENCH, 42, 0, 0, N).furnish(FixtureKind.BENCH, 44, 0, 0, N);
        k.furnish(FixtureKind.WATER_CAULDRON, 47, 0, 0, N).furnish(FixtureKind.BARREL, 48, 0, -2, W).furnish(FixtureKind.CARPET, 48, 1, -2, W, CYAN);
        k.furnish(FixtureKind.PLATE, 40, 1, 0, N).furnish(FixtureKind.TRAPDOOR_FLAT, 43, 0, -1, N);
    }

    /** Ground floor of the west side: one hearth, two anvils, and the shields that wait for them. */
    private static void fieldForge(Draft k) {
        wear(k, 36, -9, 46, -7, 0);
        wear(k, 40, -7, 42, -2, 0);
        lantern(k, 41, 0, -4, 9, 4);
        k.furnish(FixtureKind.BLAST_FURNACE, 40, 0, 0, N).furnish(FixtureKind.BLAST_FURNACE, 41, 0, 0, N).furnish(FixtureKind.FURNACE, 42, 0, 0, N);
        k.furnish(FixtureKind.BARREL, 43, 0, 0, N).furnish(FixtureKind.CANDLES, 43, 1, 0, N);
        k.furnish(FixtureKind.ANVIL, 38, 0, -3, E).furnish(FixtureKind.ANVIL, 43, 0, -3, E);
        k.furnish(FixtureKind.WATER_CAULDRON, 44, 0, -1, N).furnish(FixtureKind.GRINDSTONE, 36, 0, -4, E);
        // The heap of shields against the wall, and the one somebody is at work on
        for (int z = -5; z <= -1; z += 1) {
            if (z != -3) {
                k.furnish(FixtureKind.PLATE, 48, 0, z, W);
            }
        }
        k.furnish(FixtureKind.PLATE, 48, 1, -2, W).furnish(FixtureKind.PLATE, 48, 1, -1, W);
        k.furnish(FixtureKind.TRAPDOOR_FLAT, 43, 0, -4, N);
        k.furnish(FixtureKind.DARK_IRON, 47, 0, -1, N);
        k.furnish(FixtureKind.BENCH, 35, 0, -2, E).furnish(FixtureKind.CARPET, 35, 0, -1, E, YELLOW);
        k.furnish(FixtureKind.HOOK, 34, 2, -2, E).furnish(FixtureKind.HOOK, 34, 2, -4, E);
    }

    /** Twelve sleep here, in two tiers. From the bells to the walkway on the wall it is two doors. */
    private static void barracks(Draft k, int y, int home) {
        wear(k, 44, -14, 46, -3, y);
        int n = 0;
        for (int tier = 0; tier <= 3; tier += 3) {
            for (int x : new int[]{37, 40, 42}) {
                // One of them lies differently from all the others
                k.furnish(FixtureKind.BUNK, x, y + tier, -1, S, ++n == 2 ? home : RED);
            }
            for (int z : new int[]{-12, -7, -5}) {
                k.furnish(FixtureKind.BUNK, 35, y + tier, z, W, ++n == 11 ? GRAY : RED);
            }
        }
        for (int i = 0; i < 3; i++) {
            k.furnish(FixtureKind.FENCE, 41, y + i, -1, N).furnish(FixtureKind.FENCE, 35, y + i, -6, E);
        }
        for (int i = 0; i < 4; i++) {
            k.furnish(FixtureKind.LADDER, 35, y + i, -9, E).furnish(FixtureKind.LADDER, 39, y + i, -1, N);
        }
        for (int i = 0; i < 2; i++) {
            k.furnish(FixtureKind.CRATE, 36, y, -12 + 7 * i, E);
        }
        k.furnish(FixtureKind.CRATE, 42, y, -2, N).furnish(FixtureKind.CRATE, 37, y, -2, N);
        // Out of one box hangs the cloth of a village
        k.furnish(FixtureKind.CARPET, 36, y + 1, -5, E, home);
        k.furnish(FixtureKind.WATER_CAULDRON, 39, y, -5, N);
        k.furnish(FixtureKind.TABLE, 39, y, -8, N).furnish(FixtureKind.TABLE, 39, y, -9, N);
        k.furnish(FixtureKind.CAKE, 39, y + 1, -8, N).furnish(FixtureKind.CANDLE, 39, y + 1, -9, N);
        k.furnish(FixtureKind.BENCH, 38, y, -8, E).furnish(FixtureKind.BENCH, 40, y, -9, W);
        for (int z = -12; z <= -10; z++) {
            if (z != -11) {
                k.furnish(FixtureKind.LANCE, 48, y, z, W);
            }
            k.furnish(FixtureKind.HOOK, 48, y + 2, z, W);
        }
        lantern(k, 39, y, -6, 9, 4);
    }

    /** The gorge, the river, the bridge and both walls, one block for every forty; the candles are those who still stand. */
    private static void mapRoom(Draft k, int y) {
        wear(k, 41, -14, 43, -7, y);
        wear(k, 43, -11, 49, -9, y);
        for (int x = 37; x <= 45; x++) {
            for (int z = -6; z <= -2; z++) {
                boolean bridge = z == -4;
                if (x >= 40 && x <= 42) {
                    if (bridge) {
                        k.furnish(FixtureKind.TABLE, x, y, z, N);
                    } else {
                        k.furnish(FixtureKind.CARPET, x, y, z, N, x == 41 ? BLUE : GRAY);
                    }
                } else if (x < 40) {
                    k.furnish(FixtureKind.WOOL, x, y, z, N, WHITE);
                } else {
                    k.furnish(FixtureKind.DARK_IRON, x, y, z, N);
                }
            }
        }
        for (int z = -6; z <= -2; z++) {
            if (z != -4) {
                k.furnish(FixtureKind.CARPET, 37, y + 1, z, N, BLUE).furnish(FixtureKind.CARPET, 45, y + 1, z, N, RED);
            }
        }
        k.furnish(FixtureKind.CANDLES, 38, y + 1, -4, N, WHITE).furnish(FixtureKind.CANDLES, 39, y + 1, -5, N, WHITE).furnish(FixtureKind.CANDLE, 39, y + 1, -3, N, WHITE);
        k.furnish(FixtureKind.CANDLE, 40, y + 1, -4, N, WHITE).furnish(FixtureKind.CANDLES, 42, y + 1, -4, N, RED);
        k.furnish(FixtureKind.CANDLES, 43, y + 1, -3, N, RED).furnish(FixtureKind.CANDLES, 43, y + 1, -5, N, RED).furnish(FixtureKind.CANDLES, 44, y + 1, -4, N, RED);
        // One squad has been moved off the board and not put back
        k.furnish(FixtureKind.COLD_CANDLES, 44, y + 1, -6, N, WHITE);
        for (int x = 37; x <= 45; x += 2) {
            if (x != 43) {
                k.furnish(FixtureKind.BENCH, x, y, -7, S);
            }
            k.furnish(FixtureKind.BENCH, x, y, -1, N);
        }
        for (int z = -5; z <= -3; z++) {
            k.furnish(FixtureKind.BENCH, 46, y, z, W);
        }
        // Whose chair this is one sees from the cloth behind it
        k.furnish(FixtureKind.BENCH, 36, y, -4, E).furnish(FixtureKind.WOOL, 35, y, -4, E, RED).furnish(FixtureKind.WOOL, 35, y + 1, -4, E, RED);
        k.furnish(FixtureKind.BANNER, 34, y + 4, -5, E, RED).furnish(FixtureKind.BANNER, 34, y + 4, -7, E, BLACK);
        // Messages: one lever for every village, and a shelf for what they send
        for (int z = -13; z <= -10; z++) {
            k.furnish(FixtureKind.LEVER, 34, y + 2, z, E).furnish(FixtureKind.BOARD_SHELF, 34, y + 1, z, E);
        }
        k.furnish(FixtureKind.CARPET, 34, y + 2, -8, E, CYAN).furnish(FixtureKind.BOARD_SHELF, 34, y + 1, -8, E);
        k.furnish(FixtureKind.MAP_TABLE, 47, y, 0, N).furnish(FixtureKind.TULIP_POT, 47, y + 1, 0, N);
        lantern(k, 41, y, -4, 9, 3);
    }

    /** On the other side of the gate the one who commands it sleeps, badly. */
    private static void quarters(Draft k, int y) {
        wear(k, 41, -14, 43, -5, y);
        k.furnish(FixtureKind.BED, 35, y, -1, S, GRAY).furnish(FixtureKind.BARREL, 36, y, 0, N).furnish(FixtureKind.CANDLE, 36, y + 1, 0, N);
        k.furnish(FixtureKind.TABLE, 41, y, -2, N).furnish(FixtureKind.TABLE, 42, y, -2, N).furnish(FixtureKind.TABLE, 43, y, -2, N);
        k.furnish(FixtureKind.BENCH, 42, y, -1, N).furnish(FixtureKind.CANDLES, 41, y + 1, -2, N);
        // The flower is from the other side of the gorge, and nobody mentions it
        k.furnish(FixtureKind.TULIP_POT, 43, y + 1, -2, N);
        // The list of names: plates without one, and the floor before them worn by knees
        for (int z = -6; z <= -2; z++) {
            if (z != -3) {
                k.furnish(FixtureKind.PLATE, 48, y + 1, z, W).furnish(FixtureKind.PLATE, 48, y + 2, z, W);
            }
        }
        wear(k, 46, -5, 48, -3, y);
        k.furnish(FixtureKind.COLD_CANDLES, 48, y, -5, W, WHITE).furnish(FixtureKind.CANDLES, 48, y, -4, W, WHITE);
        k.furnish(FixtureKind.SHELF, 34, y, -6, E).furnish(FixtureKind.SHELF, 34, y, -7, E).furnish(FixtureKind.SHELF, 34, y + 1, -6, E);
        k.furnish(FixtureKind.HOOK, 34, y + 2, -11, E).furnish(FixtureKind.CRATE, 34, y, -11, E).furnish(FixtureKind.CARPET, 34, y + 1, -11, E, CYAN);
        lantern(k, 42, y, -4, 9, 4);
    }

    /** Behind the three eyes. The channel glows two blocks below a floor of copper bars. */
    private static void furnace(Draft k, int y, boolean burning) {
        k.carve(new Box(36, y - 2, -4, 47, y - 1, -2));
        if (burning) {
            k.fit(new Box(36, y - 3, -4, 47, y - 2, -2), BlockRole.MOLTEN);
        }
        k.fit(new Box(36, y - 1, -4, 47, y, -2), BlockRole.GRATE);
        wear(k, 41, -14, 43, -5, y);
        for (int x : new int[]{40, 41, 42, 43, 44}) {
            k.furnish(burning || x == 42 ? FixtureKind.BLAST_FURNACE : FixtureKind.DARK_IRON, x, y, 0, N);
            k.furnish(x % 2 == 0 ? FixtureKind.DARK_IRON : burning ? FixtureKind.BLAST_FURNACE : FixtureKind.DARK_IRON, x, y + 1, 0, N);
        }
        // The fixed hammer, and under it the piece that was on the anvil when the bell rang
        k.furnish(FixtureKind.ANVIL, 36, y, -11, S).furnish(FixtureKind.DARK_IRON, 36, y + 3, -11, N).furnish(FixtureKind.DARK_IRON, 36, y + 2, -11, N);
        for (int i = 4; i < 9; i++) {
            k.furnish(FixtureKind.CHAIN, 36, y + i, -11, N);
        }
        for (int i = 0; i < 4; i++) {
            k.furnish(FixtureKind.DARK_IRON, 35, y + i, -11, N).furnish(FixtureKind.DARK_IRON, 37, y + i, -11, N);
        }
        // One set of moulds
        k.furnish(FixtureKind.CAULDRON, 47, y, -8, W).furnish(FixtureKind.CAULDRON, 47, y, -7, W).furnish(FixtureKind.TRAPDOOR_FLAT, 46, y, -6, W);
        k.furnish(FixtureKind.TIMBER, 48, y, -11, W).furnish(FixtureKind.TIMBER, 48, y, -12, W).furnish(FixtureKind.TIMBER, 48, y + 1, -12, W);
        // The warmest corner: a bench, a pot, and a pillar on which somebody has marked how tall a child was
        k.furnish(FixtureKind.BENCH, 35, y, 0, N).furnish(FixtureKind.BENCH, 36, y, 0, N).furnish(FixtureKind.POT, 38, y, 0, N, 0);
        k.furnish(FixtureKind.CARPET, 37, y, 0, N, ORANGE);
        for (int i = 0; i < 3; i++) {
            k.furnish(FixtureKind.LEVER, 35, y + i, -3, E);
        }
        lantern(k, 42, y, -7, 9, 4);
    }

    /** Between the second terrace and the roof, where the stokers wait for their turn. */
    private static void loft(Draft k, int y, boolean east) {
        wear(k, 41, -14, 43, -8, y);
        k.furnish(FixtureKind.BARREL, 35, y, -8, E).furnish(FixtureKind.BARREL, 35, y + 1, -8, E).furnish(FixtureKind.BARREL, 36, y, -8, E);
        k.furnish(FixtureKind.BENCH, 46, y, -7, N).furnish(FixtureKind.BENCH, 47, y, -7, N);
        k.furnish(FixtureKind.CARPET, 48, y, -8, W, east ? RED : CYAN).furnish(FixtureKind.CANDLE, 36, y + 1, -8, E);
    }

    // ---- The bastions ---------------------------------------------------------------------------------

    private static void armory(Draft t, boolean east) {
        wear(t, -11, 3, -2, 5, 0);
        lantern(t, 5, 0, 5, 8, 4);
        for (int x = -10; x <= 9; x++) {
            if (x == -6 || x == 0 || x == 6) {
                continue;
            }
            // One halberd is out
            if (x < 1 && x != -3) {
                t.furnish(FixtureKind.LANCE, x, 0, 13, N).furnish(FixtureKind.LANCE, x, 1, 13, N);
            } else if (x > 0) {
                t.furnish(FixtureKind.PLATE, x, 0, 13, N).furnish(FixtureKind.PLATE, x, 2, 13, N);
            }
        }
        for (int z = 1; z <= 9; z += 4) {
            for (int x = 5; x <= 8; x++) {
                t.furnish(x == 7 && z == 5 ? FixtureKind.BARREL : FixtureKind.CRATE, x, 0, z, N);
                if (x != 7 && (x + z) % 3 != 0) {
                    t.furnish(FixtureKind.CRATE, x, 1, z, N);
                }
            }
        }
        t.furnish(FixtureKind.SMITHING_TABLE, 10, 0, 11, W).furnish(FixtureKind.GRINDSTONE, 9, 0, 11, N);
        // Left open, with a cloth of a village in it, and beside it a cup of something
        t.furnish(FixtureKind.CARPET, 7, 1, 5, N, east ? ORANGE : BLUE).furnish(FixtureKind.STOOL, 4, 0, 9, N).furnish(FixtureKind.CANDLE, 4, 1, 9, N);
    }

    /** An engine that throws bolts as long as a man, on its stand, looking toward the court. */
    private static void ballista(Draft t, int y, boolean apart) {
        wear(t, -11, 3, -2, 5, y);
        lantern(t, 6, y, 5, 8, 3);
        int z = 9;
        t.furnish(FixtureKind.FENCE, 4, y, z, N).furnish(FixtureKind.FENCE, 8, y, z, N).furnish(FixtureKind.DARK_IRON, 6, y, z, N);
        for (int x = 3; x <= 9; x++) {
            t.furnish(FixtureKind.PLANK_SLAB, x, y + 1, z, W);
        }
        if (apart) {
            // Its arms lie on the floor, and the tools where somebody let go of them
            for (int i = 0; i < 3; i++) {
                t.furnish(FixtureKind.TABLE, 2 + i, y, 12, N).furnish(FixtureKind.TRAPDOOR_FLAT, 8 + i % 2, y, 11 + i / 2, N);
            }
            t.furnish(FixtureKind.GRINDSTONE, 5, y, 6, N).furnish(FixtureKind.LEVER, 10, y + 1, 7, W).furnish(FixtureKind.STOOL, 7, y, 6, N);
            t.furnish(FixtureKind.CARPET, 6, y, 7, N, YELLOW);
        } else {
            for (int side = -1; side <= 1; side += 2) {
                t.furnish(FixtureKind.PLANK_STAIR, 3, y + 1, z + side, side < 0 ? N : S).furnish(FixtureKind.PLANK_SLAB, 4, y + 1, z + 2 * side, N);
                t.furnish(FixtureKind.PLANK_SLAB, 5, y + 1, z + 3 * side, N).furnish(FixtureKind.PLANK_SLAB, 4, y + 1, z + 3 * side, N);
            }
            for (int x = 2; x <= 6; x++) {
                t.furnish(FixtureKind.BOLT, x, y + 2, z, W);
            }
            t.furnish(FixtureKind.STOOL, 10, y, 11, N);
            t.furnish(FixtureKind.CARPET, 10, y + 1, 11, N, CYAN);
        }
        // The rack: bolts lie in it lengthwise, and one place is empty
        for (int x = -10; x <= -7; x++) {
            for (int up = 0; up < 3; up++) {
                if (up < 2 || x != -8) {
                    t.furnish(FixtureKind.TIMBER, x, y + up, 13, N);
                }
            }
        }
        t.furnish(FixtureKind.FLETCHING_TABLE, -5, y, 13, N).furnish(FixtureKind.CANDLES, -5, y + 1, 13, N);
        t.furnish(FixtureKind.LANCE, -4, y, 13, N).furnish(FixtureKind.LANCE, -3, y, 13, N);
    }

    /** A wheel seven across; its chains go down through the floor to the first portcullis. */
    private static void winch(Draft t, int y) {
        wear(t, -8, 6, -6, 12, y);
        int cy = y + 3;
        int cz = 6;
        int rim = t.cell(BlockRole.BEAM, BlockShape.AXIS_X);
        int iron = t.cell(BlockRole.CHAIN, BlockShape.FULL);
        t.fit(new Box(6, y, cz - 3, 7, y + 7, cz + 4), (x, yy, z) -> {
            double r = Math.hypot(yy - cy, z - cz);
            return r < 0.5 ? iron : r > 2.6 && r < 3.7 ? rim : yy == cy || z == cz ? rim : -1;
        });
        // The drum, and the two posts it turns in
        t.fit(new Box(7, cy - 1, cz - 1, 10, cy + 2, cz + 2), (x, yy, z) -> yy == cy && z == cz ? iron : Math.abs(yy - cy) + Math.abs(z - cz) < 2 ? rim : -1);
        t.fit(new Box(10, y, cz, 11, cy + 1, cz + 1), BlockRole.TRIM);
        t.fit(new Box(5, y, cz, 6, cy + 1, cz + 1), BlockRole.TRIM);
        t.fit(new Box(7, y - 1, cz + 2, 10, y, cz + 3), BlockRole.GRATE);
        for (int x = 7; x <= 9; x += 2) {
            for (int i = 0; i < 8; i++) {
                t.furnish(FixtureKind.CHAIN, x, y + i, cz + 2, N);
            }
        }
        for (int z = 10; z <= 12; z++) {
            t.furnish(FixtureKind.LEVER, 10, y + 1, z, W);
        }
        t.furnish(FixtureKind.BARREL, 8, y, 13, N).furnish(FixtureKind.CARPET, 8, y + 1, 13, N, ORANGE).furnish(FixtureKind.BENCH, 4, y, 13, N).furnish(FixtureKind.BENCH, 3, y, 13, N);
        t.furnish(FixtureKind.CANDLE, 9, y, 13, N).furnish(FixtureKind.ANVIL, 8, y, 1, N).furnish(FixtureKind.CAULDRON, 10, y, 1, N);
        lantern(t, 2, y, 8, 8, 3);
    }
}
