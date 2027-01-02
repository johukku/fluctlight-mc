package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.SurvivalAudit;
import com.fluctlight.mc.core.arch.survival.Townhouse.Back;

/**
 * The ten houses and who lives in them. Each is drawn with its front in the south, so in the houses south of the street
 * x runs from east to west. Three roofed walks join their upper floors: from the inn one gets to the upper lane without
 * setting foot on the street.
 */
final class TownHouses {
    private static final Side N = Side.NORTH;
    private static final Side E = Side.EAST;
    private static final Side S = Side.SOUTH;
    private static final Side W = Side.WEST;
    private static final int UP = Craft.STOREY;
    private static final int TOP = 2 * Craft.STOREY;

    private final Craft c;

    TownHouses(Craft c) {
        this.c = c;
    }

    void raise() {
        store(c.at(15, 0, 27, N));
        inn(c.at(34, 0, 27, N));
        tailor(c.at(46, 0, 27, N));
        weavers(c.at(15, 0, 40, N));
        cooper(c.at(34, 0, 40, N));
        smithy(c.at(1, 0, 20, S));
        bakery(c.at(32, 0, 20, S));
        herbalist(c.at(1, DenseTownBlock.LOW, 7, S));
        lampHall(c.at(15, DenseTownBlock.HIGH, 7, S));
        surveyor(c.at(31, DenseTownBlock.HIGH, 7, S));
        walks();
    }

    // ---- What they have in common ---------------------------------------------------------------------

    /** Along the back wall, one flight behind the other, as far up as somebody lives. */
    private static void stairs(Craft h, Townhouse t) {
        int z = t.rear() + 1;
        for (int i = 0; i + 1 < t.open(); i++) {
            int x = 3 + 5 * i;
            int y = UP * i;
            h.strip(x, y, z, x + 3, y + 2, z);
            h.steps(BlockRole.FLOOR, BlockRole.STREAK, x, y, z, 1, 0, UP, 1);
            h.row(FixtureKind.RAIL, x - 1, y + UP, z + 1, x + 2, z + 1, S);
            h.place("stairs " + (i + 1), x - 1, y, z, Layer.INTERIOR_STAIR).place("landing " + (i + 2), x + 4, y + UP, z, Layer.INTERIOR_STAIR);
            h.way(Layer.INTERIOR_STAIR, 1, 2, false, "stairs " + (i + 1), "landing " + (i + 2));
        }
    }

    /** A board over the street that says what can be had here. */
    private static void sign(Craft h, int x, int z) {
        h.set(BlockRole.BEAM, BlockShape.AXIS_Z, x, 3, z, x, 3, z + 1);
        h.put(FixtureKind.SIGN_BOARD, x, 2, z + 1, E);
    }

    private static void lamps(Craft h, int y, int... xz) {
        for (int i = 0; i < xz.length; i += 2) {
            h.put(FixtureKind.HANGING_LANTERN, xz[i], y + 2, xz[i + 1]);
        }
    }

    private static void table(Craft h, int x0, int x1, int y, int z) {
        h.row(FixtureKind.TABLE, x0, y, z, x1, z, S);
    }

    private static void bed(Craft h, int x, int y, int z, Side head, int tint) {
        h.put(FixtureKind.BED, x, y, z, head, tint);
    }

    /** A backdoor onto whatever lies behind the house. */
    private static void backdoor(Craft h, Townhouse t, String name, int x, int y) {
        h.at(x, y, t.rear(), N).door(name, 0, 0, 0);
    }

    // ---- South of the street --------------------------------------------------------------------------

