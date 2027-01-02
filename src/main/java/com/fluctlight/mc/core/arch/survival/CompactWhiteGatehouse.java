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
 * The gate of the white nation, for a place with a street and not for a canyon: thirty-two blocks wide, twenty-two deep,
 * and forty to the tip of its spire. A bell tower stands on one side of the way and a chapel over a stable on the other,
 * and nothing on the left is found again on the right.
 *
 * The front looks south; (0, 0, 0) is the middle of the way through, below the foremost wall. The land behind is north.
 */
public final class CompactWhiteGatehouse {
    public static final String NAME = "CompactWhiteGatehouse";
    /** From the walls that run out into the land on both sides to the steps in front and in the back. */
    public static final Box BOUNDS = new Box(-27, -6, -23, 31, 42, 4);
    /** The ground under the gate itself. */
    static final Box LOT = new Box(-15, -6, -22, 19, 42, 4);
    /** How high a rider with a lance may be. */
    static final int HEADROOM = 7;
    private static final int UP = 6;
    private static final int TOP = 12;
    private static final int BELFRY = 18;
    private static final int BACK = -19;
    private static final Side N = Side.NORTH;
    private static final Side E = Side.EAST;
    private static final Side S = Side.SOUTH;
    private static final Side W = Side.WEST;

    private CompactWhiteGatehouse() {
    }

    public static Works draw() {
        Works.Ledger ledger = new Works.Ledger();
        Draft d = new Draft(ArchStyle.CANDELIS);
        raise(new Craft(d, VillageCloth.of(5, 0), ledger));
        d.entry(0, 0, 3).entry(0, 0, -22);
        ArchBlueprint plan = d.finish(NAME, BOUNDS, Site.flat(0), S, new int[]{-14, 18, 0, 26}, new ArchBlueprint.Approach(0.5, 1.62, 60.5, 0.5, 0.0));
        return Works.of(plan, LOT, 0.0, ledger);
    }

    static void raise(Craft at) {
        Craft c = at.in(ArchStyle.CANDELIS);
        ground(c);
        tower(c);
        wing(c);
        middle(c);
        stairs(c);
        yard(c);
        Stonework.wing(c.move(19, 0, -5), 12, 12, 3);
        Stonework.wing(c.at(-16, 0, -7, N), 12, 10, 3);
        readyRoom(c.under("ready room"));
        armory(c.under("lance loft"));
        lookout(c.under("lookout"));
        belfry(c.under("belfry"));
        gallery(c.under("gallery"));
        stable(c.under("stable"));
        chapel(c.under("chapel"));
        ways(c);
    }

    private static void ground(Craft c) {
        c.paint(-14, -1, -22, 17, -1, 3, (x, y, z) -> Math.abs(x) > 4 ? Math.abs(x) == 5 ? BlockRole.CURB : BlockRole.WALKWAY : Math.abs(x) == 2 ? BlockRole.RUT : BlockRole.ROAD);
    }

    // ---- The tower ------------------------------------------------------------------------------------

