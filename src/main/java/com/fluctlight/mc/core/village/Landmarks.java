package com.fluctlight.mc.core.village;

import com.fluctlight.mc.core.arch.ArchAudit;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.FixtureKind;

/** The houses of the village that there is only one of. Each is drawn with its front in the south. */
final class Landmarks {
    private Landmarks() {
    }

    private static ArchAudit.House house(Carpenter c, String name, int x0, int z0, int x1, int z1, int top, int halves) {
        return new ArchAudit.House(name, c.mapped(x0, 0, z0, x1, top, z1), 2 * (c.map(0, 0, 0)[1] + top) + halves);
    }

    /** Timber and lime on both long sides and both ends, with a post every so often, from one floor to the next. */
    private static void storey(Carpenter c, BlockRole lime, int x0, int x1, int z0, int z1, int y0, int y1, int every) {
        c.walls(lime, x0, y0, z0, x1, y1, z1);
        for (int x = x0; x <= x1; x += every) {
            c.post(x, y0, y1, z0).post(x, y0, y1, z1);
        }
        for (int z = z0; z <= z1; z += every) {
            c.post(x0, y0, y1, z).post(x1, y0, y1, z);
        }
        c.post(x1, y0, y1, z0).post(x1, y0, y1, z1).post(x0, y0, y1, z1);
    }

    /** A beam all around, one block out of the wall. */
    private static void string(Carpenter c, int x0, int x1, int z0, int z1, int y) {
        c.beamX(x0 - 1, x1 + 1, y, z0 - 1).beamX(x0 - 1, x1 + 1, y, z1 + 1);
        c.beamZ(x0 - 1, y, z0, z1).beamZ(x1 + 1, y, z0, z1);
    }

    /**
     * The inn. Its front, here the south, looks west onto the square; the ridge runs along the street. Three floors: the
     * room everybody sits in, three chambers, and the beds under the roof. The corner chamber has an oriel, and the
     * middle window of that one is where a story may begin.
     */
    static ArchAudit.House inn(Carpenter c) {
        // x from -8 (north) to 8 (south) along the front, z from 0 (west) to -12
        int w = 8;
        int back = -12;
        c.set(BlockRole.PLINTH, -w, -2, back, w, 0, 0);
        c.set(BlockRole.FLOOR, 1 - w, 0, back + 1, w - 1, 0, -1);
        c.walls(BlockRole.ASHLAR, -w, 1, back, w, 3, 0);
        c.clear(1 - w, 1, back + 1, w - 1, 3, -1);
        storey(c, BlockRole.PLASTER, -w, w, back, 0, 5, 8, 4);
        c.clear(1 - w, 5, back + 1, w - 1, 7, -1);
        c.set(BlockRole.FLOOR, 1 - w, 4, back + 1, w - 1, 4, -1).set(BlockRole.FLOOR, 1 - w, 8, back + 1, w - 1, 8, -1);
        for (int z : new int[]{0, back}) {
            c.beamX(-w, w, 4, z).beamX(-w, w, 8, z);
        }
        c.beamZ(-w, 4, back, 0).beamZ(w, 4, back, 0).beamZ(-w, 8, back, 0).beamZ(w, 8, back, 0);
        string(c, -w, w, back, 0, 4);
        c.beamX(-w, w, 8, 1);
        // The roof, drawn by somebody who stands in the south of the village
        Carpenter r = across(c, back);
        r.clear(-5, 9, 1 - w, 5, 9, w - 1).clear(-3, 10, 1 - w, 3, 10, w - 1).clear(-1, 11, 1 - w, 1, 11, w - 1);
        r.gable(BlockRole.PLASTER, 6, 9, -w, false, 9).gable(BlockRole.PLASTER, 6, 9, w, false, 9);
        r.roof(BlockRole.TILE, 6, 9, -w - 1, w + 1, false, true);
        for (int z : new int[]{-w, w}) {
            r.windowX(-1, 1, 9, 10, z);
            r.post(-2, 9, 10, z).post(2, 9, 10, z);
        }
        dormer(c, -4);
        dormer(c, 3);
        // Ground floor: the door in the middle, two steps up, light on both sides
        c.door("inn", 0, 1, 0);
        c.set(BlockRole.STEP, BlockShape.stair(0, -1), -1, 0, 1, 1, 0, 1);
        for (int x : new int[]{-7, -4, 3, 6}) {
            c.windowX(x, x + 1, 2, 3, 0);
        }
        c.boxes(-7, -6, 1, 1).boxes(6, 7, 1, 1).boxes(-4, -3, 1, 1);
        c.awning(-2, 2, 4, 2, 3);
        c.put(FixtureKind.HANGING_LANTERN, -2, 3, 1).put(FixtureKind.HANGING_LANTERN, 2, 3, 1);
        for (int x : new int[]{-7, -5, -2, 1}) {
            c.windowX(x, x + 1, 6, 7, 0);
        }
        c.boxes(-7, -4, 5, 1).boxes(-2, -1, 5, 1).boxes(1, 2, 5, 1);
        for (int x = -6; x <= 4; x += 5) {
            c.windowX(x, x + 1, 6, 7, back).windowX(x, x + 1, 2, 3, back);
        }
        for (int s : new int[]{-w, w}) {
            c.windowZ(s, 2, 3, -5, -4).windowZ(s, 2, 3, -9, -8);
            c.windowZ(s, 6, 7, -7, -6).windowZ(s, 6, 7, -10, -9);
        }
        oriel(c);
        c.chimney(-w - 1, -5, -w - 2, -6, 0, 13, true);
        innInside(c);
        return house(c, "inn", -w - 2, back - 1, w + 1, 3, 12, 2);
    }