    /** Everything one needs and has forgotten to bring: the general store, its loft, and the family above it. */
    private void store(Craft at) {
        Craft h = at.under("store");
        Townhouse t = new Townhouse("store", 15, 10, new int[]{0, 0, 1}, 3, true, true, true, Back.LANE, Roof.EAVES, BlockRole.TILE, BlockRole.PLASTER).raise(h);
        t.roof(h, false);
        stairs(h, t);
        h.door("store", 6, 0, -2);
        h.awning(0, 4, 3, 1, 1);
        sign(h, 9, 0);
        h.put(FixtureKind.BARREL, 1, 0, -1).put(FixtureKind.CRATE, 2, 0, -1, S).put(FixtureKind.PUMPKIN_HEAD, 1, 1, -1, S).put(FixtureKind.HAY, 12, 0, -1).put(FixtureKind.POT, 13, 0, -1);
        // Shelves to the ceiling behind a long counter
        h.row(FixtureKind.SHELF, 8, 0, -8, 9, -8, S).row(FixtureKind.CHEST_BOARDS, 10, 0, -8, 12, -8, S).row(FixtureKind.BARREL, 8, 1, -8, 10, -8, S).row(FixtureKind.SHELF, 11, 1, -8, 12, -8, S);
        table(h, 8, 11, 0, -6);
        h.put(FixtureKind.CANDLES, 8, 1, -6).put(FixtureKind.POT, 9, 1, -6).put(FixtureKind.CAKE, 11, 1, -6);
        h.row(FixtureKind.CRATE, 13, 0, -5, 13, -3, E).put(FixtureKind.CRATE, 13, 1, -4, E).put(FixtureKind.BARREL, 1, 0, -4).put(FixtureKind.BARREL, 1, 0, -3).put(FixtureKind.FLOWER_POT, 1, 1, -3);
        h.put(FixtureKind.HAY, 1, 0, -5).put(FixtureKind.CRATE, 2, 0, -3, S).row(FixtureKind.CARPET, 5, 0, -4, 7, -3, S, 13);
        lamps(h, 0, 10, -5, 3, -5);
        // The loft: what has come with the last cart
        h.row(FixtureKind.CRATE, 1, UP, -5, 1, -2, E).row(FixtureKind.BARREL, 1, UP + 1, -4, 1, -3, S).put(FixtureKind.HAY, 2, UP, -1).put(FixtureKind.HAY, 1, UP, -1);
        h.put(FixtureKind.MAP_TABLE, 13, UP, -3).put(FixtureKind.LECTERN, 13, UP, -5, W).put(FixtureKind.STOOL, 12, UP, -3);
        h.row(FixtureKind.TIMBER, 9, UP, -2, 11, -2, S).row(FixtureKind.CARPET, 6, UP, -5, 8, -4, S, 12);
        lamps(h, UP, 4, -4, 10, -4);
        // And above it the merchant sleeps, close to the walk to the inn
        bed(h, 12, TOP, -1, E, 13);
        h.put(FixtureKind.CRATE, 12, TOP, 0, W).put(FixtureKind.CANDLES, 12, TOP + 1, 0).row(FixtureKind.SHELF, 13, TOP, -7, 13, -6, W);
        table(h, 9, 10, TOP, -5);
        h.put(FixtureKind.BENCH, 9, TOP, -6, S).put(FixtureKind.BENCH, 10, TOP, -4, N).put(FixtureKind.CAKE, 9, TOP + 1, -5).put(FixtureKind.DRIED_FLOWERS, 10, TOP + 1, -5);
        h.put(FixtureKind.FURNACE, 1, TOP, -7, E).put(FixtureKind.WATER_CAULDRON, 1, TOP, -8).row(FixtureKind.CARPET, 8, TOP, -3, 11, -2, S, h.cloth.dye());
        h.put(FixtureKind.FLOWER_POT, 1, TOP, 0);
        lamps(h, TOP, 4, -5, 11, -5);
        Roof.chimney(h, 1, -7, 12, 18, false);
    }

    /** The Spool's Rest. Five floors at the corner, and the best window of the town on the third of them. */
    private void inn(Craft at) {
        Craft h = at.under("inn");
        Townhouse t = new Townhouse("inn", 16, 10, new int[]{0, 0, 1, 1}, 3, true, false, true, Back.LANE, Roof.dormered(Roof.EAVES, 4, 5), BlockRole.TILE, BlockRole.PLASTER).raise(h);
        turret(h, t);
        t.roof(h, true);
        stairs(h, t);
        h.door("inn", 9, 0, -2);
        sign(h, 11, 0);
        h.awning(5, 8, 3, 1, 1);
        // Tables under the arches, for whoever wants to see who rides by
        h.put(FixtureKind.TABLE, 3, 0, -1).put(FixtureKind.STOOL, 2, 0, -1).put(FixtureKind.CANDLE, 3, 1, -1).put(FixtureKind.BARREL, 13, 0, -1).put(FixtureKind.FLOWER_POT, 13, 1, -1);
        // The room everybody sits in
        h.row(FixtureKind.FURNACE, 14, 0, -6, 14, -5, W).set(BlockRole.RECESS, 14, 1, -6, 14, 2, -5).set(BlockRole.RECESS, 14, 0, -7, 14, 2, -7).set(BlockRole.RECESS, 14, 0, -4, 14, 2, -4);
        h.row(FixtureKind.BARREL, 8, 0, -8, 12, -8, S).row(FixtureKind.BARREL, 9, 1, -8, 11, -8, S).put(FixtureKind.CANDLES, 8, 1, -8).put(FixtureKind.POT, 12, 1, -8);
        table(h, 8, 11, 0, -6);
        h.put(FixtureKind.CAKE, 9, 1, -6).put(FixtureKind.CANDLE, 11, 1, -6);
        table(h, 3, 5, 0, -5);
        h.row(FixtureKind.BENCH, 3, 0, -6, 5, -6, S).row(FixtureKind.BENCH, 3, 0, -4, 5, -4, N).put(FixtureKind.CANDLES, 4, 1, -5).put(FixtureKind.CAKE, 3, 1, -5);
        table(h, 1, 1, 0, -3);
        h.put(FixtureKind.BENCH, 2, 0, -3, W).put(FixtureKind.DRIED_FLOWERS, 1, 1, -3).row(FixtureKind.CARPET, 7, 0, -4, 10, -3, S, 14).put(FixtureKind.STOOL, 13, 0, -3);
        lamps(h, 0, 4, -3, 10, -4, 1, -6);
        // Four beds for carters, two and two
        bed(h, 1, UP, -2, N, 11);
        bed(h, 3, UP, -2, N, 14);
        h.put(FixtureKind.CRATE, 2, UP, -3, S).put(FixtureKind.CANDLE, 2, UP + 1, -3).set(BlockRole.STREAK, 5, UP, -3, 5, UP + 2, -1).put(FixtureKind.CRATE, 1, UP, -1, S).put(FixtureKind.CRATE, 3, UP, -1, S);
        bed(h, 14, UP, -2, N, 4);
        h.put(FixtureKind.BARREL, 14, UP, -1).put(FixtureKind.CANDLES, 14, UP + 1, -1).row(FixtureKind.SHELF, 14, UP, -8, 14, -7, W);
        table(h, 8, 9, UP, -3);
        h.put(FixtureKind.BENCH, 8, UP, -4, S).put(FixtureKind.BENCH, 9, UP, -2, N).put(FixtureKind.FLOWER_POT, 8, UP + 1, -3).row(FixtureKind.CARPET, 10, UP, -6, 12, -5, S, 11);
        lamps(h, UP, 3, -5, 10, -4);
        room(h);
        h.put(FixtureKind.PLATE, 5, TOP + 1, -8, S);
        Roof.chimney(h, 14, -6, 16, 24, true);
    }