    /** Ten blocks square, x from -14 to -5 and z from -9 to 0. */
    private static void tower(Craft c) {
        int from = 0;
        int to = BELFRY - 1;
        c.set(BlockRole.ASHLAR, -14, -3, -9, -5, to, 0);
        Stonework.wall(c.move(-14, 0, 0), 10, from, to, 0, 9);
        Stonework.wall(c.at(-14, 0, -9, W), 10, from, to, 0, 9);
        Stonework.wall(c.at(-5, 0, -9, N), 10, from, to, 0, 9);
        Stonework.wall(c.at(-5, 0, 0, E), 10, from, to);
        // The side of the road has to do without piers, and the west without a pier where the wall goes on
        for (int y : new int[]{2, 8}) {
            Stonework.lancet(c.at(-14, 0, -9, W), 4, y, 3, 0, false);
        }
        Stonework.lancet(c.move(-14, 0, 0), 2, 2, 3, 0, false);
        Stonework.lancet(c.move(-14, 0, 0), 7, 2, 3, 0, false);
        Stonework.banner(c.move(-14, 0, 0), 4, 1, 16, 10, false);
        Stonework.lancet(c.at(-14, 0, -9, W), 4, 13, 4, 0, false);
        Stonework.lancet(c.at(-5, 0, -9, N), 5, 8, 3, 0, false);
        Stonework.lancet(c.at(-5, 0, -9, N), 5, 13, 4, 0, false);
        // Where the bell hangs the walls are nothing but arches
        int y = BELFRY;
        c.set(BlockRole.BELT, -15, y - 1, -10, -4, y - 1, 1).set(BlockRole.TRIM, BlockShape.EAVE_NORTH, -15, y - 2, 1, -4, y - 2, 1);
        c.set(BlockRole.TRIM, BlockShape.EAVE_SOUTH, -15, y - 2, -10, -4, y - 2, -10).set(BlockRole.TRIM, BlockShape.EAVE_EAST, -15, y - 2, -9, -15, y - 2, 0);
        c.set(BlockRole.ASHLAR, -14, y, -9, -5, y + 6, 0);
        for (Side side : Side.values()) {
            Craft f = switch (side) {
                case SOUTH -> c.move(-14, y, 0);
                case NORTH -> c.at(-5, y, -9, N);
                case WEST -> c.at(-14, y, -9, W);
                case EAST -> c.at(-5, y, 0, E);
            };
            f.set(BlockRole.TRIM, 0, 0, 0, 1, 6, 0).set(BlockRole.TRIM, 8, 0, 0, 9, 6, 0).set(BlockRole.TRIM, 4, 0, 0, 5, 6, 0);
            for (int x : new int[]{2, 6}) {
                f.clear(x, 0, 0, x + 1, 4, 0).set(BlockRole.TRIM, BlockShape.EAVE_WEST, x, 4, 0).set(BlockRole.TRIM, BlockShape.EAVE_EAST, x + 1, 4, 0);
                f.set(BlockRole.PARAPET, x, 0, 0, x + 1, 0, 0).set(BlockRole.BARS, BlockShape.THIN_X, x, 1, 0, x + 1, 1, 0);
            }
            f.set(BlockRole.ACCENT, 4, 5, 0, 5, 5, 0);
            f.set(BlockRole.BELT, BlockShape.EAVE_NORTH, -1, 6, 1, 10, 6, 1);
        }
        int[] steep = {0, 2, 5, 9, 12, 14};
        int top = Roof.lay(c, (w, e, n, s) -> steep[Math.min(5, Math.min(Math.min(w, e), Math.min(n, s)))], BlockRole.ROOF, BlockRole.ASHLAR, BlockRole.TRIM, -15, -10, -4, 1, y + 7, false, false, true);
        c.set(BlockRole.ROD, BlockShape.AXIS_Y, -9, top + 1, -4);
        for (int x : new int[]{-15, -4}) {
            for (int z : new int[]{-10, 1}) {
                c.set(BlockRole.TRIM, x, y + 6, z, x, y + 9, z).set(BlockRole.ACCENT, x, y + 10, z);
            }
        }
        // A small gable with a lamp in it on every side of the spire
        for (Side side : Side.values()) {
            Craft f = switch (side) {
                case SOUTH -> c.move(-10, y + 7, 0);
                case NORTH -> c.at(-9, y + 7, -9, N);
                case WEST -> c.at(-14, y + 7, -5, W);
                case EAST -> c.at(-5, y + 7, -4, E);
            };
            f.set(BlockRole.TRIM, -1, 0, -2, 2, 3, 0).set(BlockRole.GLASS, 0, 1, 0, 1, 2, 0).set(BlockRole.LAMP, 0, 1, -1, 1, 2, -1);
            f.set(BlockRole.ROOF, BlockShape.STAIR_EAST, -1, 4, -3, -1, 4, 0).set(BlockRole.ROOF, BlockShape.STAIR_WEST, 2, 4, -3, 2, 4, 0).set(BlockRole.ROOF, 0, 4, -3, 1, 4, 0).set(BlockRole.ROOF, BlockShape.SLAB_BOTTOM, 0, 5, -3, 1, 5, 0);
        }
        c.house("bell tower", -14, -9, -5, 0, top, true);
    }

    // ---- The chapel over the stable -------------------------------------------------------------------