    /** The same house seen along its ridge: x is how far from the ridge, z runs along it. */
    private static Carpenter across(Carpenter c, int back) {
        int[] o = c.map(0, 0, back / 2);
        int[] ahead = c.map(1, 0, back / 2);
        Side side = ahead[0] > o[0] ? Side.EAST : ahead[0] < o[0] ? Side.WEST : ahead[2] > o[2] ? Side.SOUTH : Side.NORTH;
        return c.at(o[0], o[1], o[2], side);
    }

    /** A little house in the roof, two panes wide. */
    private static void dormer(Carpenter c, int x) {
        c.set(BlockRole.PLASTER, x - 1, 9, -1, x + 2, 11, -1);
        c.set(BlockRole.PLASTER, x - 1, 10, -3, x - 1, 11, -2).set(BlockRole.PLASTER, x + 2, 10, -3, x + 2, 11, -2);
        c.clear(x, 9, -4, x + 1, 11, -2);
        c.windowX(x, x + 1, 10, 10, -1);
        for (int z = -4; z <= 0; z++) {
            c.set(BlockRole.TILE, BlockShape.stair(1, 0), x - 2, 11, z, x - 2, 11, z).set(BlockRole.TILE, BlockShape.stair(-1, 0), x + 3, 11, z, x + 3, 11, z);
        }
        c.set(BlockRole.TILE, BlockShape.stair(1, 0), x - 1, 12, -5, x - 1, 12, 0).set(BlockRole.TILE, BlockShape.stair(-1, 0), x + 2, 12, -5, x + 2, 12, 0);
        c.set(BlockRole.RIDGE, BlockShape.SLAB_BOTTOM, x, 12, -5, x + 1, 12, 0);
        c.set(BlockRole.PLASTER, x, 11, -1, x + 1, 11, -1);
    }

    /** At the corner, all of glass, and held by two brackets: whoever wakes up there sees the tower in the great wall. */
    private static void oriel(Carpenter c) {
        c.clear(4, 5, 0, 7, 7, 0);
        c.set(BlockRole.FLOOR, 4, 4, 0, 7, 4, 1).beamX(3, 8, 4, 2);
        c.set(BlockRole.BEAM, BlockShape.EAVE_NORTH, 3, 3, 1, 3, 3, 1).set(BlockRole.BEAM, BlockShape.EAVE_NORTH, 8, 3, 1, 8, 3, 1);
        c.set(BlockRole.PLASTER, 3, 5, 2, 8, 5, 2).set(BlockRole.PLASTER, 3, 5, 1, 3, 8, 1).set(BlockRole.PLASTER, 8, 5, 1, 8, 8, 1);
        c.post(3, 5, 8, 2).post(8, 5, 8, 2);
        c.clear(4, 5, 1, 7, 7, 1);
        c.windowX(4, 7, 6, 7, 2);
        c.windowZ(8, 6, 7, 1, 1).windowZ(8, 6, 7, -3, -1);
        c.beamX(3, 8, 8, 2).set(BlockRole.STREAK, 4, 8, 1, 7, 8, 1);
        c.boxes(4, 7, 5, 3);
        // A cap of copper of its own
        c.set(BlockRole.COPPER, BlockShape.stair(0, -1), 2, 9, 3, 9, 9, 3).set(BlockRole.COPPER, 3, 9, 1, 8, 9, 2);
        c.set(BlockRole.COPPER, BlockShape.stair(0, -1), 3, 10, 2, 8, 10, 2).set(BlockRole.COPPER, 4, 10, 1, 7, 10, 1);
        c.set(BlockRole.COPPER, BlockShape.stair(0, -1), 4, 11, 1, 7, 11, 1).set(BlockRole.COPPER, 4, 11, 0, 7, 11, 0);
        c.pennant(5, 12, 1);
    }

