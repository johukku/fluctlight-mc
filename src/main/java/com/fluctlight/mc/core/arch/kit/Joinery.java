package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.ReliefSheet;
import com.fluctlight.mc.core.arch.RouteGraph;
import com.fluctlight.mc.core.arch.Solid;

/** What both nations build alike: stairs somebody can climb, passages somebody can go through, corners of 45 degrees. */
final class Joinery {
    /** From wall to wall: two flights of three and the wall between them. */
    static final int WELL = 7;
    private static final int FLIGHT = 3;
    private static final int LANDING = 3;

    private Joinery() {
    }

    /** From the nearest to the farthest wall of a stairwell. */
    static int wellLength(int run) {
        return run + 2 * LANDING;
    }

    /**
     * Stairs that turn back at every half storey, between x0 and x0 + 7. One always arrives at the near end, where z is
     * z0. The uppermost floor stays closed except above the last flight. Every level becomes a place called
     * {@code stair<level>}, and the places are joined.
     *
     * @param run    steps of a flight, at least four
     * @param levels heights of the floors one can leave the stairs at, at least six apart
     */
    static void stairwell(Draft d, int x0, int z0, int run, int... levels) {
        int length = wellLength(run);
        int low = levels[0];
        int top = levels[levels.length - 1];
        int tall = top - low + 2;
        int[] cells = new int[WELL * length * tall];
        java.util.Arrays.fill(cells, -1);
        int step = d.cell(BlockRole.STEP, BlockShape.FULL);
        int floor = d.cell(BlockRole.FLOOR, BlockShape.FULL);
        int wall = d.cell(BlockRole.ASHLAR, BlockShape.FULL);
        int lamp = d.cell(BlockRole.LAMP, BlockShape.FULL);
        int rail = d.cell(BlockRole.PARAPET, BlockShape.FULL);
        int up = d.cell(BlockRole.STEP, BlockShape.STAIR_SOUTH);
        int back = d.cell(BlockRole.STEP, BlockShape.STAIR_NORTH);
        Board b = new Board(cells, length, tall, low - 1);
        for (int y = low - 1; y < top; y++) {
            for (int s = LANDING; s < LANDING + run; s++) {
                b.set(FLIGHT, y, s, s == LANDING + run / 2 && Math.floorMod(y - low, 7) == 2 ? lamp : wall);
            }
        }
        b.landing(low - 1, 0, LANDING, floor);
        int y = low;
        for (int i = 1; i < levels.length; i++) {
            int rise = levels[i] - levels[i - 1];
            int flights = 2 * ((rise + 2 * run - 1) / (2 * run));
            for (int k = 0; k < flights; k++) {
                int steps = rise / flights + (k < rise % flights ? 1 : 0);
                if (steps < 3) {
                    throw new IllegalArgumentException("nobody can stand below flights of " + steps);
                }
                boolean out = k % 2 == 0;
                for (int j = 0; j < run; j++) {
                    int s = out ? LANDING + j : LANDING + run - 1 - j;
                    for (int t = 0; t < FLIGHT; t++) {
                        int x = out ? t : FLIGHT + 1 + t;
                        if (j < steps) {
                            b.set(x, y + j, s, out ? up : back);
                            if (j > 0) {
                                b.set(x, y + j - 1, s, step);
                            }
                        } else {
                            b.set(x, y + steps - 1, s, step);
                        }
                    }
                }
                y += steps;
                b.landing(y - 1, out ? LANDING + run : 0, out ? length : LANDING, floor);
            }
        }
        // One block more than the flight is long: whoever takes the first step needs room for the head
        for (int s = LANDING; s < LANDING + run + 1; s++) {
            b.set(FLIGHT, top, s, rail);
        }
        for (int t = FLIGHT + 1; t < WELL; t++) {
            b.set(t, top, LANDING + run + 1, rail);
        }
        d.carve(new Box(x0, low, z0, x0 + WELL, top - 1, z0 + length));
        d.carve(new Box(x0 + FLIGHT + 1, top - 1, z0 + LANDING, x0 + WELL, top + 3, z0 + LANDING + run + 1));
        d.carve(new Box(x0, top, z0, x0 + WELL, top + 3, z0 + LANDING));
        d.fit(new Box(x0, low - 1, z0, x0 + WELL, top + 1, z0 + length), (x, yy, z) -> b.get(x - x0, yy, z - z0));
        for (int i = 0; i < levels.length; i++) {
            d.place("stair" + levels[i], x0 + 1, levels[i], z0 + 1, RouteGraph.Layer.INTERIOR_STAIR);
            if (i > 0) {
                d.way("stair" + levels[i - 1], "stair" + levels[i], RouteGraph.Layer.INTERIOR_STAIR, FLIGHT, 2, false);
            }
        }
    }

    /** A box of cells that is drawn first and fitted as a whole. */
    private record Board(int[] cells, int length, int tall, int y0) {
        void set(int t, int y, int s, int cell) {
            cells[((t * length) + s) * tall + y - y0] = cell;
        }