    /** x from 5 to 17 and z from -19 to -1. The small arch for people on foot goes through under it. */
    private static void wing(Craft c) {
        int eave = 16;
        c.set(BlockRole.ASHLAR, 5, -3, BACK, 17, eave - 1, -1);
        Craft front = c.move(5, 0, -1);
        Stonework.wall(front, 13, 0, eave - 1, 3, 12);
        Stonework.wall(c.at(17, 0, -1, E), 19, 0, eave - 1, 0, 6, 12, 18);
        Stonework.wall(c.at(17, 0, BACK, N), 13, 0, eave - 1);
        Stonework.wall(c.at(5, 0, BACK, W), 19, 0, eave - 1);
        int top = Roof.lay(c, (w, e, n, s) -> Math.min(9, Math.min(w, e) * 3 / 2), BlockRole.ROOF, BlockRole.ASHLAR, BlockRole.TRIM, 4, BACK - 1, 18, 0, eave, false, false, true);
        c.house("chapel", 5, BACK, 17, -1, top, true);
        // Three windows over the road, and a wheel above them
        Stonework.lancet(front, 7, 7, 7, 1, false);
        Stonework.lancet(front, 3, 8, 5, 0, false);
        Stonework.lancet(front, 11, 8, 5, 0, false);
        Stonework.rose(front, 6, 19, 1.5, true);
        Stonework.rose(c.at(17, 0, BACK, N), 6, 19, 1.5, true);
        for (int x : new int[]{3, 9, 15}) {
            Stonework.lancet(c.at(17, 0, -1, E), x, 7, 7, 1, false);
            Stonework.lancet(c.at(17, 0, -1, E), x, 2, 2, 0, false);
        }
        Craft rear = c.at(17, 0, BACK, N);
        Stonework.lancet(rear, 3, 9, 4, 0, false);
        Stonework.lancet(rear, 10, 9, 4, 0, false);
        Stonework.banner(rear, 6, 1, 15, 7, false);
        front.set(BlockRole.BARS, BlockShape.THIN_X, 7, 2, 0, 9, 3, 0);
        front.set(BlockRole.TRIM, BlockShape.EAVE_NORTH, 6, 1, 1, 10, 1, 1).set(BlockRole.TRIM, BlockShape.EAVE_NORTH, 6, 4, 1, 10, 4, 1);
        // A lantern on the ridge: whoever is out after dark finds home by it
        int y = top;
        c.set(BlockRole.TRIM, 9, y - 2, -11, 13, y, -7);
        c.set(BlockRole.GLASS, 9, y + 1, -11, 13, y + 2, -7).set(BlockRole.LAMP, 10, y + 1, -10, 12, y + 2, -8);
        for (int x : new int[]{9, 13}) {
            for (int z : new int[]{-11, -7}) {
                c.set(BlockRole.TRIM, x, y + 1, z, x, y + 2, z);
            }
        }
        Roof.lay(c, Roof.HIP, BlockRole.ROOF, BlockRole.TRIM, BlockRole.TRIM, 8, -12, 14, -6, y + 3, false, false, true);
        c.set(BlockRole.ACCENT, 11, y + 6, -9);
        c.set(BlockRole.ACCENT, 11, top, 0).set(BlockRole.ROD, BlockShape.AXIS_Y, 11, top + 1, 0);
    }

    // ---- Above the road -------------------------------------------------------------------------------