    /** The room of whoever comes from far away: a bed, a desk, a chair that is turned to the window, and a door to the balcony. */
    private static void room(Craft h) {
        h.set(BlockRole.STREAK, 1, TOP, -5, 8, TOP + 2, -5).set(BlockRole.STREAK, 8, TOP, -4, 8, TOP + 2, 0);
        for (int x : new int[]{4, 8}) {
            h.post(x, TOP, TOP + 2, -5);
        }
        h.post(8, TOP, TOP + 2, 0);
        h.clear(7, TOP, -5, 7, TOP + 1, -5).put(FixtureKind.DOOR, 7, TOP, -5, N);
        bed(h, 2, TOP, -4, W, 9);
        h.put(FixtureKind.CRATE, 1, TOP, -3, E).put(FixtureKind.CANDLES, 1, TOP + 1, -3).row(FixtureKind.CARPET, 3, TOP, -3, 5, -2, S, 9);
        table(h, 1, 1, TOP, -1);
        h.put(FixtureKind.BENCH, 2, TOP, -1, W).put(FixtureKind.FLOWER_POT, 1, TOP + 1, -1).put(FixtureKind.SHELF, 1, TOP, 0, E).put(FixtureKind.CHEST_BOARDS, 7, TOP, -1, W).put(FixtureKind.CANDLE, 7, TOP + 1, -1);
        lamps(h, TOP, 5, -3);
        // Out to the balcony
        h.strip(4, TOP, 1, 8, TOP + 3, 3);
        h.set(BlockRole.FLOOR, 4, TOP - 1, 2, 8, TOP - 1, 3).row(FixtureKind.RAIL, 4, TOP, 3, 8, 3, S).put(FixtureKind.RAIL, 4, TOP, 2, E).put(FixtureKind.RAIL, 8, TOP, 2, E);
        h.set(BlockRole.BEAM, BlockShape.EAVE_NORTH, 4, TOP - 2, 2).set(BlockRole.BEAM, BlockShape.EAVE_NORTH, 8, TOP - 2, 2);
        h.clear(6, TOP, 1, 6, TOP + 1, 1).put(FixtureKind.DOOR, 6, TOP, 1, N).put(FixtureKind.LANTERN, 4, TOP + 1, 3).put(FixtureKind.FLOWER_POT, 8, TOP + 1, 3);
        h.d.door("balcony", 6, TOP, 2, 6, TOP, 0);
        h.place("balcony", 6, TOP, 2, Layer.BRIDGE_DECK);
        // The other half of the floor: where one waits for the walk over the alley
        h.row(FixtureKind.BENCH, 10, TOP, -1, 11, -1, N).put(FixtureKind.TABLE, 12, TOP, -1).put(FixtureKind.CANDLES, 12, TOP + 1, -1).row(FixtureKind.CARPET, 9, TOP, -6, 13, -5, S, 14);
        h.put(FixtureKind.SHELF, 1, TOP, -8, E).put(FixtureKind.SHELF, 1, TOP, -7, E).put(FixtureKind.POT, 14, TOP, -1).put(FixtureKind.HOOK, 1, TOP + 2, -6, E);
        lamps(h, TOP, 11, -3, 4, -6);
    }