    private static void innInside(Carpenter c) {
        int back = -12;
        // Stairs along the rear wall, one above the other but for two blocks
        for (int i = 0; i < 4; i++) {
            c.set(BlockRole.STEP, BlockShape.stair(-1, 0), 3 - i, 1 + i, back + 1, 3 - i, 1 + i, back + 2);
            c.set(BlockRole.STREAK, 3 - i, 0, back + 1, 3 - i, i, back + 2);
            c.set(BlockRole.STEP, BlockShape.stair(-1, 0), 3 - i, 5 + i, back + 4, 3 - i, 5 + i, back + 5);
            if (i > 0) {
                c.set(BlockRole.STREAK, 3 - i, 5, back + 4, 3 - i, 4 + i, back + 5);
            }
        }
        c.clear(1, 4, back + 1, 4, 4, back + 2).clear(1, 8, back + 4, 4, 8, back + 5);
        // Three chambers to the street, a passage behind them
        c.set(BlockRole.STREAK, -7, 5, -6, 7, 7, -6).set(BlockRole.STREAK, -3, 5, -5, -3, 7, -1).set(BlockRole.STREAK, 3, 5, -5, 3, 7, -1);
        for (int x : new int[]{-5, -1, 5}) {
            c.clear(x, 5, -6, x, 6, -6);
        }
        // The common room
        c.set(BlockRole.RECESS, -7, 1, -7, -7, 3, -4).clear(-7, 1, -6, -7, 2, -5);
        c.put(FixtureKind.CAMPFIRE, -7, 1, -6, Side.SOUTH).put(FixtureKind.CAMPFIRE, -7, 1, -5, Side.SOUTH);
        c.row(FixtureKind.CHEST_BOARDS, 4, 1, -3, 4, -3, Side.NORTH).row(FixtureKind.CRATE, 5, 1, -3, 7, -3, Side.NORTH);
        c.row(FixtureKind.BARREL, 7, 1, -2, 7, -1, Side.SOUTH).row(FixtureKind.SHELF, 7, 2, -1, 7, -1, Side.SOUTH);
        c.put(FixtureKind.CANDLE, 5, 2, -3).put(FixtureKind.CAKE, 6, 2, -3).put(FixtureKind.FLOWER_POT, 7, 2, -3);
        for (int x : new int[]{-5, -1}) {
            int z = x == -5 ? -3 : -6;
            c.row(FixtureKind.TABLE, x, 1, z, x + 1, z, Side.SOUTH);
            c.put(FixtureKind.BENCH, x, 1, z - 1, Side.SOUTH).put(FixtureKind.BENCH, x + 1, 1, z - 1, Side.SOUTH);
            c.put(FixtureKind.BENCH, x, 1, z + 1, Side.NORTH).put(x == -5 ? FixtureKind.STOOL : FixtureKind.BENCH, x + 1, 1, z + 1, Side.NORTH);
            c.put(FixtureKind.CANDLES, x, 2, z).put(FixtureKind.POT, x + 1, 2, z);
        }
        c.row(FixtureKind.CARPET, 0, 1, -3, 1, -1, Side.SOUTH, c.cloth.dye());
        for (int x : new int[]{-4, 1, 6}) {
            c.put(FixtureKind.HANGING_LANTERN, x, 3, -4);
        }
        // The corner chamber: a bed, a chair turned to the window, a coat nobody has asked for yet
        c.put(FixtureKind.BED, 7, 5, -4, Side.NORTH, c.cloth.dye());
        c.put(FixtureKind.CRATE, 6, 5, -5, Side.SOUTH).put(FixtureKind.CANDLE, 6, 6, -5);
        c.put(FixtureKind.BENCH, 5, 5, 0, Side.SOUTH).put(FixtureKind.TABLE, 7, 5, 0).put(FixtureKind.FLOWER_POT, 7, 6, 0);
        c.row(FixtureKind.CARPET, 4, 5, -3, 5, -2, Side.SOUTH, c.cloth.dye());
        c.put(FixtureKind.HANGING_LANTERN, 4, 7, 0);
        // The two others
        c.put(FixtureKind.BED, -7, 5, -3, Side.NORTH, 12).put(FixtureKind.CRATE, -6, 5, -4, Side.SOUTH).put(FixtureKind.DRIED_FLOWERS, -6, 6, -4);
        c.put(FixtureKind.BED, 2, 5, -4, Side.NORTH, 13).put(FixtureKind.TABLE, -2, 5, -1).put(FixtureKind.CANDLE, -2, 6, -1);
        c.put(FixtureKind.HANGING_LANTERN, -5, 7, -2).put(FixtureKind.HANGING_LANTERN, 0, 7, -2).put(FixtureKind.HANGING_LANTERN, -4, 7, -9).put(FixtureKind.HANGING_LANTERN, 5, 7, -8);
        // Under the roof: one bed, and bunks for whoever is late
        c.put(FixtureKind.BED, 6, 9, -5, Side.NORTH, 7).put(FixtureKind.BUNK, -6, 9, -5, Side.NORTH, 7).put(FixtureKind.BUNK, -4, 9, -5, Side.NORTH, 7);
        c.put(FixtureKind.LANTERN, -4, 9, -2).put(FixtureKind.LANTERN, 3, 9, -2).put(FixtureKind.CRATE, 6, 9, -7, Side.SOUTH);
    }