    private static void middle(Craft c) {
        int front = -3;
        int top = 17;
        c.set(BlockRole.ASHLAR, -5, -3, BACK, 5, top - 1, front);
        Craft f = c.move(-5, 0, front);
        Stonework.wall(f, 11, 0, top - 1);
        Craft rear = c.at(5, 0, BACK, N);
        Stonework.wall(rear, 11, 0, top - 1);
        // Behind the tower the side of it can be seen from the yard
        Craft side = c.at(-5, 0, BACK, W);
        Stonework.wall(side, 9, 0, top - 1, 1, 7);
        Stonework.lancet(side, 4, 13, 3, 0, false);
        Stonework.Curve curve = Stonework.round(4, 5, 10);
        Stonework.tunnel(c.move(0, 0, front), 0, 4, curve, 4, front - BACK + 2);
        Stonework.frame(c.move(0, 0, front), 0, 4, curve, 1, BlockRole.TRIM, BlockRole.ACCENT);
        Stonework.frame(c.at(0, 0, BACK, N), 0, 4, curve, 1, BlockRole.TRIM, BlockRole.ACCENT);
        // Ribs under the vault, and the gate itself, pulled up
        for (int z = front - 4; z > BACK + 1; z -= 4) {
            for (int dx = -4; dx <= 4; dx++) {
                c.set(BlockRole.TRIM, dx, curve.top(dx), z);
            }
            c.set(BlockRole.TRIM, -5, 0, z, -5, 5, z).set(BlockRole.TRIM, 5, 0, z, 5, 5, z);
        }
        for (int dx = -3; dx <= 3; dx++) {
            c.set(BlockRole.BARS, BlockShape.THIN_X, dx, 8, front - 2, dx, Math.max(8, curve.top(dx) - 1), front - 2);
        }
        for (int z : new int[]{-5, -13}) {
            Stonework.banner(c.at(-5, 0, z - 1, E), -1, 0, 5, 4, false);
        }
        for (int z : new int[]{-7, -11, -15}) {
            c.put(FixtureKind.WALL_TORCH, -4, 3, z, E).put(FixtureKind.WALL_TORCH, 4, 3, z, W);
        }
        // Lamps for whoever still stands outside
        for (int x : new int[]{-4, 4}) {
            c.set(BlockRole.TRIM, x, 0, 2, x, 2, 2).put(FixtureKind.LANTERN, x, 3, 2);
            c.set(BlockRole.TRIM, x, 0, -22, x, 2, -22).put(FixtureKind.LANTERN, x, 3, -22);
        }
        c.put(FixtureKind.WALL_TORCH, -12, 3, 1, S).put(FixtureKind.WALL_TORCH, 12, 5, 0, S);
        for (int z : new int[]{-8, -14}) {
            c.put(FixtureKind.CHAIN, 0, 9, z).put(FixtureKind.HANGING_LANTERN, 0, 8, z);
        }
        // For people on foot
        Stonework.Curve small = Stonework.round(1, 2, 4);
        for (int x : new int[]{6, 7}) {
            c.clear(x, 0, BACK - 1, x, 2, 2);
        }
        c.set(BlockRole.TRIM, 5, 0, 0, 5, 3, 0).set(BlockRole.TRIM, 8, 0, 0, 8, 3, 0).set(BlockRole.TRIM, 6, 3, 0, 7, 4, 0).set(BlockRole.ACCENT, 6, 4, 0, 7, 4, 0);
        c.set(BlockRole.TRIM, BlockShape.EAVE_WEST, 6, 2, -1).set(BlockRole.TRIM, BlockShape.EAVE_EAST, 7, 2, -1);
        for (int z : new int[]{-6, -12, -17}) {
            c.put(FixtureKind.WALL_TORCH, 6, 2, z, E);
        }
        // Glass and cloth over the arch
        Stonework.lancet(f, 5, 13, 3, 1, false);
        Stonework.lancet(rear, 7, 13, 3, 0, false);
        Stonework.lancet(rear, 9, 13, 3, 0, false);
        Stonework.banner(f, 1, 0, 15, 7, false);
        Stonework.banner(f, 9, 0, 15, 7, false);
        Stonework.battlement(f.move(1, 0, 0), 9, top);
        int roof = Roof.lay(c, Roof.MANSARD, BlockRole.ROOF, BlockRole.ASHLAR, BlockRole.TRIM, -4, BACK - 1, 4, front - 1, top, false, false, false);
        c.house("middle", -5, BACK, 4, front, roof, false);
    }

    /** Along the back, in the open: from the street to the chapel, and on above the arch to the gallery. */
    private static void stairs(Craft c) {
        int z = BACK - 2;
        c.steps(BlockRole.STEP, BlockRole.ASHLAR, 16, 0, z, -1, 0, UP, 2);
        c.set(BlockRole.ASHLAR, 9, 0, z, 10, UP - 2, z + 1).set(BlockRole.WALKWAY, 9, UP - 1, z, 10, UP - 1, z + 1);
        c.steps(BlockRole.STEP, null, 8, UP, z, -1, 0, UP, 2);
        c.set(BlockRole.ASHLAR, 8, 0, z, 8, UP - 1, z + 1);
        c.set(BlockRole.WALKWAY, 0, TOP - 1, z, 2, TOP - 1, z + 1).set(BlockRole.TRIM, BlockShape.EAVE_SOUTH, 0, TOP - 2, z + 1, 2, TOP - 2, z + 1);
        // Walls beside the steps instead of a rail, as masons build it
        for (int i = 0; i < UP; i++) {
            c.set(BlockRole.TRIM, BlockShape.EAVE_EAST, 8 - i, UP - 1 + i, z, 8 - i, UP - 1 + i, z + 1);
            c.set(BlockRole.ASHLAR, 16 - i, 0, z - 1, 16 - i, i, z - 1).set(BlockRole.PARAPET, 16 - i, i + 1, z - 1);
            c.set(BlockRole.PARAPET, 8 - i, UP + i, z - 1, 8 - i, UP + i + 1, z - 1);
        }
        c.set(BlockRole.ASHLAR, 9, 0, z - 1, 10, UP - 1, z - 1).set(BlockRole.PARAPET, 9, UP, z - 1, 10, UP, z - 1);
        c.set(BlockRole.RECESS, 9, 1, z - 1, 10, 3, z - 1).set(BlockRole.BARS, BlockShape.THIN_X, 9, 3, z - 1, 10, 3, z - 1);
        c.set(BlockRole.PARAPET, 0, TOP - 1, z - 1, 2, TOP, z - 1).set(BlockRole.PARAPET, -1, TOP - 1, z - 1, -1, TOP, z + 1);
        c.set(BlockRole.TRIM, 11, 0, z - 1, 11, UP + 1, z - 1).put(FixtureKind.LANTERN, 11, UP + 2, z - 1).put(FixtureKind.LANTERN, -1, TOP + 1, z - 1);
        c.set(BlockRole.TRIM, 17, 0, z - 1, 17, 2, z - 1).put(FixtureKind.LANTERN, 17, 3, z - 1).put(FixtureKind.FLOWER_POT, 9, UP + 1, z - 1);
        c.at(9, UP, BACK, N).door("chapel door", 0, 0, 0);
        c.at(1, TOP, BACK, N).door("gallery door", 0, 0, 0);
    }