    /** A little tower grows out of the corner above the alley, as high as anything in the town. */
    private static void turret(Craft h, Townhouse t) {
        int x0 = 12;
        int y0 = UP;
        int y1 = t.eave() + 4;
        h.set(BlockRole.BEAM, BlockShape.EAVE_NORTH, 12, y0 + 3, 2, 15, y0 + 3, 2);
        for (int y = TOP; y < y1; y += UP) {
            h.set(BlockRole.STREAK, x0, Math.max(y, 12), -2, 15, y + 3, 1);
            Townhouse.timber(h.move(x0, y, 2), 4, false, false, BlockRole.PATCH);
            if (y >= t.eave()) {
                Townhouse.timber(h.at(15, y, 2, E), 5, false, false, BlockRole.PATCH);
                Townhouse.timber(h.at(x0, y, -2, W), 5, false, false, BlockRole.PATCH);
                Townhouse.timber(h.at(15, y, -2, N), 4, false, false, BlockRole.PATCH);
            }
        }
        int top = Roof.lay(h, Roof.SPIRE, BlockRole.COPPER, BlockRole.PATCH, x0 - 1, -3, 16, 3, y1, false, false, true);
        h.set(BlockRole.RIDGE, BlockShape.AXIS_Y, 13, top, 0, 14, top, 0);
    }

    /** Sixteen bolts of cloth for sixteen colours, and a loom for each hand. */
    private void tailor(Craft at) {
        Craft h = at.under("tailor");
        Townhouse t = new Townhouse("tailor", 12, 10, new int[]{0, 0, 1}, 1, true, true, false, Back.LANE, Roof.MANSARD, BlockRole.COPPER, BlockRole.PATCH).raise(h);
        t.roof(h, false);
        h.door("tailor", 5, 0, -2);
        h.awning(6, 10, 3, 1, 1);
        sign(h, 3, 0);
        for (int i = 0; i < 16; i++) {
            h.put(FixtureKind.WOOL, 1 + i % 8, i / 8, -8, S, i);
        }
        h.row(FixtureKind.LOOM, 1, 0, -6, 1, -4, E).put(FixtureKind.STOOL, 2, 0, -5);
        table(h, 5, 8, 0, -5);
        h.put(FixtureKind.CARPET, 5, 1, -5, S, 2).put(FixtureKind.CARPET, 6, 1, -5, S, 3).put(FixtureKind.CANDLES, 8, 1, -5).put(FixtureKind.BENCH, 6, 0, -6, S);
        h.put(FixtureKind.HAY, 10, 0, -3).put(FixtureKind.PUMPKIN_HEAD, 10, 1, -3, N).put(FixtureKind.CRATE, 10, 0, -4, W).put(FixtureKind.SHELF, 10, 0, -7, W).put(FixtureKind.SHELF, 10, 1, -7, W).put(FixtureKind.BARREL, 10, 0, -6);
        h.row(FixtureKind.CARPET, 4, 0, -3, 6, -3, S, h.cloth.dye());
        h.put(FixtureKind.BARREL, 1, 0, -1).put(FixtureKind.WOOL, 1, 1, -1, S, 14).put(FixtureKind.WOOL, 10, 0, -1, S, 4).put(FixtureKind.WOOL, 9, 0, -1, S, 11).put(FixtureKind.WOOL, 10, 1, -1, S, 6);
        lamps(h, 0, 3, -5, 8, -4);
    }

    // ---- The back row, whose backs are the wall of the town -------------------------------------------

    private void weavers(Craft at) {
        Craft h = at.under("weavers");
        Townhouse t = new Townhouse("weavers", 15, 7, new int[]{0, 1, 1}, 1, false, true, true, Back.RAMPART, Roof.EAVES, BlockRole.SLATE, BlockRole.PATCH).raise(h);
        t.roof(h, false);
        h.door("weavers", 6, 0, 0);
        h.put(FixtureKind.LOOM, 1, 0, -2, E).put(FixtureKind.LOOM, 1, 0, -4, E).put(FixtureKind.BENCH, 2, 0, -2, W);
        h.put(FixtureKind.WOOL, 1, 0, -5, S, h.cloth.dye()).put(FixtureKind.WOOL, 2, 0, -5, S, 0).put(FixtureKind.WOOL, 1, 1, -5, S, 0);
        h.row(FixtureKind.FURNACE, 9, 0, -5, 9, -5, S).put(FixtureKind.WATER_CAULDRON, 10, 0, -5).put(FixtureKind.POT, 8, 0, -5);
        table(h, 5, 6, 0, -4);
        h.put(FixtureKind.BENCH, 4, 0, -4, E).put(FixtureKind.CAKE, 5, 1, -4).put(FixtureKind.CANDLE, 6, 1, -4);
        bed(h, 13, 0, -4, N, h.cloth.dye());
        h.put(FixtureKind.CRATE, 12, 0, -5, S).put(FixtureKind.CANDLES, 12, 1, -5).put(FixtureKind.SHELF, 13, 0, -1, W).row(FixtureKind.CARPET, 10, 0, -3, 11, -2, S, 0);
        lamps(h, 0, 4, -3, 10, -3);
    }