    /** The smithy: half of it is a roof on posts, and the fire can be seen from the square. */
    static ArchAudit.House smithy(Carpenter c) {
        c.set(BlockRole.PLINTH, -5, -2, -10, 5, -1, 0).set(BlockRole.WALKWAY, -4, -1, -9, 4, -1, 0);
        // Closed behind, open in front
        c.walls(BlockRole.ASHLAR, -5, 0, -10, 5, 4, -6).clear(-4, 0, -9, 4, 4, -7);
        for (int x : new int[]{-5, 0, 5}) {
            c.post(x, 0, 4, -10).post(x, 0, 4, 0);
        }
        c.post(-5, 0, 4, -3).post(5, 0, 4, -3);
        for (int x : new int[]{-5, 5}) {
            c.beamZ(x, 4, -10, 0);
            c.beamZ(x + Integer.signum(x), 3, -10, -6);
        }
        c.beamX(-5, 5, 4, 0).beamX(-5, 5, 4, -3).beamX(-5, 5, 3, -11);
        c.set(BlockRole.BEAM, BlockShape.EAVE_WEST, -4, 3, 0, -4, 3, 0).set(BlockRole.BEAM, BlockShape.EAVE_EAST, 4, 3, 0, 4, 3, 0);
        c.set(BlockRole.BEAM, BlockShape.EAVE_EAST, -1, 3, 0, -1, 3, 0).set(BlockRole.BEAM, BlockShape.EAVE_WEST, 1, 3, 0, 1, 3, 0);
        c.clear(-3, 5, -9, 3, 5, 0).clear(-1, 6, -9, 1, 6, 0);
        c.gable(BlockRole.STREAK, 5, 5, -10, false, 5).gable(BlockRole.PLASTER, 5, 5, 0, false, 5).gable(BlockRole.PLASTER, 5, 5, -6, false, 5);
        c.roof(BlockRole.SLATE, 5, 5, -11, 2, false, true);
        c.beamX(-2, 2, 5, 1).post(0, 5, 7, 1);
        c.windowX(-3, -2, 2, 3, -10).windowX(2, 3, 2, 3, -10);
        c.windowZ(-5, 2, 3, -8, -8).windowZ(5, 2, 3, -8, -8);
        c.gap("smithy", 3, 4, 0, -6, 3);
        // The forge itself: a hood of brick, and a shaft through the roof
        c.set(BlockRole.RECESS, -3, 0, -7, 1, 4, -5).clear(-2, 1, -5, 0, 2, -5).clear(-2, 3, -5, 0, 3, -5);
        c.set(BlockRole.RECESS, -2, 3, -5, 0, 3, -5);
        c.put(FixtureKind.CAMPFIRE, -1, 1, -5, Side.SOUTH).put(FixtureKind.BLAST_FURNACE, -2, 1, -5, Side.SOUTH).put(FixtureKind.BLAST_FURNACE, 0, 1, -5, Side.SOUTH);
        c.chimney(-2, -8, 0, -6, 4, 11, false);
        c.put(FixtureKind.CAMPFIRE, -1, 13, -7, Side.SOUTH);
        c.put(FixtureKind.ANVIL, -1, 0, -3, Side.EAST).put(FixtureKind.ANVIL, 3, 0, -2, Side.SOUTH);
        c.put(FixtureKind.WATER_CAULDRON, 1, 0, -4).put(FixtureKind.WATER_CAULDRON, 2, 0, -4);
        c.put(FixtureKind.GRINDSTONE, -4, 0, -2, Side.EAST).put(FixtureKind.SMITHING_TABLE, -4, 0, -4);
        c.put(FixtureKind.BARREL, 4, 0, -4).put(FixtureKind.HAY, -4, 0, -1);
        c.put(FixtureKind.HANGING_LANTERN, -2, 3, -3).put(FixtureKind.HANGING_LANTERN, 2, 3, -3);
        // White ones and black ones, all of them broken, side by side
        for (int z = -9; z <= -7; z += 2) {
            c.put(FixtureKind.OLD_BLADE, -4, 2, z, Side.EAST).put(FixtureKind.HOOK, 4, 2, z, Side.WEST);
        }
        c.put(FixtureKind.BUNK, -4, 0, -8, Side.NORTH, 7).put(FixtureKind.CRATE, 4, 0, -9, Side.WEST).put(FixtureKind.CANDLE, 4, 1, -9);
        c.put(FixtureKind.BARREL, -3, 0, -9).put(FixtureKind.LANTERN, -3, 1, -9);
        c.pennant(0, 9, 1);
        return house(c, "smithy", -6, -11, 6, 2, 8, 1);
    }