    /** Where the knights hit what does not hit back. */
    private static void yard(Craft c) {
        c.set(BlockRole.EARTH, -13, -1, -18, -6, -1, -10);
        c.set(BlockRole.ASHLAR, -14, -3, BACK, -14, 1, -10).set(BlockRole.ASHLAR, -13, -3, BACK, -6, 1, BACK);
        c.set(BlockRole.PARAPET, BlockShape.SLAB_BOTTOM, -14, 2, BACK, -14, 2, -10).set(BlockRole.PARAPET, BlockShape.SLAB_BOTTOM, -13, 2, BACK, -6, 2, BACK);
        for (int x : new int[]{-14, -10, -7}) {
            c.set(BlockRole.TRIM, x, 0, BACK, x, 2, BACK).put(FixtureKind.LANTERN, x, 3, BACK);
        }
        c.set(BlockRole.TRIM, -14, 0, -14, -14, 2, -14).put(FixtureKind.LANTERN, -14, 3, -14);
        c.clear(-9, 0, BACK, -8, 2, BACK).set(BlockRole.EARTH, -9, -1, BACK, -8, -1, BACK);
        for (int x : new int[]{-12, -7}) {
            c.put(FixtureKind.FENCE, x, 0, -13).put(FixtureKind.HAY, x, 1, -13).put(FixtureKind.PUMPKIN_HEAD, x, 2, -13, N);
        }
        c.put(FixtureKind.TARGET, -13, 0, -17).put(FixtureKind.TARGET, -13, 1, -17).put(FixtureKind.HAY, -13, 0, -16).put(FixtureKind.HAY, -13, 0, -18);
        c.put(FixtureKind.BARREL, -6, 0, -17).put(FixtureKind.BENCH, -6, 0, -15, W).put(FixtureKind.LANCE, -7, 0, -10, N).put(FixtureKind.LANCE, -6, 0, -10, N).put(FixtureKind.WATER_CAULDRON, -13, 0, -11);
    }

    // ---- Inside ---------------------------------------------------------------------------------------

    private static void lamps(Craft h, int y, int... xz) {
        for (int i = 0; i < xz.length; i += 2) {
            h.put(FixtureKind.HANGING_LANTERN, xz[i], y, xz[i + 1]);
        }
    }

    /** Stone outside, and boards wherever somebody has bare feet. */
    private static Craft wood(Craft h) {
        return h.in(ArchStyle.FRONTIER);
    }

    private static void readyRoom(Craft h) {
        h.room("ready room", BlockRole.FLOOR, -13, 0, -8, -6, 4, -1);
        h.at(-9, 0, -9, N).door("ready room", 0, 0, 0);
        flight(h, 0, true);
        h.row(FixtureKind.LANCE, -6, 0, -6, -6, -3, W).row(FixtureKind.PLATE, -6, 2, -6, -6, -3, W);
        h.row(FixtureKind.TABLE, -10, 0, -4, -9, -4, S).row(FixtureKind.BENCH, -10, 0, -5, -9, -5, S).put(FixtureKind.CANDLES, -9, 1, -4).put(FixtureKind.CAKE, -10, 1, -4);
        h.put(FixtureKind.SMITHING_TABLE, -7, 0, -1).put(FixtureKind.GRINDSTONE, -8, 0, -1, N).put(FixtureKind.BARREL, -6, 0, -1).put(FixtureKind.CHEST_BOARDS, -6, 0, -8, W).put(FixtureKind.PUMPKIN_HEAD, -6, 1, -8, W);
        lamps(h, 4, -9, -3, -9, -7);
    }