    private void cooper(Craft at) {
        Craft h = at.under("cooper");
        Townhouse t = new Townhouse("cooper", 16, 7, new int[]{0, 1, 1}, 1, false, true, true, Back.RAMPART, Roof.dormered(Roof.EAVES, 8, 4), BlockRole.TILE, BlockRole.PLASTER).raise(h);
        t.roof(h, true);
        h.door("cooper", 10, 0, 0);
        h.row(FixtureKind.BARREL, 1, 0, -5, 4, -5, S).row(FixtureKind.BARREL, 1, 1, -5, 3, -5, S).put(FixtureKind.BARREL, 1, 0, -4);
        h.put(FixtureKind.STONECUTTER, 6, 0, -5, S).put(FixtureKind.WORKBENCH, 7, 0, -5).row(FixtureKind.TIMBER, 1, 0, -2, 1, -1, E).put(FixtureKind.TIMBER, 1, 1, -1, E);
        h.put(FixtureKind.GRINDSTONE, 4, 0, -2, S).put(FixtureKind.STOOL, 6, 0, -3);
        bed(h, 14, 0, -4, N, 12);
        h.put(FixtureKind.CRATE, 13, 0, -5, S).put(FixtureKind.CANDLES, 13, 1, -5).put(FixtureKind.FURNACE, 11, 0, -5, S).put(FixtureKind.POT, 10, 0, -5).put(FixtureKind.TABLE, 14, 0, -1).put(FixtureKind.DRIED_FLOWERS, 14, 1, -1);
        lamps(h, 0, 4, -3, 11, -3);
    }

    // ---- North of the street --------------------------------------------------------------------------

    /** The hearth is on the street side, so that everybody sees what is in the fire. */
    private void smithy(Craft at) {
        Craft h = at.under("smithy");
        Townhouse t = new Townhouse("smithy", 15, 10, new int[]{0, 1, 1}, 3, false, true, true, Back.LANE, Roof.HIP, BlockRole.SLATE, BlockRole.PLASTER).raise(h);
        t.roof(h, true);
        stairs(h, t);
        // Two bays stand open, as a forge has to
        h.strip(8, 0, 0, 10, 2, 2);
        h.clear(8, 0, 0, 10, 2, 0);
        h.d.door("smithy", 9, 0, 1, 9, 0, -1);
        sign(h, 5, 1);
        h.set(BlockRole.FLOOR, 1, -1, -8, 13, -1, -1).set(BlockRole.BED, 7, -1, -6, 13, -1, -1);
        h.row(FixtureKind.BLAST_FURNACE, 13, 0, -5, 13, -4, W).put(FixtureKind.FURNACE, 13, 0, -3, W).set(BlockRole.RECESS, 13, 1, -5, 13, 2, -3);
        h.put(FixtureKind.ANVIL, 10, 0, -4, S).put(FixtureKind.ANVIL, 8, 0, -6, E).put(FixtureKind.WATER_CAULDRON, 12, 0, -1).put(FixtureKind.GRINDSTONE, 6, 0, -2, E).put(FixtureKind.SMITHING_TABLE, 1, 0, -5);
        h.put(FixtureKind.BARREL, 13, 0, -1).row(FixtureKind.LANCE, 1, 0, -3, 1, -2, E).put(FixtureKind.PLATE, 1, 1, -5, E).put(FixtureKind.PLATE, 1, 1, -6, E).put(FixtureKind.CRATE, 1, 0, -1, S).put(FixtureKind.BARREL, 3, 0, -1);
        h.put(FixtureKind.HOOK, 1, 2, -3, E).put(FixtureKind.BARREL, 12, 0, -8).put(FixtureKind.CRATE, 13, 0, -8, S);
        lamps(h, 0, 4, -4, 9, -3);
        // Above the fire it is warm: two apprentices, and the back door to the lower lane
        backdoor(h, t, "smithy back", 12, UP);
        h.row(FixtureKind.BUNK, 1, UP, -2, 1, -2, N, 7).row(FixtureKind.BUNK, 1, UP, -5, 1, -5, N, 12);
        h.put(FixtureKind.CRATE, 1, UP, -1, S).put(FixtureKind.CANDLES, 1, UP + 1, -1);
        table(h, 8, 9, UP, -3);
        h.put(FixtureKind.BENCH, 8, UP, -4, S).put(FixtureKind.BENCH, 9, UP, -2, N).put(FixtureKind.CAKE, 9, UP + 1, -3).put(FixtureKind.SHELF, 13, UP, -3, W).put(FixtureKind.BARREL, 13, UP, -4).row(FixtureKind.CARPET, 4, UP, -4, 5, -3, S, 7);
        lamps(h, UP, 4, -3, 11, -4);
        // The smith, and the walk over the street in the middle of the floor
        bed(h, 12, TOP, -2, E, 14);
        h.put(FixtureKind.CRATE, 12, TOP, -1, W).put(FixtureKind.CANDLES, 12, TOP + 1, -1).put(FixtureKind.CHEST_BOARDS, 13, TOP, -5, W).row(FixtureKind.PLATE, 1, TOP + 1, -3, 1, -2, E);
        table(h, 2, 2, TOP, -2);
        h.put(FixtureKind.STOOL, 2, TOP, -3).put(FixtureKind.DRIED_FLOWERS, 2, TOP + 1, -2).put(FixtureKind.BARREL, 1, TOP, -8).put(FixtureKind.MAP_TABLE, 1, TOP, 0).row(FixtureKind.CARPET, 9, TOP, -5, 11, -4, S, 14);
        lamps(h, TOP, 4, -4, 10, -3);
        Roof.chimney(h, 13, -4, 12, 19, true);
        Roof.chimney(h, 2, -7, 12, 17, false);
    }