    /** The general store: what does not fit in stands in the street. */
    static ArchAudit.House store(Carpenter c) {
        tall(c, 4, 11, 5, BlockRole.COPPER, BlockRole.PATCH, "store");
        c.windowX(-3, -2, 1, 2, 0).windowX(2, 3, 1, 2, 0);
        c.awning(-4, 4, 3, 2, 3);
        c.put(FixtureKind.BARREL, -4, 0, 1).put(FixtureKind.BARREL, -4, 0, 2).put(FixtureKind.BARREL, -3, 0, 1).put(FixtureKind.CRATE, -4, 1, 1, Side.SOUTH);
        c.put(FixtureKind.CRATE, 4, 0, 1, Side.WEST).put(FixtureKind.HAY, 4, 0, 2).put(FixtureKind.PUMPKIN_HEAD, 3, 0, 1, Side.SOUTH).put(FixtureKind.POT, 2, 0, 1);
        // Behind the counter, and the shelves up to the ceiling
        c.row(FixtureKind.CHEST_BOARDS, -2, 0, -4, 1, -4, Side.SOUTH).put(FixtureKind.CANDLE, -2, 1, -4).put(FixtureKind.FLOWER_POT, 1, 1, -4);
        for (int y = 0; y < 2; y++) {
            c.row(FixtureKind.SHELF, -3, y, -9, -3, -6, Side.EAST).row(FixtureKind.CRATE, -2, y, -9, 0, -9, Side.SOUTH);
        }
        c.put(FixtureKind.BUNK, -3, 4, -8, Side.NORTH, 12).put(FixtureKind.TABLE, -3, 4, -3).put(FixtureKind.CANDLES, -3, 5, -3);
        c.put(FixtureKind.LOOM, 3, 4, -2, Side.WEST).put(FixtureKind.BARREL, -3, 4, -1);
        return house(c, "store", -5, -11, 5, 3, 10, 2);
    }

    /** Two floors with a stair between them, a gable to the street, and the upper floor over the pavement. */
    private static void tall(Carpenter c, int h, int deep, int eave, BlockRole tiles, BlockRole lime, String name) {
        int back = 1 - deep;
        c.set(BlockRole.PLINTH, -h, -2, back, h, -1, 0).set(BlockRole.FLOOR, 1 - h, -1, back + 1, h - 1, -1, -1);
        c.walls(BlockRole.ASHLAR, -h, 0, back, h, 2, 0).clear(1 - h, 0, back + 1, h - 1, 2, -1);
        c.walls(lime, -h, 4, back, h, eave, 1).clear(1 - h, 4, back + 1, h - 1, eave, 0);
        for (int y = eave; y < eave + h; y++) {
            c.clear(-(h - 1 - y + eave), y, back + 1, h - 1 - y + eave, y, 0);
        }
        c.set(BlockRole.FLOOR, 1 - h, 3, back + 1, h - 1, 3, 0);
        for (int z : new int[]{back, 1}) {
            c.gable(lime, h, eave, z, true, 4).beamX(-h, h, eave, z).post(0, eave + 1, eave + h, z);
            for (int x : new int[]{-h, 0, h}) {
                c.post(x, 4, eave, z);
            }
        }
        for (int x : new int[]{-h, h}) {
            for (int z = back; z < 1; z += 3) {
                c.post(x, 0, eave, z);
            }
            c.beamZ(x, 3, back, 1).beamZ(x + Integer.signum(x), 3, back, 1);
            c.windowZ(x, 5, 5, back + 2, back + 3).windowZ(x, 5, 5, -3, -2).windowZ(x, 1, 1, back + 4, back + 5);
            c.set(BlockRole.BEAM, BlockShape.EAVE_NORTH, x, 2, 1, x, 2, 1);
        }
        c.beamX(-h, h, 3, 1).beamX(-h, h, 3, back).beamX(-h, h, 3, back - 1);
        c.roof(tiles, h, eave, back - 1, 2, true, true);
        c.door(name, 0, 0, 0).set(BlockRole.ROAD, 0, -1, 1, 0, -1, 2);
        c.windowX(-2, -1, 5, 6, 1).windowX(1, 2, 5, 6, 1).boxes(-2, -1, 4, 2).boxes(1, 2, 4, 2);
        c.windowX(-1, 1, 5, 5, back).windowX(-1, 1, 1, 2, back);
        c.put(FixtureKind.HANGING_LANTERN, 1, 2, 1).put(FixtureKind.HANGING_LANTERN, 0, 2, -3).put(FixtureKind.LANTERN, 1 - h, 4, 0);
        // The stair along the east wall
        for (int i = 0; i < 4; i++) {
            c.set(BlockRole.STEP, BlockShape.stair(0, 1), h - 1, i, back + 2 + i, h - 1, i, back + 2 + i);
            if (i > 0) {
                c.set(BlockRole.STREAK, h - 1, 0, back + 2 + i, h - 1, i - 1, back + 2 + i);
            }
        }
        c.clear(h - 1, 3, back + 2, h - 1, 3, back + 4);
        c.pennant(0, Carpenter.top(h, eave, true) + 1, 1);
    }