    /** A flight of six along the west wall, or back along the east one. */
    private static void flight(Craft h, int y, boolean west) {
        int x = west ? -13 : -6;
        if (west) {
            h.steps(BlockRole.STEP, null, x, y, -2, 0, -1, UP, 1);
        } else {
            h.steps(BlockRole.STEP, null, x, y, -7, 0, 1, UP, 1);
        }
        int beside = west ? -12 : -7;
        h.row(FixtureKind.RAIL, beside, y + UP, west ? -7 : -5, beside, west ? -4 : -2, E);
        h.place("foot " + y, x, y, west ? -1 : -8, Layer.INTERIOR_STAIR).place("head " + y, x, y + UP, west ? -8 : -1, Layer.INTERIOR_STAIR).way(Layer.INTERIOR_STAIR, 1, 2, false, "foot " + y, "head " + y);
    }

    private static void armory(Craft h) {
        wood(h).room("lance loft", BlockRole.FLOOR, -13, UP, -8, -6, UP + 4, -1);
        reopen(h, 0, true);
        flight(h, UP, false);
        h.row(FixtureKind.BUNK, -10, UP, -2, -10, -2, W, 11).put(FixtureKind.CRATE, -9, UP, -1, N).put(FixtureKind.CANDLES, -9, UP + 1, -1);
        h.row(FixtureKind.SHELF, -10, UP, -8, -9, -8, S).put(FixtureKind.MAP_TABLE, -8, UP, -8).put(FixtureKind.LANCE, -11, UP, -1, N).put(FixtureKind.LANCE, -12, UP, -1, N);
        h.row(FixtureKind.CARPET, -10, UP, -5, -9, -4, S, 11).put(FixtureKind.PLATE, -10, UP + 2, -8, S);
        lamps(h, UP + 4, -9, -6, -9, -3);
    }

    /** The steps of the floor below come up through the floor that has just been laid. */
    private static void reopen(Craft h, int y, boolean west) {
        int x = west ? -13 : -6;
        for (int i = 2; i < UP; i++) {
            int z = west ? -2 - i : -7 + i;
            h.clear(x, y + UP - 1, z, x, y + UP + 1, z);
        }
        h.set(BlockRole.STEP, west ? BlockShape.STAIR_NORTH : BlockShape.STAIR_SOUTH, x, y + UP - 1, west ? -7 : -2);
    }

    private static void lookout(Craft h) {
        wood(h).room("lookout", BlockRole.FLOOR, -13, TOP, -8, -6, TOP + 4, -1);
        reopen(h, UP, false);
        flight(h, TOP, true);
        h.put(FixtureKind.LECTERN, -10, TOP, -1, N).row(FixtureKind.BENCH, -10, TOP, -3, -9, -3, S).put(FixtureKind.BARREL, -8, TOP, -1).put(FixtureKind.CANDLES, -8, TOP + 1, -1);
        h.row(FixtureKind.SHELF, -11, TOP, -8, -10, -8, S).put(FixtureKind.CRATE, -6, TOP, -8, W).row(FixtureKind.CARPET, -10, TOP, -6, -9, -5, S, 4);
        lamps(h, TOP + 4, -9, -6, -9, -3);
    }

    /** The bell is as tall as a man, of gilded stone, and no village will ever gather below it. */
    private static void belfry(Craft h) {
        h.room("belfry", BlockRole.FLOOR, -13, BELFRY, -8, -6, BELFRY + 5, -1);
        reopen(h, TOP, true);
        h.set(BlockRole.BEAM, BlockShape.AXIS_X, -13, BELFRY + 5, -5, -6, BELFRY + 5, -4);
        h.set(BlockRole.ACCENT, -10, BELFRY + 2, -5, -9, BELFRY + 3, -4).set(BlockRole.CHAIN, -10, BELFRY + 4, -5, -9, BELFRY + 4, -4);
        for (int[] d : new int[][]{{0, -1}, {0, 1}}) {
            h.set(BlockRole.ACCENT, BlockShape.eave(d[0], -d[1]), -10, BELFRY + 2, d[1] < 0 ? -6 : -3, -9, BELFRY + 2, d[1] < 0 ? -6 : -3);
        }
        h.row(FixtureKind.BARREL, -6, BELFRY, -8, -6, -7, S).put(FixtureKind.LANTERN, -6, BELFRY + 1, -8).put(FixtureKind.STOOL, -7, BELFRY, -1).put(FixtureKind.LANTERN, -13, BELFRY, -1).put(FixtureKind.CRATE, -6, BELFRY, -1, W).put(FixtureKind.POT, -8, BELFRY, -8);
    }