        int get(int t, int y, int s) {
            return cells[((t * length) + s) * tall + y - y0];
        }

        void landing(int y, int from, int to, int cell) {
            for (int t = 0; t < WELL; t++) {
                for (int s = from; s < to; s++) {
                    set(t, y, s, cell);
                }
            }
        }
    }

    /** A passage along z under a round vault; the floor gets paved. */
    static void passage(Draft d, int x0, int x1, int y, int z0, int z1, int tall) {
        double half = (x1 - x0) / 2.0;
        double rise = Math.min(half, tall / 2.0);
        int top = y + tall;
        d.carve(new Box(x0, y, z0, x1, top, z1), Solid.vault(half, tall - rise, rise).at(x0 + half, y, 0));
        d.paint(new Box(x0, y - 1, z0, x1, y, z1), BlockRole.FLOOR);
    }

    /** Walls, floor and roof for a passage where it leaves one body and enters another. */
    static void lining(Draft d, int x0, int x1, int y, int z0, int z1, int tall) {
        d.mass(new Box(x0 - 1, y - 1, z0, x1 + 1, y + tall + 1, z1), Draft.Masonry.courses(0));
    }

    /** The same with corners cut off at 45 degrees. */
    static void adit(Draft d, int x0, int x1, int y, int z0, int z1, int tall) {
        double half = (x1 - x0) / 2.0;
        d.carve(new Box(x0, y, z0, x1, y + tall, z1), Solid.hexVault(half, tall - Math.max(1.0, half - 1.0), tall).at(x0 + half, y, 0));
        d.paint(new Box(x0, y - 1, z0, x1, y, z1), BlockRole.FLOOR);
    }

    /** A room with a pilaster every six blocks, so that no wall of it is bare. */
    static void room(Draft d, Box b) {
        d.carve(b, (x, y, z) -> {
            int ix = (int) Math.floor(x);
            int iz = (int) Math.floor(z);
            boolean sideX = ix == b.x0() || ix == b.x1() - 1;
            boolean sideZ = iz == b.z0() || iz == b.z1() - 1;
            boolean pillar = sideX && Math.floorMod(iz - b.z0(), 6) >= 5 || sideZ && Math.floorMod(ix - b.x0(), 6) >= 5 || sideX && sideZ;
            boolean haunch = y > b.y1() - 1 && (sideX || sideZ);
            return pillar || haunch ? 1.0 : -1.0;
        });
        d.paint(new Box(b.x0(), b.y0() - 1, b.z0(), b.x1(), b.y0(), b.z1()), BlockRole.FLOOR);
    }

    // ---- Octagons -------------------------------------------------------------------------------------

    /** Half of the width and the corner that is missing. The corner is an even number. */
    record Plan(int half, int cut) {
        /** All eight sides moved outward by the same distance. */
        Plan grow(int by) {
            int plane = 2 * half - cut + 2 * (int) Math.round(by * Math.sqrt(0.5));
            return new Plan(half + by, 2 * (half + by) - plane);
        }

        Solid body() {
            return Solid.octagon(half, cut);
        }

        Box box(int y0, int y1) {
            return new Box(-half, y0, -half, half, y1, half);
        }

        /** The straight sides run from minus this to this. */
        int flat() {
            return half - cut;
        }
    }

    static void tier(Draft d, Plan p, int y0, int y1, Draft.Masonry masonry) {
        d.mass(p.box(y0, y1), p.body(), masonry);
    }

    /** Everything but the middle. */
    static void ring(Draft d, Plan outside, Plan inside, int y0, int y1, Draft.Masonry masonry) {
        d.mass(outside.box(y0, y1), outside.body().minus(inside.body()), masonry);
    }

    /**
     * @param straight for the sides to the south, west, north and east; null leaves a side plain
     * @param slanted  for the four diagonal ones
     */
    static void reliefs(Draft d, Plan p, int y, ReliefSheet[] straight, ReliefSheet slanted) {
        for (int i = 0; i < 4; i++) {
            if (straight[i] != null) {
                d.turn(i).move(0, y, p.half()).relief(straight[i]);
            }
            if (slanted != null) {
                d.turn(i).move(0, y, 0).diagonal(slanted, 2 * p.half() - p.cut());
            }
        }
    }

    /** All straight sides alike. */
    static void reliefs(Draft d, Plan p, int y, ReliefSheet straight, ReliefSheet slanted) {
        reliefs(d, p, y, new ReliefSheet[]{straight, straight, straight, straight}, slanted);
    }

    /**
     * Where the next piece of a long wall will be joined on: grooves from top to bottom, so that its stones can bite.
     * For a wall that ends at the plane z = 0 and goes on toward positive z.
     *
     * @param passage floor of the passage inside, which has to stay whole
     */
    static void toothing(Draft d, int x0, int x1, int y1, int passage) {
        for (int x = x0 + 3; x + 2 <= x1; x += 6) {
            d.cut(new Box(x, 0, -2, x + 2, x > 4 || x + 2 < -4 ? y1 : passage - 3, 0), Solid.all());
        }
    }
}