    /** Where the village meets: one room up to the rafters, a gallery at the back, and two proclamations of the same size. */
    static ArchAudit.House hall(Carpenter c) {
        int h = 5;
        int back = -14;
        int eave = 4;
        c.set(BlockRole.PLINTH, -h, -2, back, h, -1, 0).set(BlockRole.FLOOR, 1 - h, -1, back + 1, h - 1, -1, -1);
        c.walls(BlockRole.ASHLAR, -h, 0, back, h, 3, 0);
        storey(c, BlockRole.PLASTER, -h, h, back, 0, 3, eave, 5);
        c.clear(1 - h, 0, back + 1, h - 1, eave, -1);
        for (int y = eave; y < eave + h; y++) {
            c.clear(-(h - 1 - y + eave), y, back + 1, h - 1 - y + eave, y, -1);
        }
        for (int z : new int[]{back, 0}) {
            c.gable(BlockRole.PLASTER, h, eave, z, true, 4);
            int out = z == 0 ? 1 : back - 1;
            c.beamX(-h, h, 3, out).beamX(1 - h, h - 1, 6, out).post(0, 7, 9, out);
            c.windowX(-3, -2, 4, 5, z).windowX(2, 3, 4, 5, z).windowX(-1, 1, 7, 8, z);
        }
        for (int x : new int[]{-h, h}) {
            for (int z = back + 2; z < -1; z += 4) {
                c.windowZ(x, 1, 2, z, z + 1);
                c.set(BlockRole.ASHLAR, x + Integer.signum(x), 0, z + 2, x + Integer.signum(x), 1, z + 2);
                c.set(BlockRole.BELT, BlockShape.stair(-Integer.signum(x), 0), x + Integer.signum(x), 2, z + 2, x + Integer.signum(x), 2, z + 2);
            }
        }
        c.roof(BlockRole.TILE, h, eave, back - 1, 1, true, false);
        for (int z = back + 3; z < -1; z += 4) {
            c.beamX(1 - h, h - 1, eave, z).post(0, eave + 1, eave + h, z);
            if (z == back + 3) {
                c.put(FixtureKind.HANGING_LANTERN, -1, 2, back + 2);
                continue;
            }
            c.put(FixtureKind.HANGING_LANTERN, -2, eave - 1, z).put(FixtureKind.HANGING_LANTERN, 2, eave - 1, z);
        }
        c.gap("hall", 0, 0, 0, 0, 2).put(FixtureKind.DOOR, 0, 0, 0, Side.NORTH);
        c.windowX(-3, -2, 1, 2, 0).windowX(2, 3, 1, 2, 0).boxes(-3, -2, 0, 1).boxes(2, 3, 0, 1);
        c.windowX(-2, 2, 1, 2, back);
        c.set(BlockRole.ROAD, -1, -1, 1, 1, -1, 1);
        c.beamX(-2, 2, 3, 2).awning(-2, 2, 3, 3, 3);
        // The long table; somebody has left the minutes open
        c.row(FixtureKind.TABLE, 0, 0, -9, 0, -4, Side.SOUTH).row(FixtureKind.BENCH, -1, 0, -9, -1, -4, Side.EAST).row(FixtureKind.BENCH, 1, 0, -9, 1, -5, Side.WEST);
        c.put(FixtureKind.CANDLES, 0, 1, -8).put(FixtureKind.CANDLES, 0, 1, -5).put(FixtureKind.FLOWER_POT, 0, 1, -7);
        c.put(FixtureKind.LECTERN, 0, 0, -11, Side.SOUTH).put(FixtureKind.CRATE, 4, 0, -2, Side.WEST).put(FixtureKind.BARREL, -4, 0, -2).put(FixtureKind.MAP_TABLE, 4, 0, -3);
        // One from the west and one from the east, and nobody has hung either of them higher
        c.put(FixtureKind.BANNER, -4, 3, -7, Side.EAST, 11).put(FixtureKind.BANNER, 4, 3, -7, Side.WEST, 14);
        // The gallery with the book of the village
        c.set(BlockRole.FLOOR, 1 - h, 3, back + 1, h - 1, 3, back + 3);
        c.beamX(1 - h, h - 1, 3, back + 4);
        for (int i = 0; i < 4; i++) {
            c.set(BlockRole.STEP, BlockShape.stair(0, -1), h - 1, i, back + 7 - i, h - 1, i, back + 7 - i);
            if (i > 0) {
                c.set(BlockRole.STREAK, h - 1, 0, back + 7 - i, h - 1, i - 1, back + 7 - i);
            }
        }
        c.clear(h - 1, 3, back + 5, h - 1, 4, back + 7);
        c.row(FixtureKind.RAIL, -4, 4, back + 4, 3, back + 4, Side.SOUTH).row(FixtureKind.SHELF, -4, 4, back + 1, -3, back + 1, Side.SOUTH);
        c.put(FixtureKind.TABLE, -4, 4, back + 2).put(FixtureKind.CANDLE, -4, 5, back + 2);
        c.pennant(0, 11, 0);
        return house(c, "hall", -h - 1, back - 1, h + 1, 2, 10, 1);
    }