    private static void gallery(Craft h) {
        wood(h).room("gallery", BlockRole.FLOOR, -4, TOP, BACK + 1, 4, TOP + 4, -4).set(BlockRole.STREAK, -4, TOP + 5, BACK + 1, 4, TOP + 5, -4);
        for (int z = BACK + 3; z < -4; z += 4) {
            h.beamX(-4, 4, TOP + 4, z).set(BlockRole.BEAM, BlockShape.EAVE_WEST, -4, TOP + 3, z).set(BlockRole.BEAM, BlockShape.EAVE_EAST, 4, TOP + 3, z);
        }
        h.at(-5, TOP, -6, W).gap("tower", 0, 0, 0, 0, 2);
        h.clear(-5, TOP, -6, -5, TOP + 1, -6);
        h.row(FixtureKind.TABLE, -1, TOP, -13, -1, -9, S).row(FixtureKind.BENCH, -2, TOP, -13, -2, -9, E).row(FixtureKind.BENCH, 0, TOP, -13, 0, -9, W);
        h.put(FixtureKind.CANDLES, -1, TOP + 1, -12).put(FixtureKind.CAKE, -1, TOP + 1, -11).put(FixtureKind.CANDLES, -1, TOP + 1, -10).put(FixtureKind.POT, -1, TOP + 1, -9);
        h.row(FixtureKind.SHELF, 4, TOP, -12, 4, -10, W).put(FixtureKind.FURNACE, 4, TOP, -8, W).put(FixtureKind.WATER_CAULDRON, 4, TOP, -7).row(FixtureKind.BARREL, 4, TOP, -15, 4, -14, S);
        h.row(FixtureKind.PLATE, -4, TOP + 2, -12, -4, -10, E).row(FixtureKind.LANCE, -4, TOP, -15, -4, -14, E).row(FixtureKind.CARPET, -1, TOP, -7, 1, -5, S, 11);
        h.put(FixtureKind.MAP_TABLE, -4, TOP, -4).put(FixtureKind.BENCH, 0, TOP, -4, N).put(FixtureKind.BENCH, 1, TOP, -4, N).put(FixtureKind.CHEST_BOARDS, -4, TOP, BACK + 1, E);
        lamps(h, TOP + 3, -1, -16, -1, -8, 2, -12);
    }

    /** Two horses, and everything that two horses need. */
    private static void stable(Craft h) {
        h.room("stable", BlockRole.EARTH, 9, 0, BACK + 1, 16, 4, -2);
        h.paint(9, -1, BACK + 1, 11, -1, -2, (x, y, z) -> BlockRole.ROAD);
        for (int z = -16; z < -2; z += 4) {
            h.beamX(9, 16, 4, z);
        }
        // From the road across the path of those who walk
        h.clear(5, 0, -10, 5, 2, -8).strip(6, 0, -10, 7, 2, -8);
        h.at(8, 0, -10, W).gap("stable", 0, 2, 0, 0, 3);
        for (int z : new int[]{-13, -7}) {
            h.row(FixtureKind.FENCE, 12, 0, z, 16, z, E).put(FixtureKind.FENCE, 12, 1, z);
        }
        h.row(FixtureKind.FENCE, 12, 0, BACK + 1, 12, -16, N).put(FixtureKind.GATE, 12, 0, -15, W).put(FixtureKind.FENCE, 12, 0, -14);
        h.row(FixtureKind.FENCE, 12, 0, -6, 12, -5, N).put(FixtureKind.GATE, 12, 0, -4, W).row(FixtureKind.FENCE, 12, 0, -3, 12, -2, N);
        h.put(FixtureKind.WARHORSE, 14, 0, -4, W).put(FixtureKind.WARHORSE, 14, 0, -16, W);
        h.put(FixtureKind.HAY, 16, 0, -2).put(FixtureKind.WATER_CAULDRON, 16, 0, -6).put(FixtureKind.HAY, 16, 0, -18).put(FixtureKind.WATER_CAULDRON, 16, 0, -14);
        // What is kept between the two
        h.row(FixtureKind.HAY, 16, 0, -12, 16, -10, S).row(FixtureKind.HAY, 16, 1, -12, 16, -11, S).put(FixtureKind.BARREL, 16, 0, -8).put(FixtureKind.WORKBENCH, 14, 0, -12).put(FixtureKind.CHEST_BOARDS, 15, 0, -12, S);
        h.put(FixtureKind.HOOK, 16, 2, -9, W).put(FixtureKind.HOOK, 16, 2, -8, W).put(FixtureKind.STOOL, 14, 0, -8).put(FixtureKind.COMPOSTER, 9, 0, BACK + 1).row(FixtureKind.LANCE, 9, 0, -4, 9, -3, E);
        lamps(h, 3, 11, -4, 11, -12, 13, -8, 11, -16);
    }

