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
 * Forty blocks of stone between two nations, on two vaults, and a market where it is widest. Eight blocks below the
 * road a path runs along the water on either bank; a flight of steps inside each abutment leads down to it, so that
 * nobody has to walk around.
 *
 * The road runs from west to east, and (0, 0, 0) is its middle. West of it the railings are of the white nation's stone,
 * east of it of the black one's. The water lies between the two paths and comes from nowhere: where there is no river,
 * the bridge brings a pool of its own.
 */
public final class TwoTierStoneBridge {
    public static final String NAME = "TwoTierStoneBridge";
    /** Half the length of the bridge, and half of the gap between the two quays. */
    public static final int HALF = 20;
    static final int QUAY = 16;
    /** As far up and down the river as anything is built. */
    static final int REACH = 27;
    public static final Box BOUNDS = new Box(-HALF, -16, -REACH, HALF + 1, 12, REACH + 1);
    /** Feet on the path by the water. */
    static final int PATH = -8;
    static final int HEADROOM = 7;
    private static final int WATER = PATH - 2;
    private static final int BED = WATER - 3;
    private static final int LEVEL = 18;
    private static final int NEAR = -9;
    private static final int FAR = 8;
    private static final int WIDEST = 7;
    private static final Side N = Side.NORTH;
    private static final Side E = Side.EAST;
    private static final Side S = Side.SOUTH;
    private static final Side W = Side.WEST;

    private TwoTierStoneBridge() {
    }

    public static Works draw() {
        return draw(VillageCloth.of(5, 0));
    }

    public static Works draw(VillageCloth cloth) {
        Works.Ledger ledger = new Works.Ledger();
        Draft d = new Draft(ArchStyle.FRONTIER);
        raise(new Craft(d, cloth, ledger));
        d.entry(-HALF, 0, 0).entry(HALF, 0, 0);
        ArchBlueprint plan = d.finish(NAME, BOUNDS, Site.flat(0), S, new int[]{-HALF, HALF, -14, 2}, new ArchBlueprint.Approach(0.5, 1.62, 80.5, 0.5, 0.0));
        return Works.of(plan, BOUNDS, 0.0, ledger);
    }

    static void raise(Craft at) {
        Craft c = at.in(ArchStyle.FRONTIER);
        river(c);
        quays(c);
        vaults(c);
        deck(c);
        railings(c);
        market(c);
        poles(c);
        descent(c.move(17, 0, 11), c.ledger, "east steps");
        descent(c.at(-17, 0, -11, N), c.ledger, "west steps");
        banks(c);
        dock(c);
        ways(c);
    }

    private static ArchStyle nation(int x) {
        return x < 0 ? ArchStyle.CANDELIS : ArchStyle.ORDVARG;
    }

    // ---- The river ------------------------------------------------------------------------------------

    /** Top block of the land between the quays, so far up or down the river. */
    private static int ramp(int z) {
        return PATH - 1 + Math.max(0, Math.max(z, -z) - LEVEL);
    }

    private static void river(Craft c) {
        for (int z = -REACH; z <= REACH; z++) {
            int top = Math.min(-1, ramp(z));
            c.clear(1 - QUAY, top + 1, z, QUAY - 1, 0, z);
            if (Math.abs(z) < LEVEL) {
                c.set(BlockRole.BED, -10, BED - 1, z, 10, BED, z).set(BlockRole.WATER, -10, BED + 1, z, 10, WATER, z).clear(-10, WATER + 1, z, 10, WATER + 1, z);
                for (int side = -1; side <= 1; side += 2) {
                    c.set(BlockRole.BED, 11 * side, BED - 1, z, 15 * side, top - 1, z).set(BlockRole.PLINTH, 11 * side, BED, z, 11 * side, top, z);
                    c.paint(12 * side, top, z, 15 * side, top, z, (x, y, w) -> c.dice(x, y, w, 4) == 0 ? BlockRole.CURB : BlockRole.WALKWAY);
                    c.set(BlockRole.CURB, 11 * side, top, z);
                }
            } else {
                // At both ends the land comes up again in low steps, and the water stays where it is
                int lift = c.dice(0, z, 0, 2);
                c.set(BlockRole.BED, -15, BED - 1, z, 15, top - 1, z).set(BlockRole.TURF, -15, top, z, 15, top, z);
                for (int side = -1; side <= 1; side += 2) {
                    boolean flat = top == PATH - 1 || Math.abs(z) == REACH;
                    c.set(flat ? BlockRole.WALKWAY : BlockRole.STEP, flat ? BlockShape.FULL : BlockShape.stair(0, z > 0 ? 1 : -1), 12 * side, top, z, 14 * side, top, z);
                }
                if (top < -2) {
                    c.put(FixtureKind.TALL_GRASS, -6 + lift * 3, top + 1, z).put(FixtureKind.TALL_GRASS, 4 - lift * 2, top + 1, z).put(FixtureKind.FLOWER, 6 + lift, top + 1, z, S, 11).put(FixtureKind.FLOWER, -11 + lift, top + 1, z, S, 0);
                }
            }
        }
    }

