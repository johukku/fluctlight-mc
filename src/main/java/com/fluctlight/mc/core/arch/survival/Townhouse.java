package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.FixtureKind;

/**
 * One house in a row: stone below, timber and lime above, leaning out over the street floor by floor. It shares its side
 * walls with its neighbours, so only the sides that can be seen are drawn as fronts. In its own drawing the street is in
 * the south, the front wall at z = 0, and the first corner at x = 0.
 *
 * @param wide   from corner to corner, walls included
 * @param deep   the same from the front to the back
 * @param lean   for every floor, how far its front stands out
 * @param open   how many floors somebody can enter, from the lowest up; what is above them is filled
 * @param arcade the lowest front stands two blocks back, behind pillars
 */
record Townhouse(String name, int wide, int deep, int[] lean, int open, boolean arcade, boolean west, boolean east, Back back, Roof.Profile roof, BlockRole tiles, BlockRole lime) {
    /** What the back of the house looks like. */
    enum Back {
        /** Onto a lane where people pass. */
        LANE,
        /** This is the wall of the town: thick piers, and slits instead of windows. */
        RAMPART
    }

    private static final int ARCADE = 2;

    int floors() {
        return lean.length;
    }

    int eave() {
        return Craft.STOREY * floors();
    }

    int rear() {
        return 1 - deep;
    }

    /** Where the front wall of a floor stands. */
    int front(int floor) {
        return floor == 0 && arcade ? -ARCADE : lean[floor];
    }

    /** Walls, floors and roof. Doors and everything that makes a home of it come after. */
    Townhouse raise(Craft c) {
        int last = wide - 1;
        int far = rear();
        c.set(BlockRole.PLINTH, 0, -3, far, last, -1, 0);
        for (int i = 0; i < floors(); i++) {
            int y = Craft.STOREY * i;
            int z = front(i);
            c.set(i == 0 ? BlockRole.RECESS : BlockRole.STREAK, 0, y, far, last, y + 2, z).set(BlockRole.STREAK, 0, y + 3, far, last, y + 3, z);
            sideWalls(c, i, y, far, z);
            Craft front = c.move(0, y, z);
            Craft rear = c.at(last, y, far, Side.NORTH);
            if (i == 0) {
                stone(front, wide, open > 0, false, false);
                stone(rear, wide, false, back == Back.RAMPART, true);
            } else {
                timber(front, wide, i < open, z > front(i - 1) && !(i == 1 && arcade), lime);
                timber(rear, wide, i < open, false, lime);
            }
            if (i < open) {
                int z1 = z - 1;
                c.room(name + " " + (i + 1), BlockRole.FLOOR, 1, y, far + 1, last - 1, y + 2, z1);
            }
        }
        // The beams of a ceiling show in the floor above it
        for (int i = 0; i < open; i++) {
            for (int x : posts(wide)) {
                if (x > 0 && x < last) {
                    c.beamZ(x, Craft.STOREY * i + 3, far + 1, front(i) - 1);
                }
            }
        }
        if (arcade) {
            arcade(c, last);
        }
        return this;
    }

    /**
     * The roof goes on last of all that is heavy.
     *
     * @param sharp half a beam more on the ridge, so that no two in sight are level
     */
    void roof(Craft c, boolean sharp) {
        int last = wide - 1;
        int z = front(floors() - 1);
        int top = Roof.lay(c, roof, tiles, lime, west ? -1 : 0, rear() - 1, east ? last + 1 : last, z + 1, eave(), west, east, sharp);
        c.house(name, 0, rear(), last, z, top, sharp);
        // Somebody has a light on under every gable
        if (roof == Roof.GABLE) {
            attic(c.move(last / 2, eave(), z));
            attic(c.at(last / 2, eave(), rear(), Side.NORTH));
        } else if (roof != Roof.HIP) {
            int mid = (rear() + z) / 2;
            if (west) {
                attic(c.at(0, eave(), mid, Side.WEST));
            }
            if (east) {
                attic(c.at(last, eave(), mid, Side.EAST));
            }
        }
    }

    private static void attic(Craft f) {
        f.set(BlockRole.GLASS, 0, 1, 0, 0, 2, 0).set(BlockRole.LAMP, 0, 1, -1, 0, 2, -1).set(BlockRole.BEAM, BlockShape.EAVE_NORTH, 0, 0, 1);
    }

    private void sideWalls(Craft c, int floor, int y, int far, int front) {
        int deepHere = front - far + 1;
        int last = wide - 1;
        for (int side = 0; side < 2; side++) {
            boolean seen = side == 0 ? west : east;
            Craft wall = side == 0 ? c.at(0, y, far, Side.WEST) : c.at(last, y, front, Side.EAST);
            if (floor == 0) {
                stone(wall, deepHere, false, seen && back == Back.RAMPART, seen);
            } else {
                timber(wall, deepHere, seen && floor < open, false, lime);
            }
        }
    }

    private void arcade(Craft c, int last) {
        c.clear(0, 0, 1 - ARCADE, last, 2, 0);
        c.set(BlockRole.CURB, 0, -1, 1 - ARCADE, last, -1, 0).set(BlockRole.STREAK, 0, 3, 1 - ARCADE, last, 3, 0);
        int[] posts = posts(wide);
        for (int i = 0; i < posts.length; i++) {
            int x = posts[i];
            c.set(BlockRole.TRIM, x, 0, 0, x, 2, 0).set(BlockRole.PLINTH, x, 0, 0);
            if (i + 1 < posts.length) {
                c.set(BlockRole.ASHLAR, BlockShape.eave(-1, 0), x + 1, 2, 0);
                c.set(BlockRole.ASHLAR, BlockShape.eave(1, 0), posts[i + 1] - 1, 2, 0);
            }
            if (i % 2 == 1) {
                c.put(FixtureKind.HANGING_LANTERN, x, 2, -1);
            }
        }
        c.beamX(0, last, 3, 0);
    }