    /** From the street one goes in for bread, and two floors up one comes out on the upper lane. */
    private void bakery(Craft at) {
        Craft h = at.under("bakery");
        Townhouse t = new Townhouse("bakery", 15, 10, new int[]{0, 1, 1, 1}, 3, false, true, true, Back.LANE, Roof.GABLE, BlockRole.TILE, BlockRole.PATCH).raise(h);
        t.roof(h, false);
        stairs(h, t);
        h.door("bakery", 5, 0, 0);
        sign(h, 2, 1);
        DenseTownBlock.stall(h.move(11, 0, 1), 0);
        h.row(FixtureKind.OVEN, 13, 0, -6, 13, -4, W).set(BlockRole.RECESS, 13, 1, -6, 13, 2, -4).put(FixtureKind.TIMBER, 13, 0, -7, W).put(FixtureKind.HAY, 13, 0, -2).put(FixtureKind.HAY, 13, 1, -2).put(FixtureKind.BARREL, 12, 0, -2);
        table(h, 8, 10, 0, -4);
        h.put(FixtureKind.CAKE, 8, 1, -4).put(FixtureKind.CAKE, 9, 1, -4).put(FixtureKind.CANDLES, 10, 1, -4).put(FixtureKind.WATER_CAULDRON, 1, 0, -6).put(FixtureKind.POT, 1, 0, -7);
        h.row(FixtureKind.BARREL, 1, 0, -3, 1, -2, S).put(FixtureKind.CAKE, 1, 1, -2).put(FixtureKind.CRATE, 9, 0, -8, S).put(FixtureKind.CRATE, 10, 0, -8, S).put(FixtureKind.HAY, 11, 0, -8).row(FixtureKind.CARPET, 5, 0, -3, 6, -2, S, 1);
        lamps(h, 0, 4, -4, 9, -2);
        bed(h, 1, UP, -2, N, 1);
        bed(h, 3, UP, -2, N, 4);
        h.put(FixtureKind.CRATE, 2, UP, -3, S).put(FixtureKind.CANDLE, 2, UP + 1, -3).put(FixtureKind.CRATE, 2, UP, 0, N).put(FixtureKind.FURNACE, 13, UP, -5, W).put(FixtureKind.SHELF, 13, UP, -4, W).put(FixtureKind.WATER_CAULDRON, 13, UP, -6);
        table(h, 9, 10, UP, -3);
        h.put(FixtureKind.BENCH, 9, UP, -4, S).put(FixtureKind.BENCH, 10, UP, -2, N).put(FixtureKind.CAKE, 10, UP + 1, -3).put(FixtureKind.FLOWER_POT, 9, UP + 1, -3).row(FixtureKind.CARPET, 6, UP, -4, 7, -2, S, 4);
        lamps(h, UP, 4, -4, 11, -5);
        // Flour is brought in from above, where carts can stop
        backdoor(h, t, "bakery back", 3, TOP);
        h.row(FixtureKind.HAY, 13, TOP, -4, 13, -2, S).row(FixtureKind.HAY, 13, TOP + 1, -3, 13, -2, S).put(FixtureKind.MILLSTONE, 10, TOP, -3).put(FixtureKind.MILLSTONE, 10, TOP + 1, -3).row(FixtureKind.BARREL, 1, TOP, -5, 1, -3, S);
        h.put(FixtureKind.CRATE, 1, TOP, -1, E).put(FixtureKind.COMPOSTER, 6, TOP, -1).put(FixtureKind.LECTERN, 1, TOP, 0, E).row(FixtureKind.CARPET, 3, TOP, -6, 5, -5, S, 12);
        lamps(h, TOP, 4, -4, 10, -5);
        Roof.chimney(h, 12, -7, 16, 22, true);
    }