    /** The coach house: two bays, and a cart that waits for its wheel. */
    static ArchAudit.House carriage(Carpenter c) {
        int w = 6;
        int back = -8;
        c.set(BlockRole.PLINTH, -w, -2, back, w, -1, 0).set(BlockRole.EARTH, 1 - w, -1, back + 1, w - 1, -1, 0);
        storey(c, BlockRole.STREAK, -w, w, back, 0, 0, 4, 4);
        c.set(BlockRole.ASHLAR, -w, 0, back, -w, 1, 0).set(BlockRole.ASHLAR, w, 0, back, w, 1, 0).set(BlockRole.ASHLAR, -w, 0, back, w, 1, back);
        c.clear(1 - w, 0, back + 1, w - 1, 4, -1);
        // Open to the road
        c.clear(1 - w, 0, 0, -1, 3, 0).clear(1, 0, 0, w - 1, 3, 0).beamX(-w, w, 4, 0).beamX(-w, w, 4, back);
        c.d.door("carriage house", -3, 0, 1, -3, 0, -1);
        for (int x : new int[]{1 - w, 1}) {
            c.set(BlockRole.BEAM, BlockShape.EAVE_WEST, x, 3, 0, x, 3, 0).set(BlockRole.BEAM, BlockShape.EAVE_EAST, -x, 3, 0, -x, 3, 0);
        }
        string(c, -w, w, back, 0, 2);
        c.clear(1 - w, 2, 1, -1, 2, 1).clear(1, 2, 1, w - 1, 2, 1);
        Carpenter r = across(c, back);
        r.clear(-2, 5, 1 - w, 2, 5, w - 1).clear(0, 6, 1 - w, 0, 6, w - 1);
        r.gable(BlockRole.STREAK, 4, 5, -w, false, 5).gable(BlockRole.STREAK, 4, 5, w, false, 5).roof(BlockRole.TILE, 4, 5, -w - 1, w + 1, false, true);
        c.windowX(-4, -2, 3, 3, back).windowX(2, 4, 3, 3, back).windowZ(-w, 3, 3, -5, -4).windowZ(w, 3, 3, -5, -4);
        // The cart: a bed of boards on one axle, and the other wheel against the wall
        c.row(FixtureKind.PLANK_SLAB, 2, 1, -5, 4, -3, Side.SOUTH).row(FixtureKind.STOOL, 3, 0, -5, 3, -3, Side.SOUTH);
        c.put(FixtureKind.GRINDSTONE, 2, 0, -2, Side.EAST).put(FixtureKind.GRINDSTONE, 5, 0, -7, Side.WEST).put(FixtureKind.CRATE, 4, 2, -5, Side.SOUTH).put(FixtureKind.HAY, 4, 2, -4);
        c.row(FixtureKind.HAY, -5, 0, -7, -4, -7, Side.SOUTH).put(FixtureKind.HAY, -5, 1, -7).put(FixtureKind.BARREL, -5, 0, -2).put(FixtureKind.WATER_CAULDRON, -5, 0, -4);
        c.row(FixtureKind.RAIL, -2, 0, -4, -1, -4, Side.SOUTH).put(FixtureKind.WORKBENCH, 1, 0, -7);
        c.put(FixtureKind.HANGING_LANTERN, 0, 3, 1).put(FixtureKind.LANTERN, 1, 1, -7);
        c.beamX(-1, 1, 4, 1);
        return house(c, "carriage house", -w - 1, back - 1, w + 1, 1, 7, 2);
    }