    // ---- Walls: all of them are drawn from outside, z = 0 is their face ---------------------------------

    /** Corners and posts of a wall: no more than three blocks between two of them, if it can be had. */
    static int[] posts(int len) {
        return posts(len, 4.0);
    }

    private static int[] posts(int len, double apart) {
        int n = len < 9 ? 1 : Math.max(1, (int) Math.round((len - 1) / apart));
        int[] out = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            out[i] = (int) Math.round(i * (len - 1) / (double) n);
        }
        return out;
    }

    /**
     * The lowest floor.
     *
     * @param airy there is a room behind it that wants a slit to breathe through
     */
    static void stone(Craft f, int len, boolean windows, boolean rampart, boolean airy) {
        f.set(BlockRole.ASHLAR, 0, 0, 0, len - 1, 3, 0).set(BlockRole.PLINTH, 0, 0, 0, len - 1, 0, 0);
        int[] posts = posts(len);
        for (int i = 0; i < posts.length; i++) {
            if (!rampart) {
                f.set(BlockRole.TRIM, posts[i], 0, 0, posts[i], 3, 0);
            } else {
                f.set(BlockRole.PLINTH, posts[i], -3, 1, posts[i], 1, 1).set(BlockRole.PLINTH, BlockShape.stair(0, -1), posts[i], 2, 1);
            }
            if (i + 1 < posts.length) {
                int mid = (posts[i] + posts[i + 1]) / 2;
                if (rampart) {
                    f.set(BlockRole.BARS, BlockShape.THIN_X, mid, 2, 0);
                } else if (windows) {
                    f.window(posts[i] + 1, posts[i + 1] - 1, 1, 2, 0);
                } else {
                    if (i % 2 == 0 && !airy) {
                        f.set(f.dice(mid, 0, 0, 2) == 0 ? BlockRole.MOSS : BlockRole.RECESS, mid, 1, 0, mid, 2, 0);
                    }
                    if (airy) {
                        f.set(BlockRole.BARS, BlockShape.THIN_X, mid, 2, 0);
                    }
                }
            }
        }
        if (!rampart) {
            f.beamX(0, len - 1, 3, 0);
        }
    }

    /**
     * A floor of timber and lime.
     *
     * @param real there is a room behind the windows; else a lamp is, or a curtain
     * @param over it stands out over the floor below, on brackets
     */
    static void timber(Craft f, int len, boolean real, boolean over, BlockRole lime) {
        f.set(lime, 0, 0, 0, len - 1, 2, 0);
        f.beamX(0, len - 1, 3, 0);
        int[] posts = posts(len, over ? 4.0 : 5.0);
        for (int i = 0; i < posts.length; i++) {
            f.post(posts[i], 0, 2, 0);
            if (over) {
                f.set(BlockRole.BEAM, BlockShape.eave(0, -1), posts[i], -1, 0);
            }
            if (i + 1 < posts.length) {
                bay(f, posts[i] + 1, posts[i + 1] - 1, real, over);
            }
        }
        if (over) {
            for (int x = 1; x < len - 1; x++) {
                if (!isPost(posts, x)) {
                    f.set(BlockRole.BEAM, BlockShape.SLAB_TOP, x, -1, 0);
                }
            }
        }
    }

    private static boolean isPost(int[] posts, int x) {
        for (int p : posts) {
            if (p == x) {
                return true;
            }
        }
        return false;
    }

    /** @param rich bricks under the sill, for the side a house shows to the street */
    private static void bay(Craft f, int a, int b, boolean real, boolean rich) {
        int kind = f.dice(a, 0, 0, 4);
        boolean broad = b - a > 3;
        boolean wide = !broad && (!rich || kind < 2 || b - a < 2);
        int x0 = wide ? a : broad ? a + 1 : (a + b) / 2;
        int x1 = wide ? b : broad ? b - 1 : x0;
        if (real) {
            f.set(BlockRole.GLASS, x0, 1, 0, x1, 2, 0);
        } else {
            boolean lit = f.dice(a, 1, 0, 5) < 2;
            f.set(BlockRole.GLASS, x0, 1, 0, x1, 2, 0);
            f.set(lit ? BlockRole.LAMP : BlockRole.STREAK, x0, 1, -1, x1, 2, -1);
        }
        if (!wide) {
            for (int y = 1; y <= 2; y++) {
                f.put(FixtureKind.TRAPDOOR_OPEN, a, y, 1).put(FixtureKind.TRAPDOOR_OPEN, b, y, 1);
            }
        }
        if (kind == 0 || kind == 2) {
            f.row(FixtureKind.FLOWER_BOX, x0, 0, 1, x1, 1, Side.SOUTH);
        } else if (kind == 1) {
            f.set(BlockRole.BEAM, BlockShape.EAVE_NORTH, x0, 0, 1, x1, 0, 1);
        } else if (rich) {
            f.set(BlockRole.RECESS, a, 0, 0, b, 0, 0);
        }
    }
}
