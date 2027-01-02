package com.fluctlight.mc.core.village;

import com.fluctlight.mc.core.arch.ArchAudit;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.FixtureKind;

/**
 * The house most people live in: stone below, timber and lime above, a gable to the street. Two of the same family never
 * stand next to each other with their ridges at the same height.
 *
 * @param half    the walls stand at -half and half
 * @param deep    from the front to the back, walls included
 * @param eave    height of the lowest tiles; with one floor the room is open up to them
 * @param sharp   see {@link Carpenter#roof}
 * @param upper   has a floor above, which leans out over the street by one block
 * @param bed     a real one. There are not many of those
 * @param trade   what the front says about who lives there
 */
record Dwelling(String name, int half, int deep, int eave, boolean sharp, boolean upper, BlockRole tiles, BlockRole lime, boolean bed, Trade trade) {
    enum Trade {
        NONE, FLOWERS, AWNING, LEFT_ALONE
    }

    /** In halves of a block, so that a ridge of half a beam counts as another height. */
    int ridge(int base) {
        return 2 * (base + Carpenter.top(half, eave, true)) + (sharp ? 2 : 1);
    }

    ArchAudit.House raise(Carpenter c) {
        int h = half;
        int back = 1 - deep;
        int face = upper ? 1 : 0;
        // What it stands on, and its floor
        c.set(BlockRole.PLINTH, -h, -2, back, h, -1, 0);
        c.set(BlockRole.FLOOR, 1 - h, -1, back + 1, h - 1, -1, -1);
        // Who has only one floor has limed it down to the plinth
        c.walls(upper && tiles != BlockRole.COPPER ? BlockRole.ASHLAR : lime, -h, 0, back, h, 2, 0);
        c.set(BlockRole.PLINTH, -h, 0, back, h, 0, back);
        c.set(BlockRole.PLINTH, -h, 0, 0, h, 0, 0);
        c.clear(1 - h, 0, back + 1, h - 1, upper ? 2 : eave - 1, -1);
        if (upper) {
            upper(c, h, back);
        } else {
            lower(c, h, back);
        }
        c.roof(tiles, h, eave, back - 1, face + 1, true, sharp);
        front(c, h, face);
        sides(c, h, back);
        int top = Carpenter.top(h, eave, true);
        c.chimney(h + 1, back + 2, h + 1, back + 2, 0, top + 1, trade == Trade.AWNING);
        if (trade != Trade.LEFT_ALONE) {
            c.pennant(0, top + 1, face);
        }
        home(c, h, back);
        return new ArchAudit.House(name, c.mapped(-h - 1, 0, back - 1, h + 1, top, face + 1), ridge(c.map(0, 0, 0)[1]));
    }

    /** One room, open to the rafters. */
    private void lower(Carpenter c, int h, int back) {
        for (int y = 3; y < eave; y++) {
            c.set(lime, -h, y, back, -h, y, 0);
            c.set(lime, h, y, back, h, y, 0);
        }
        for (int z : new int[]{back, 0}) {
            c.gable(lime, h, eave, z, true, 3);
            for (int x : new int[]{-h, h}) {
                c.post(x, 0, eave, z);
            }
        }
        c.gable(lime, h, eave, 0, true, 3);
        // Inside of the gables and under the tiles it stays open
        for (int y = eave; y < eave + h; y++) {
            int w = h - 1 - (y - eave);
            if (w >= 0) {
                c.clear(-w, y, back + 1, w, y, -1);
            }
        }
        for (int z = back + 3; z < -1; z += 3) {
            c.beamX(-h, h, eave, z);
            c.post(0, eave + 1, eave + h, z);
            c.put(FixtureKind.HANGING_LANTERN, z == back + 3 ? 1 : -1, eave - 1, z);
        }
        c.beamX(-h + 1, h - 1, 3, 0);
        c.beamX(-h + 1, h - 1, 3, 1);
        c.beamX(-h, h, 3, back - 1 + (eave > 2 ? 0 : 1));
    }

    private void upper(Carpenter c, int h, int back) {
        // The floor above leans out over the street
        c.walls(lime, -h, 4, back, h, eave, 1);
        c.set(BlockRole.STREAK, 1 - h, 3, back + 1, h - 1, 3, 0);
        c.clear(1 - h, 4, back + 1, h - 1, eave, 0);
        for (int y = eave; y < eave + h; y++) {
            int w = h - 1 - (y - eave);
            if (w >= 0) {
                c.clear(-w, y, back + 1, w, y, 0);
            }
        }
        for (int z : new int[]{back, 1}) {
            c.gable(lime, h, eave, z, true, 4);
            c.beamX(-h, h, eave, z);
            c.post(0, eave + 1, eave + h, z);
            for (int x : new int[]{-h, 0, h}) {
                c.post(x, 4, eave, z);
            }
        }
        for (int x : new int[]{-h, h}) {
            for (int z = back; z < 0; z += 3) {
                c.post(x, 0, eave, z);
            }
            c.beamZ(x, 3, back, 1);
            c.beamZ(x + Integer.signum(x), 3, back, 1);
            c.set(BlockRole.BEAM, BlockShape.EAVE_NORTH, x, 2, 1, x, 2, 1);
        }
        c.beamX(-h, h, 3, 1);
        c.beamX(-h, h, 3, back);
        c.beamX(-h, h, 3, back - 1);
        for (int z = back + 3; z < -1; z += 4) {
            c.beamX(1 - h, h - 1, 3, z);
        }
        c.put(FixtureKind.HANGING_LANTERN, 0, 2, -2);
        c.put(FixtureKind.HANGING_LANTERN, 1, 2, back + 3);
        // Somebody is always up late
        c.put(FixtureKind.LANTERN, 1 - h, 4, -1).put(FixtureKind.LANTERN, h - 1, 4, back + 1);
    }