    /** One lamp for everybody who has not come back. Lamps are all there is to see in it, and the blue light from outside. */
    private static void chapel(Craft h) {
        h.room("vestry", BlockRole.FLOOR, 6, UP, BACK + 1, 16, UP + 4, -15);
        h.room("chapel", BlockRole.FLOOR, 6, UP, -13, 16, UP + 8, -2);
        h.at(10, UP, -14, S).clear(0, 0, 0, 2, 2, 0).set(BlockRole.TRIM, -1, 0, 0, -1, 3, 0).set(BlockRole.TRIM, 3, 0, 0, 3, 3, 0).set(BlockRole.TRIM, 0, 3, 0, 2, 3, 0).set(BlockRole.FLOOR, 0, -1, 0, 2, -1, 0);
        h.put(FixtureKind.CHEST_BOARDS, 16, UP, -18, W).row(FixtureKind.SHELF, 16, UP, -17, 16, -16, W).put(FixtureKind.LECTERN, 14, UP, -18, S).row(FixtureKind.CANDLES, 16, UP + 1, -17, 16, -16, S).put(FixtureKind.BARREL, 6, UP, -18).put(FixtureKind.BENCH, 6, UP, -16, E);
        lamps(h, UP + 4, 9, -16, 14, -16);
        for (int x : new int[]{1, 9}) {
            Stonework.banner(h.move(6, UP, -14), x, 0, 7, 5, false);
        }
        // Ribs of the roof
        for (int z : new int[]{-11, -5}) {
            h.set(BlockRole.TRIM, 6, UP, z, 6, UP + 8, z).set(BlockRole.TRIM, 16, UP, z, 16, UP + 8, z).set(BlockRole.TRIM, 6, UP + 8, z, 16, UP + 8, z);
            h.set(BlockRole.TRIM, BlockShape.EAVE_WEST, 7, UP + 7, z).set(BlockRole.TRIM, BlockShape.EAVE_EAST, 15, UP + 7, z);
        }
        h.paint(10, UP - 1, -14, 12, UP - 1, -4, (x, y, z) -> x == 11 ? BlockRole.RUT : BlockRole.WALKWAY);
        // Where the lamps stand
        h.set(BlockRole.TRIM, 9, UP, -2, 13, UP, -2).set(BlockRole.ACCENT, 11, UP, -2).set(BlockRole.TRIM, BlockShape.stair(0, 1), 9, UP, -3, 13, UP, -3);
        h.row(FixtureKind.CANDLES, 9, UP + 1, -2, 10, -2, S).row(FixtureKind.CANDLES, 12, UP + 1, -2, 13, -2, S).put(FixtureKind.LANTERN, 11, UP + 1, -2);
        for (int z : new int[]{-12, -9, -7}) {
            h.row(FixtureKind.BENCH, 8, UP, z, 9, z, N).row(FixtureKind.BENCH, 13, UP, z, 14, z, N);
        }
        h.put(FixtureKind.CANDLES, 7, UP, -3).put(FixtureKind.CANDLES, 15, UP, -3).put(FixtureKind.TULIP_POT, 7, UP, -2).put(FixtureKind.TULIP_POT, 15, UP, -2);
        for (int z : new int[]{-13, -8}) {
            h.put(FixtureKind.WALL_TORCH, 6, UP + 2, z, E).put(FixtureKind.WALL_TORCH, 16, UP + 2, z, W);
        }
        for (int z : new int[]{-9, -5}) {
            h.hang(11, UP + (z == -5 ? 7 : 8), z, 2);
        }
    }

    private static void ways(Craft c) {
        c.place("field", 0, 0, 2, Layer.ROAD).place("town side", 0, 0, -22, Layer.ROAD);
        c.way(Layer.ROAD, 7, HEADROOM, true, "field", "town side");
        c.d.lane("gate", -3, -23, 4, 4, 0, HEADROOM);
    }
}