    private void herbalist(Craft at) {
        Craft h = at.under("herbalist");
        Townhouse t = new Townhouse("herbalist", 14, 7, new int[]{0, 1, 1}, 2, false, true, false, Back.RAMPART, Roof.MANSARD, BlockRole.COPPER, BlockRole.PLASTER).raise(h);
        t.roof(h, true);
        stairs(h, t);
        h.door("herbalist", 9, 0, 0);
        h.put(FixtureKind.FLOWER_POT, 6, 0, 1).put(FixtureKind.FLOWER_POT, 7, 0, 1).put(FixtureKind.POT, 11, 0, 1);
        h.row(FixtureKind.TABLE, 12, 0, -4, 12, -2, S).put(FixtureKind.FLOWER_POT, 12, 1, -4).put(FixtureKind.DRIED_FLOWERS, 12, 1, -3).put(FixtureKind.CANDLES, 12, 1, -2);
        h.row(FixtureKind.CHEST_BOARDS, 8, 0, -5, 10, -5, S).row(FixtureKind.FLOWER_POT, 8, 1, -5, 10, -5, S).put(FixtureKind.WATER_CAULDRON, 1, 0, -3).put(FixtureKind.CAMPFIRE, 1, 0, -2);
        h.put(FixtureKind.LEAVES, 1, 0, -1).put(FixtureKind.COMPOSTER, 2, 0, -1).put(FixtureKind.STOOL, 11, 0, -3).row(FixtureKind.CARPET, 6, 0, -3, 8, -2, S, 5);
        lamps(h, 0, 4, -2, 10, -2);
        bed(h, 11, UP, -1, E, 5);
        h.put(FixtureKind.CRATE, 11, UP, 0, W).put(FixtureKind.CANDLES, 11, UP + 1, 0).row(FixtureKind.DRIED_FLOWERS, 1, UP, -4, 1, -3, S).put(FixtureKind.LEAVES, 1, UP, -5);
        table(h, 1, 2, UP, -1);
        h.put(FixtureKind.STOOL, 2, UP, -2).put(FixtureKind.FLOWER_POT, 1, UP + 1, -1).put(FixtureKind.CAKE, 2, UP + 1, -1).put(FixtureKind.SHELF, 12, UP, -5, S).put(FixtureKind.SHELF, 11, UP, -5, S).row(FixtureKind.CARPET, 7, UP, -3, 9, -2, S, 5);
        lamps(h, UP, 4, -3, 10, -3);
        Roof.chimney(h, 1, -4, 12, 18, true);
    }

    /** Where oil is kept and letters are written. Its lantern is the last light of the town to go out. */
    private void lampHall(Craft at) {
        Craft h = at.under("lamp hall");
        Townhouse t = new Townhouse("lamp hall", 16, 7, new int[]{0, 0, 0}, 1, false, false, false, Back.RAMPART, Roof.EAVES, BlockRole.SLATE, BlockRole.PATCH).raise(h);
        t.roof(h, true);
        // Where the lane is still lower there is only its base to be seen
        h.set(BlockRole.BED, 0, -4, 0, 11, -1, 0).set(BlockRole.PLINTH, 0, -4, 0, 11, -4, 0);
        for (int x : new int[]{0, 4, 8, 11}) {
            h.set(BlockRole.TRIM, x, -4, 0, x, -1, 0);
        }
        h.set(BlockRole.RECESS, 2, -3, 0, 2, -2, 0).set(BlockRole.MOSS, 6, -3, 0, 6, -2, 0);
        for (int x : new int[]{2, 6, 10}) {
            h.set(BlockRole.BARS, BlockShape.THIN_X, x, -2, 0);
        }
        h.door("lamp hall", 13, 0, 0);
        h.put(FixtureKind.LECTERN, 2, 0, -2, E).put(FixtureKind.STOOL, 1, 0, -2).row(FixtureKind.SHELF, 1, 0, -5, 3, -5, S).row(FixtureKind.SHELF, 1, 1, -5, 2, -5, S).put(FixtureKind.CANDLES, 3, 1, -5);
        table(h, 6, 9, 0, -3);
        h.row(FixtureKind.BENCH, 6, 0, -4, 9, -4, S).row(FixtureKind.BENCH, 7, 0, -2, 8, -2, N).put(FixtureKind.LANTERN, 6, 1, -3).put(FixtureKind.LANTERN, 7, 1, -3).put(FixtureKind.SOUL_LANTERN, 9, 1, -3);
        h.row(FixtureKind.BARREL, 12, 0, -5, 14, -5, S).put(FixtureKind.BARREL, 14, 1, -5).put(FixtureKind.MAP_TABLE, 14, 0, -3).put(FixtureKind.LANTERN, 14, 1, -3);
        lamps(h, 0, 4, -3, 11, -3);
        // The lantern on the roof
        int y = t.eave() + 2;
        h.set(BlockRole.TRIM, 5, y, -5, 10, y + 2, -1);
        for (int x : new int[]{5, 10}) {
            for (int z : new int[]{-5, -1}) {
                h.post(x, y + 3, y + 5, z);
            }
        }
        h.set(BlockRole.LAMP, 7, y + 3, -4, 8, y + 4, -2).set(BlockRole.GLASS, 6, y + 3, -5, 9, y + 5, -5).set(BlockRole.GLASS, 6, y + 3, -1, 9, y + 5, -1).set(BlockRole.GLASS, 5, y + 3, -4, 5, y + 5, -2).set(BlockRole.GLASS, 10, y + 3, -4, 10, y + 5, -2);
        h.set(BlockRole.STREAK, 5, y + 6, -5, 10, y + 6, -1);
        Roof.lay(h, Roof.HIP, BlockRole.COPPER, BlockRole.PATCH, 4, -6, 11, 0, y + 6, false, false, false);
    }