    /** What holds the land back, with a pier every five blocks, and a walk on top of it. */
    private static void quays(Craft c) {
        for (int side = -1; side <= 1; side += 2) {
            Craft s = c.in(nation(side));
            s.set(BlockRole.ASHLAR, QUAY * side, BED - 1, -REACH, (QUAY + 1) * side, -2, REACH).set(BlockRole.PLINTH, QUAY * side, BED - 1, -REACH, QUAY * side, PATH, REACH);
            s.set(BlockRole.BELT, QUAY * side, -3, -REACH, QUAY * side, -3, REACH);
            s.set(BlockRole.ASHLAR, QUAY * side, -2, -REACH, HALF * side, -2, REACH);
            c.paint(QUAY * side, -1, -REACH, HALF * side, -1, REACH, (x, y, z) -> Math.abs(x) == QUAY ? BlockRole.CURB : Math.abs(z) <= 4 ? BlockRole.ROAD : c.dice(x, 0, z, 5) == 0 ? BlockRole.CURB : BlockRole.WALKWAY);
            for (int z = -24; z <= 24; z += 6) {
                if (z < NEAR - 1 || z > FAR + 1) {
                    int foot = Math.min(-4, ramp(z)) + 1;
                    s.set(BlockRole.TRIM, 15 * side, foot, z, 15 * side, -3, z).set(BlockRole.TRIM, BlockShape.stair(side, 0), 15 * side, -2, z);
                    if (Math.abs(z) < LEVEL) {
                        s.set(BlockRole.RECESS, QUAY * side, PATH + 1, z + 3, QUAY * side, PATH + 2, z + 3).put(FixtureKind.WALL_TORCH, 15 * side, PATH + 2, z + 2, side < 0 ? E : W);
                    }
                }
            }
            for (int z = -REACH; z <= REACH; z++) {
                if ((z < NEAR || z > FAR) && Math.abs(z) < REACH - 1) {
                    boolean post = Math.floorMod(z, 6) == 0;
                    s.set(BlockRole.PARAPET, post ? BlockShape.FULL : BlockShape.SLAB_BOTTOM, QUAY * side, 0, z);
                    if (post) {
                        s.put(FixtureKind.LANTERN, QUAY * side, 1, z);
                    }
                }
            }
        }
    }

    // ---- The bridge -----------------------------------------------------------------------------------