    private void front(Carpenter c, int h, int face) {
        int door = trade == Trade.AWNING ? 0 : 1 - h + 1;
        c.door(name, door, 0, 0);
        if (trade == Trade.AWNING) {
            c.windowX(1 - h, -2, 1, 2, 0).windowX(2, h - 1, 1, 2, 0);
        } else {
            c.windowX(h - 2 - (h > 3 ? 1 : 0), h - 1, 1, upper || eave > 2 ? 2 : 1, 0);
            if (trade != Trade.LEFT_ALONE || h > 3) {
                c.boxes(h - 2 - (h > 3 ? 1 : 0), h - 1, 0, 1);
            }
        }
        c.set(BlockRole.ROAD, door, -1, 1, door, -1, 2);
        if (upper) {
            c.put(FixtureKind.HANGING_LANTERN, door + 1, 2, 1);
            if (eave > 5) {
                c.windowX(1 - h, -1, 5, 6, 1).windowX(1, h - 1, 5, 6, 1);
                c.boxes(1 - h, -1, 4, 2).boxes(1, h - 1, 4, 2);
                c.windowX(0, 0, eave + 1, eave + 1, 1);
            } else {
                c.windowX(-2, -1, 5, 5, 1).windowX(1, 2, 5, 5, 1).windowX(-1, -1, 6, 6, 1).windowX(1, 1, 6, 6, 1);
                c.boxes(-2, -1, 4, 2).boxes(1, 2, 4, 2);
            }
        } else {
            c.put(FixtureKind.HANGING_LANTERN, door + 1, 2, 1);
            c.windowX(-1, 1, eave + 1 + (eave == 2 ? 0 : 0), eave + 1, 0);
            if (eave + 1 > 4 || h > 3) {
                c.post(0, eave + 2, eave + h, 0);
            }
        }
        if (trade == Trade.AWNING) {
            c.awning(-h, h, 3, 2, 3);
        }
    }

    private void sides(Carpenter c, int h, int back) {
        int mid = back / 2;
        for (int x : new int[]{-h, h}) {
            c.windowZ(x, 1, 1, mid, mid + 1);
            if (upper) {
                for (int z = back + 1; z + 1 < 0; z += 3) {
                    if (z != back + 1 || x < 0) {
                        c.windowZ(x, Math.min(5, eave), Math.min(5, eave), z, z + 1);
                    }
                }
            }
        }
        c.windowX(-1, 1, upper ? 5 : Math.min(eave, 3) - 1, upper ? 5 : Math.min(eave, 3), back);
        if (upper) {
            c.windowX(-1, 0, 1, 1, back);
        }
    }

    /** Hearth, table, somewhere to sleep and a shelf: nobody has less. */
    private void home(Carpenter c, int h, int back) {
        int far = back + 1;
        if (trade == Trade.LEFT_ALONE) {
            return;
        }
        int blanket = c.cloth.at(name.length());
        if (bed) {
            c.put(FixtureKind.BED, 1 - h, 0, far + 1, Side.NORTH, blanket);
        } else {
            c.put(FixtureKind.BUNK, 1 - h, 0, far + 1, Side.NORTH, blanket);
        }
        c.put(FixtureKind.CRATE, 1 - h, 0, far + 2, Side.EAST);
        c.put(FixtureKind.CANDLE, 1 - h, 1, far + 2);
        c.put(FixtureKind.FURNACE, h - 1, 0, back + 2, Side.WEST);
        c.put(FixtureKind.SHELF, h - 1, 0, far, Side.SOUTH).put(FixtureKind.POT, h - 2, 0, far);
        if (deep > 7) {
            c.put(FixtureKind.WATER_CAULDRON, h - 1, 0, back + 3);
        }
        c.put(FixtureKind.TABLE, h - 1, 0, -3).put(FixtureKind.TABLE, h - 1, 0, -2);
        c.put(FixtureKind.BENCH, h - 2, 0, -3, Side.EAST);
        // Half a cake: somebody has just got up
        c.put(half > 3 ? FixtureKind.CAKE : FixtureKind.CANDLES, h - 1, 1, -3).put(FixtureKind.DRIED_FLOWERS, h - 1, 1, -2);
        c.row(FixtureKind.CARPET, -1, 0, back / 2, 0, back / 2 + 1, Side.SOUTH, blanket);
    }
}