    /** The mill. The wheel turns no more than the water behind the boards lets it: this evening, not at all. */
    static ArchAudit.House mill(Carpenter c) {
        int h = 4;
        int back = -8;
        int eave = 3;
        c.set(BlockRole.PLINTH, -h, -3, back, h, -1, 0).set(BlockRole.FLOOR, 1 - h, -1, back + 1, h - 1, -1, -1);
        c.walls(BlockRole.ASHLAR, -h, 0, back, h, eave, 0).clear(1 - h, 0, back + 1, h - 1, eave, -1);
        for (int y = eave; y < eave + h; y++) {
            c.clear(-(h - 1 - y + eave), y, back + 1, h - 1 - y + eave, y, -1);
        }
        for (int z : new int[]{back, 0}) {
            int out = z == 0 ? 1 : back - 1;
            c.gable(BlockRole.PLASTER, h, eave, z, true, 3).beamX(-h, h, 3, out).post(-h, 0, 3, z).post(h, 0, 3, z);
            c.windowX(-1, 1, 4, 5, z).post(0, 6, 7, z);
        }
        c.roof(BlockRole.SLATE, h, eave, back - 1, 1, true, true);
        c.door("mill", -2, 0, 0).windowX(1, 2, 1, 2, 0).boxes(1, 2, 0, 1).windowX(-1, 1, 1, 2, back);
        c.windowZ(-h, 1, 2, -4, -3).set(BlockRole.ROAD, -2, -1, 1, -2, -1, 1);
        c.put(FixtureKind.HANGING_LANTERN, -1, 2, 1);
        c.beamX(1 - h, h - 1, eave, -4).post(0, eave + 1, eave + h, -4);
        // The shaft comes in through the east wall
        c.beamX(1, h, 1, -4).post(1, 0, 2, -4);
        c.row(FixtureKind.MILLSTONE, 0, 0, -5, 1, -5, Side.SOUTH).put(FixtureKind.BARREL, 2, 0, -7).put(FixtureKind.BARREL, 3, 0, -7).put(FixtureKind.CRATE, 3, 1, -7, Side.SOUTH);
        c.row(FixtureKind.HAY, 3, 0, -6, 3, -6, Side.SOUTH).put(FixtureKind.BUNK, -3, 0, -6, Side.NORTH, 7).put(FixtureKind.TABLE, 3, 0, -1).put(FixtureKind.CAKE, 3, 1, -1);
        c.put(FixtureKind.HANGING_LANTERN, -1, eave - 1, -4).put(FixtureKind.COMPOSTER, -3, 0, -3);
        // The wheel: two rims would be too heavy for it
        for (int y = -2; y <= 6; y++) {
            for (int z = -4; z <= 4; z++) {
                double r = Math.hypot(y - 2, z);
                boolean spoke = (y == 2 || z == 0) && r < 4.0;
                boolean paddle = r >= 3.4 && r < 4.3 && (Math.floorMod(y + z, 2) == 0 || Math.abs(y - 2) == 3 || r < 3.7);
                if (spoke || r >= 2.6 && r < 3.5) {
                    c.set(BlockRole.BEAM, z == 0 ? BlockShape.AXIS_Y : BlockShape.AXIS_Z, h + 1, y, z - 4, h + 1, y, z - 4);
                } else if (paddle && y > -1) {
                    c.set(BlockRole.STREAK, BlockShape.SLAB_BOTTOM, h + 1, y, z - 4, h + 1, y, z - 4);
                }
            }
        }
        c.set(BlockRole.BEAM, BlockShape.AXIS_X, h + 1, 2, -4, h + 3, 2, -4);
        c.set(BlockRole.ASHLAR, h + 3, -3, -4, h + 3, 2, -4).set(BlockRole.BELT, BlockShape.SLAB_BOTTOM, h + 3, 3, -4, h + 3, 3, -4);
        c.pennant(0, 9, 0);
        return house(c, "mill", -h - 1, back - 1, h + 1, 1, 8, 2);
    }
}