    private static void vaults(Craft c) {
        c.set(BlockRole.ASHLAR, -15, PATH - 1, NEAR, 15, -2, FAR).set(BlockRole.ASHLAR, -WIDEST, PATH - 1, NEAR - 3, WIDEST, -2, FAR + 3);
        Stonework.Curve curve = Stonework.round(6, 2, 5);
        for (int side = -1; side <= 1; side += 2) {
            for (int dx = -6; dx <= 6; dx++) {
                int x = side * 9 + dx;
                int top = PATH + curve.top(dx);
                c.clear(x, WATER + 1, NEAR - 3, x, top - 1, FAR + 3);
                if (Math.abs(x) > 10) {
                    c.paint(x, PATH - 1, NEAR - 3, x, PATH - 1, FAR + 3, (a, y, z) -> Math.abs(a) == 11 ? BlockRole.CURB : BlockRole.WALKWAY);
                }
                // Arch stones on both faces, and a rib in the middle
                int near = Math.abs(x) <= WIDEST ? NEAR - 3 : NEAR;
                int far = Math.abs(x) <= WIDEST ? FAR + 3 : FAR;
                for (int z : new int[]{near, far, -5, 0, 4}) {
                    c.in(nation(side)).set(BlockRole.TRIM, x, top, z);
                }
                c.in(nation(side)).set(BlockRole.BELT, x, -2, near, x, -2, near).set(BlockRole.BELT, x, -2, far, x, -2, far);
                // Above the thin crown of the vault the face is flush with what the deck rests on
                if (near == NEAR) {
                    c.set(BlockRole.TRIM, BlockShape.EAVE_SOUTH, x, -2, near - 1).set(BlockRole.TRIM, BlockShape.EAVE_NORTH, x, -2, far + 1);
                }
            }
            c.in(nation(side)).set(BlockRole.ACCENT, side * 9, PATH + 5, NEAR).set(BlockRole.ACCENT, side * 9, PATH + 5, FAR);
        }
        // The pier in the river, with an edge against the stream on both sides
        for (int i = 0; i < 4; i++) {
            int half = 2 - Math.max(0, i - 1);
            if (half >= 0) {
                c.set(BlockRole.PLINTH, -half, BED, NEAR - 3 - i, half, PATH + 1, NEAR - 3 - i).set(BlockRole.PLINTH, -half, BED, FAR + 3 + i, half, PATH + 1, FAR + 3 + i);
                c.set(BlockRole.TRIM, BlockShape.stair(0, 1), -half, PATH + 2, NEAR - 3 - i, half, PATH + 2, NEAR - 3 - i).set(BlockRole.TRIM, BlockShape.stair(0, -1), -half, PATH + 2, FAR + 3 + i, half, PATH + 2, FAR + 3 + i);
            }
        }
        c.set(BlockRole.PLINTH, -2, BED, NEAR - 3, 2, PATH - 1, FAR + 3);
        // Two carved shields where the vaults meet
        for (int z : new int[]{NEAR - 3, FAR + 3}) {
            c.in(ArchStyle.CANDELIS).set(BlockRole.CLOTH, -1, PATH + 4, z, -1, PATH + 5, z);
            c.in(ArchStyle.ORDVARG).set(BlockRole.CLOTH, 1, PATH + 4, z, 1, PATH + 5, z);
            c.set(BlockRole.ACCENT, 0, PATH + 4, z, 0, PATH + 5, z);
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int z : new int[]{-7, 2, 7}) {
                c.put(FixtureKind.CHAIN, 12 * side, PATH + 4, z).put(FixtureKind.HANGING_LANTERN, 12 * side, PATH + 3, z);
            }
        }
    }

    private static void deck(Craft c) {
        c.paint(-15, -1, NEAR, 15, -1, FAR, (x, y, z) -> z == NEAR || z == FAR ? BlockRole.CURB : Math.abs(z) <= 3 ? Math.abs(z) == 1 && c.dice(x, 1, z, 5) > 0 ? BlockRole.RUT : BlockRole.ROAD : BlockRole.WALKWAY);
        c.paint(-WIDEST, -1, NEAR - 3, WIDEST, -1, FAR + 3, (x, y, z) -> Math.abs(z) <= 3 ? null : z == NEAR - 3 || z == FAR + 3 ? BlockRole.CURB : (x + z & 3) == 0 ? BlockRole.CURB : BlockRole.WALKWAY);
        // Where one nation ends, and the other begins
        c.set(BlockRole.ACCENT, 0, -1, -3, 0, -1, -2).set(BlockRole.ACCENT, 0, -1, 2, 0, -1, 3);
        c.in(ArchStyle.CANDELIS).set(BlockRole.ROAD, 0, -1, -1, 0, -1, 1);
    }

    private static void railings(Craft c) {
        for (int x = -15; x <= 15; x++) {
            boolean wide = Math.abs(x) <= WIDEST;
            Craft s = c.in(nation(x));
            for (int z : new int[]{wide ? NEAR - 3 : NEAR, wide ? FAR + 3 : FAR}) {
                boolean post = Math.abs(x) % 4 == 3;
                s.set(BlockRole.PARAPET, x, 0, z);
                if (post) {
                    s.set(BlockRole.TRIM, x, 1, z).put(FixtureKind.LANTERN, x, 2, z);
                } else {
                    s.set(BlockRole.PARAPET, BlockShape.SLAB_BOTTOM, x, 1, z);
                }
                // A moulding below it, as seen from the water
                s.set(BlockRole.TRIM, z < 0 ? BlockShape.EAVE_SOUTH : BlockShape.EAVE_NORTH, x, -1, z + (z < 0 ? -1 : 1));
            }
            if (Math.abs(x) == WIDEST) {
                s.set(BlockRole.PARAPET, x, 0, NEAR - 3, x, 1, NEAR).set(BlockRole.PARAPET, x, 0, FAR, x, 1, FAR + 3);
            }
        }
    }

    /** Four stalls with their backs to the water. */
    private static void market(Craft c) {
        DenseTownBlock.stall(c.move(-4, 0, NEAR - 1), 0, 3);
        DenseTownBlock.stall(c.move(3, 0, NEAR - 1), 1, 3);
        DenseTownBlock.stall(c.at(4, 0, FAR + 1, N), 2, 3);
        DenseTownBlock.stall(c.at(-3, 0, FAR + 1, N), 3, 3);
        c.put(FixtureKind.BENCH, 0, 0, NEAR - 1, S).put(FixtureKind.BENCH, 0, 0, FAR + 1, N).put(FixtureKind.FLOWER_POT, -1, 0, NEAR - 1).put(FixtureKind.FLOWER_POT, 1, 0, FAR + 1);
        c.put(FixtureKind.BARREL, 6, 0, NEAR - 2).put(FixtureKind.BARREL, 6, 0, NEAR - 1).put(FixtureKind.CRATE, -6, 0, FAR + 2, N).put(FixtureKind.CRATE, -6, 1, FAR + 2, N).put(FixtureKind.HAY, 6, 0, FAR + 2).put(FixtureKind.BARREL, -6, 0, NEAR - 2);
        for (int x : new int[]{-14, 14}) {
            for (int z : new int[]{-4, 4}) {
                c.in(nation(x)).set(BlockRole.TRIM, x, 0, z, x, 1, z).put(FixtureKind.LANTERN, x, 2, z);
            }
        }
        // Green in boxes of stone where the bridge gets narrow
        for (int x : new int[]{-12, 12}) {
            for (int z : new int[]{NEAR + 2, FAR - 2}) {
                Craft s = c.in(nation(x));
                s.set(BlockRole.PARAPET, x - 1, 0, z, x + 1, 0, z);
                s.set(BlockRole.TURF, x, 0, z);
                s.put(FixtureKind.LEAVES, x, 1, z).put(FixtureKind.FLOWER_POT, x - 1, 1, z).put(FixtureKind.LANTERN, x + 1, 1, z);
            }
        }
    }

    /** Cloth of both nations, and lamps on lines between the poles. */
    private static void poles(Craft c) {
        for (int x : new int[]{-9, -5, 5, 9}) {
            Craft s = c.in(nation(x));
            for (int z : new int[]{-5, 5}) {
                s.set(BlockRole.TRIM, x, 0, z);
                if (Math.abs(x) == 5) {
                    for (int y = 1; y < 8; y++) {
                        s.put(FixtureKind.FENCE, x, y, z);
                    }
                    s.put(FixtureKind.LANTERN, x, 8, z);
                } else {
                    s.post(x, 1, 7, z).set(BlockRole.ACCENT, x, 8, z);
                    int out = z < 0 ? -1 : 1;
                    s.beamZ(x, 7, z + Math.min(out, 2 * out), z + Math.max(out, 2 * out));
                    for (int i = 1; i <= 2; i++) {
                        s.set(BlockRole.CLOTH, x, 3 + i % 2, z + i * out, x, 6, z + i * out);
                        s.set(x < 0 ? BlockRole.CLOTH_MARK : BlockRole.CLOTH_DEEP, x, 5, z + i * out).set(BlockRole.CLOTH_MARK, x, 3 + i % 2, z + i * out);
                    }
                }
            }
            if (Math.abs(x) == 5) {
                c.row(FixtureKind.ROPE, x, 7, -4, x, 4, E);
                for (int z : new int[]{-3, 0, 3}) {
                    c.put(FixtureKind.HANGING_LANTERN, x, 6, z, S);
                }
                c.put(FixtureKind.WOOL, x, 6, -4, E, c.cloth.dye()).put(FixtureKind.WOOL, x, 6, 4, E, c.cloth.dye());
            }
        }
    }

    // ---- Down to the water ----------------------------------------------------------------------------

    /**
     * Eight steps down, toward the north of this drawing, from the walk on the quay to a vaulted landing below the road,
     * and out to the path in the west. (0, 0, 0) is the uppermost step.
     */
    private static void descent(Craft s, Works.Ledger ledger, String name) {
        int steps = -PATH;
        s.set(BlockRole.ASHLAR, -1, PATH - 1, -steps - 3, 2, -2, 1);
        s.clear(0, -2, -4, 1, 2, 0);
        for (int i = 0; i < steps; i++) {
            int y = -1 - i;
            s.clear(0, y + 1, -i, 1, Math.min(2, y + 4), -i);
            s.set(BlockRole.STEP, BlockShape.STAIR_SOUTH, 0, y, -i, 1, y, -i);
        }
        // Above the place where heads are already below the road, the road goes on
        s.set(BlockRole.WALKWAY, 0, -1, -steps - 3, 1, -1, -6);
        s.clear(0, PATH, -steps - 2, 1, PATH + 2, -steps);
        s.set(BlockRole.WALKWAY, 0, PATH - 1, -steps - 2, 1, PATH - 1, -steps);
        // Toward the path the wall of the quay is two stones thick
        s.clear(-2, PATH, -steps - 1, -1, PATH + 2, -steps);
        s.set(BlockRole.WALKWAY, -2, PATH - 1, -steps - 1, -1, PATH - 1, -steps);
        s.set(BlockRole.LAMP, 2, PATH + 1, -steps - 1).put(FixtureKind.HANGING_LANTERN, 0, PATH + 2, -steps - 1).put(FixtureKind.BARREL, 1, PATH, -steps - 2);
        // A wall around the hole, open where the steps begin
        s.set(BlockRole.PARAPET, -1, 0, -6, -1, 0, 0).set(BlockRole.PARAPET, 2, 0, -6, 2, 0, 0).set(BlockRole.PARAPET, 0, 0, -6, 1, 0, -6);
        s.set(BlockRole.TRIM, -1, 0, 0, -1, 1, 0).set(BlockRole.TRIM, 2, 0, 0, 2, 1, 0).put(FixtureKind.LANTERN, -1, 2, 0).put(FixtureKind.LANTERN, 2, 2, 0);
        s.put(FixtureKind.WALL_TORCH, 0, -3, -5, E);
        s.place(name + " above", 0, 0, 1, Layer.ROAD).place(name + " below", 0, PATH, -steps, Layer.INTERIOR_STAIR).place(name + " path", -3, PATH, -steps, Layer.ROAD);
        s.way(Layer.INTERIOR_STAIR, 2, 2, false, name + " above", name + " below", name + " path");
        s.d.door(name, -3, PATH, -steps, -1, PATH, -steps);
    }

    /** Benches, nets and heaps along the two paths, and under the vaults a dry place for whoever has none. */
    private static void banks(Craft c) {
        c.put(FixtureKind.BENCH, 15, PATH, -14, W).put(FixtureKind.BENCH, 15, PATH, -15, W).put(FixtureKind.BARREL, 15, PATH, -4).put(FixtureKind.BARREL, 15, PATH, -3).put(FixtureKind.BARREL, 15, PATH + 1, -4);
        c.put(FixtureKind.CAMPFIRE, 14, PATH, -7).put(FixtureKind.STOOL, 15, PATH, -8).put(FixtureKind.STOOL, 14, PATH, -9).put(FixtureKind.CRATE, 15, PATH, -6, W);
        c.put(FixtureKind.BENCH, 15, PATH, 14, W).put(FixtureKind.POT, 15, PATH, 16).put(FixtureKind.FLOWER_POT, 15, PATH, 10).put(FixtureKind.LANTERN, 11, PATH, 16).put(FixtureKind.LANTERN, 11, PATH, -16);
        c.put(FixtureKind.BENCH, -15, PATH, -14, E).put(FixtureKind.LANTERN, -11, PATH, -16).put(FixtureKind.BARREL, -15, PATH, 5).put(FixtureKind.CRATE, -15, PATH, 6, E).put(FixtureKind.CRATE, -15, PATH + 1, 6, E).put(FixtureKind.HAY, -15, PATH, 4);
        // And above them, on the quays
        for (int side = -1; side <= 1; side += 2) {
            c.put(FixtureKind.BENCH, 17 * side, 0, 19 * side, side < 0 ? W : E).put(FixtureKind.BENCH, 17 * side, 0, -15 * side, side < 0 ? W : E);
            c.put(FixtureKind.FLOWER_POT, 17 * side, 0, 16 * side).put(FixtureKind.BARREL, 17 * side, 0, -19 * side);
            for (int z : new int[]{-23, 23}) {
                c.lamp(19 * side, 0, z, -side, 0);
            }
            c.put(FixtureKind.LANTERN, 14 * side, PATH + 7, -25);
            c.put(FixtureKind.LANTERN, 14 * side, PATH + 7, 25);
        }
        // Where the meadow goes down to the water
        for (int z : new int[]{-22, 22}) {
            c.set(BlockRole.TRIM, 0, ramp(z) + 1, z).put(FixtureKind.LANTERN, 0, ramp(z) + 2, z).put(FixtureKind.LANTERN, -8, ramp(z) + 1, z).put(FixtureKind.LANTERN, 8, ramp(z) + 1, z);
        }
    }

    /** Boards on posts, as far out as the water is deep enough for a barge. */
    private static void dock(Craft c) {
        int y = PATH - 1;
        c.set(BlockRole.FLOOR, -10, y, 12, -5, y, 16);
        for (int x : new int[]{-10, -8, -5}) {
            for (int z : new int[]{12, 16}) {
                c.post(x, BED + 1, y - 1, z);
            }
        }
        for (int z : new int[]{12, 16}) {
            c.post(-5, y, y + 2, z).put(FixtureKind.LANTERN, -5, y + 3, z);
        }
        c.put(FixtureKind.BARREL, -6, PATH, 16).put(FixtureKind.BARREL, -7, PATH, 16).put(FixtureKind.CRATE, -7, PATH + 1, 16, N).put(FixtureKind.COMPOSTER, -9, PATH, 16).put(FixtureKind.STOOL, -6, PATH, 12).put(FixtureKind.ROPE, -5, PATH, 13, E).put(FixtureKind.ROPE, -5, PATH, 15, E);
        // The barge: as long as a horse and a cart, and half full
        c.set(BlockRole.STREAK, -4, WATER, 13, -2, WATER, 17).set(BlockRole.RIDGE, -4, WATER, 13, -4, WATER, 17).set(BlockRole.RIDGE, -2, WATER, 13, -2, WATER, 17);
        c.set(BlockRole.RIDGE, BlockShape.STAIR_SOUTH, -4, y, 17, -2, y, 17);
        c.post(-3, y, y + 4, 14).set(BlockRole.BEAM, BlockShape.AXIS_Z, -3, y + 5, 13, -3, y + 5, 16);
        c.put(FixtureKind.HAY, -3, y, 16).put(FixtureKind.BARREL, -3, y, 15).put(FixtureKind.CRATE, -3, y, 13, S).put(FixtureKind.HANGING_LANTERN, -3, y + 4, 16);
    }

    private static void ways(Craft c) {
        c.place("west head", -HALF, 0, 0, Layer.ROAD).place("middle", 0, 0, 0, Layer.ROAD).place("east head", HALF, 0, 0, Layer.ROAD);
        c.way(Layer.ROAD, 7, HEADROOM, true, "west head", "middle", "east head");
        c.place("west quay", -20, 0, -9, Layer.ROAD).place("east quay", 19, 0, 17, Layer.ROAD);
        c.place("west path north", -13, PATH, -16, Layer.ROAD).place("west path south", -13, PATH, 17, Layer.ROAD).place("east path north", 13, PATH, -17, Layer.ROAD).place("east path south", 13, PATH, 17, Layer.ROAD).place("dock", -8, PATH, 14, Layer.ROAD);
        c.place("west path", -13, PATH, -3, Layer.ROAD).place("east path", 12, PATH, 3, Layer.ROAD);
        c.way(Layer.ROAD, 3, 2, false, "west path north", "west path", "west path south").way(Layer.ROAD, 3, 2, false, "east path north", "east path", "east path south");
        c.d.lane("bridge", -HALF, -3, HALF + 1, 4, 0, HEADROOM);
    }
}