    private void surveyor(Craft at) {
        Craft h = at.under("surveyor");
        Townhouse t = new Townhouse("surveyor", 16, 7, new int[]{0, 1}, 1, false, false, true, Back.RAMPART, Roof.HIP, BlockRole.TILE, BlockRole.PLASTER).raise(h);
        t.roof(h, false);
        h.door("surveyor", 6, 0, 0);
        table(h, 8, 10, 0, -3);
        h.put(FixtureKind.CARPET, 8, 1, -3, S, 13).put(FixtureKind.CARPET, 9, 1, -3, S, 11).put(FixtureKind.CANDLES, 10, 1, -3).put(FixtureKind.MAP_TABLE, 9, 0, -5).put(FixtureKind.LECTERN, 7, 0, -5, S).put(FixtureKind.BENCH, 9, 0, -4, S);
        bed(h, 14, 0, -4, N, 3);
        h.put(FixtureKind.CRATE, 13, 0, -5, S).put(FixtureKind.CANDLES, 13, 1, -5).put(FixtureKind.CHEST_BOARDS, 14, 0, -1, W).put(FixtureKind.FLOWER_POT, 14, 1, -1);
        h.put(FixtureKind.FURNACE, 1, 0, -3, E).put(FixtureKind.WATER_CAULDRON, 1, 0, -4).row(FixtureKind.SHELF, 1, 0, -5, 3, -5, S).put(FixtureKind.POT, 1, 0, -1).row(FixtureKind.CARPET, 4, 0, -3, 6, -2, S, 11);
        lamps(h, 0, 4, -3, 11, -2);
        Roof.chimney(h, 1, -3, 8, 13, true);
    }

    // ---- Above the heads of everybody -----------------------------------------------------------------

    private void walks() {
        Craft over = c.under("walks");
        // From the merchant to the smith, over the street
        opening(over.at(8, TOP, 26, N), "street walk south");
        opening(over.at(7, TOP, 21, S), "street walk north");
        walk(over.move(7, TOP, 22), 4, 1, "street walk");
        // From the merchant to the inn, over the alley
        opening(over.at(15, TOP, 32, E), "alley walk west");
        opening(over.at(19, TOP, 31, W), "alley walk east");
        walk(over.at(16, TOP, 32, E), 3, 1, "alley walk");
        // From the smith to the herb woman, over the lower lane
        opening(over.at(7, TOP, 11, N), "lane walk south");
        opening(over.at(6, TOP, 8, S), "lane walk north");
        walk(over.move(6, TOP, 9), 2, 0, "lane walk");
        over.place("store loft", 8, TOP, 28, Layer.BRIDGE_DECK).place("store corner", 13, TOP, 31, Layer.BRIDGE_DECK).place("inn corridor", 21, TOP, 31, Layer.BRIDGE_DECK);
        over.place("smithy loft", 7, TOP, 19, Layer.BRIDGE_DECK).place("smithy loft back", 6, TOP, 14, Layer.BRIDGE_DECK);
        over.way(Layer.BRIDGE_DECK, 2, 3, false, "street walk", "store loft", "store corner", "alley walk", "inn corridor");
        over.way(Layer.BRIDGE_DECK, 2, 3, false, "street walk", "smithy loft", "smithy loft back", "lane walk");
    }

    /** Two blocks wide from z = 0 to the given length, between rails and under a roof of its own. */
    private static void walk(Craft w, int len, int middle, String name) {
        int end = len - 1;
        w.strip(-2, -2, 0, 3, 5, end);
        w.clear(-1, 0, 0, 2, 2, end);
        w.set(BlockRole.FLOOR, 0, -1, 0, 1, -1, end).beamZ(-1, -1, 0, end).beamZ(2, -1, 0, end);
        w.set(BlockRole.STREAK, BlockShape.SLAB_TOP, 0, -2, 0, 1, -2, 0).set(BlockRole.STREAK, BlockShape.SLAB_TOP, 0, -2, end, 1, -2, end);
        for (int x : new int[]{-1, 2}) {
            for (int z = 0; z <= end; z++) {
                if (z == 0 || z == end) {
                    w.post(x, 0, 2, z);
                } else {
                    w.put(FixtureKind.RAIL, x, 0, z, E);
                }
            }
            w.set(BlockRole.COPPER, BlockShape.stair(x < 0 ? 1 : -1, 0), x, 3, 0, x, 3, end);
        }
        w.set(BlockRole.STREAK, 0, 3, 0, 1, 3, end).set(BlockRole.RIDGE, BlockShape.SLAB_BOTTOM, 0, 4, 0, 1, 4, end);
        w.put(FixtureKind.HANGING_LANTERN, 0, 2, len / 2);
        w.place(name, middle, 0, len / 2, Layer.BRIDGE_DECK);
        // With the two thresholds it is a room like any other, and has to be lit as one
        w.ledger.rooms.add(new SurvivalAudit.Room(name, w.mapped(0, 0, -1, 1, 2, len)));
    }

    /** Two blocks wide through the wall of a house, with nothing left of the window that was there. */
    private static void opening(Craft wall, String name) {
        wall.strip(-1, 0, -1, 2, 2, 1);
        for (int x : new int[]{-1, 2}) {
            wall.post(x, 0, 2, 0);
        }
        wall.clear(0, 0, 0, 1, 2, 0).set(BlockRole.FLOOR, 0, -1, 0, 1, -1, 0);
        wall.d.door(name, 0, 0, 1, 0, 0, -1);
    }
}
