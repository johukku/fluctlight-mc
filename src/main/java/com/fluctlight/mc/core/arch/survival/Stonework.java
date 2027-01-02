package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;

/**
 * What the masons of both nations learned from the same book: walls with piers, pointed windows, arches, cloth and
 * battlements. All of it is drawn from outside on a wall whose face is z = 0, as in {@link Townhouse}.
 */
final class Stonework {
    /** How high an arch is open above a place along it, so many blocks from its middle. */
    @FunctionalInterface
    interface Curve {
        int top(int off);
    }

    private Stonework() {
    }

    /** Two centres: steep, with a point. */
    static Curve pointed(int half, int spring, int top) {
        return off -> {
            double t = Math.abs(off) / (half + 0.6);
            return spring + (int) Math.round((top - spring) * Math.pow(1.0 - t, 0.62));
        };
    }

    /** Half a circle on two straight sides. */
    static Curve round(int half, int spring, int top) {
        return off -> {
            double t = Math.abs(off) / (half + 0.5);
            return spring + (int) Math.round((top - spring) * Math.sqrt(1.0 - t * t));
        };
    }

    /** Plinth, courses and piers. Between two piers there is room for a window. */
    static void wall(Craft f, int len, int from, int to, int... piers) {
        f.set(BlockRole.ASHLAR, 0, from, 0, len - 1, to, 0);
        for (int y = from; y <= to; y++) {
            if ((y - from) % 6 == 5) {
                f.set(BlockRole.BELT, 0, y, 0, len - 1, y, 0);
            }
        }
        if (from == 0) {
            f.set(BlockRole.PLINTH, 0, -3, 0, len - 1, 1, 0);
        }
        for (int x : piers) {
            pier(f, x, from, to - 2);
        }
    }

    /** One block wide, steps back at two thirds of its height. */
    static void pier(Craft f, int x, int from, int to) {
        f.set(BlockRole.TRIM, x, from, 1, x, to - 1, 1).set(BlockRole.TRIM, BlockShape.stair(0, -1), x, to, 1);
        if (from == 0) {
            f.set(BlockRole.PLINTH, x, -3, 1, x, 1, 1).set(BlockRole.PLINTH, x, -3, 2, x, 0, 2).set(BlockRole.PLINTH, BlockShape.stair(0, -1), x, 1, 2);
        }
    }

    /**
     * A tall window that ends in a point.
     *
     * @param lit nobody is behind it but a lamp
     */
    static void lancet(Craft f, int x, int y, int tall, int half, boolean lit) {
        f.set(BlockRole.TRIM, x - half - 1, y - 1, 0, x + half + 1, y + tall - 2, 0).set(BlockRole.TRIM, x - half, y + tall - 1, 0, x + half, y + tall, 0);
        for (int dx = -half; dx <= half; dx++) {
            int top = y + tall - 1 - Math.abs(dx);
            f.set(BlockRole.GLASS, x + dx, y, 0, x + dx, top, 0);
            if (half > 0 && dx == 0) {
                f.set(BlockRole.GLASS_MARK, x, y + tall / 2, 0);
            }
            if (lit) {
                f.set(BlockRole.RECESS, x + dx, y, -1, x + dx, top, -1).set(BlockRole.LAMP, x + dx, y + 1, -1).set(BlockRole.LAMP, x + dx, top, -1);
            }
        }
        f.set(BlockRole.TRIM, BlockShape.EAVE_NORTH, x - half - 1, y - 1, 1, x + half + 1, y - 1, 1);
    }

    /** A wheel of glass. */
    static void rose(Craft f, int x, int y, double r, boolean lit) {
        int far = (int) Math.ceil(r) + 1;
        for (int dx = -far; dx <= far; dx++) {
            for (int dy = -far; dy <= far; dy++) {
                double d = Math.hypot(dx, dy);
                if (d <= r + 1.0) {
                    f.set(d > r ? BlockRole.TRIM : d < 0.8 || dx == 0 && d > 1.5 || dy == 0 && d > 1.5 ? BlockRole.GLASS_MARK : BlockRole.GLASS, x + dx, y + dy, 0);
                    if (lit && d <= r) {
                        f.set((dx + dy & 1) == 0 ? BlockRole.LAMP : BlockRole.RECESS, x + dx, y + dy, -1);
                    }
                }
            }
        }
    }

    /** A way through, from the face so many blocks in; feet walk at y = 0. */
    static void tunnel(Craft f, int x, int half, Curve curve, int out, int in) {
        for (int dx = -half; dx <= half; dx++) {
            f.clear(x + dx, 0, -in, x + dx, curve.top(dx) - 1, out);
        }
    }

    /** The stones around an opening, standing out from the face. */
    static void frame(Craft f, int x, int half, Curve curve, int z, BlockRole stone, BlockRole key) {
        for (int dx = -half - 1; dx <= half + 1; dx++) {
            int low = Math.abs(dx) > half ? 0 : curve.top(dx);
            int high = curve.top(Math.min(half, Math.max(0, Math.abs(dx) - 1)));
            f.set(stone, x + dx, low, z, x + dx, Math.max(low, high), z);
        }
        f.set(key, x, curve.top(0), z);
    }

    /** Cloth of the nation, two thirds of it in the colour of the field, with a border and a sign on it. */
    static void banner(Craft f, int x, int half, int top, int tall, boolean doubled) {
        f.set(BlockRole.BEAM, BlockShape.AXIS_X, x - half - 1, top + 1, 1, x + half + 1, top + 1, 1);
        for (int dx = -half; dx <= half; dx++) {
            int low = top - tall + 1 + (half > 0 ? half - Math.abs(dx) : 0);
            f.set(BlockRole.CLOTH, x + dx, low, 1, x + dx, top, 1);
            f.set(BlockRole.CLOTH_MARK, x + dx, low, 1).set(BlockRole.CLOTH_MARK, x + dx, top, 1);
        }
        int mid = top - tall / 2 + 1;
        if (doubled) {
            // Two beams, one above the other
            f.set(BlockRole.CLOTH_DEEP, x - half, mid + 1, 1, x + half, mid + 1, 1).set(BlockRole.CLOTH_DEEP, x - half, mid - 1, 1, x + half, mid - 1, 1);
        } else {
            // One flame
            f.set(BlockRole.CLOTH_MARK, x, mid - 1, 1, x, mid + 2, 1);
            if (half > 0) {
                f.set(BlockRole.CLOTH_MARK, x - 1, mid, 1, x + 1, mid, 1);
            }
        }
    }

    /** Corbels, a parapet that stands out over them, and merlons. */
    static void battlement(Craft f, int len, int y) {
        f.set(BlockRole.BELT, BlockShape.EAVE_NORTH, -1, y - 1, 1, len, y - 1, 1).set(BlockRole.PARAPET, -1, y, 1, len, y, 1);
        for (int x = -1; x <= len; x++) {
            if (Math.floorMod(x, 3) != 1) {
                f.set(BlockRole.PARAPET, x, y + 1, 1);
            }
        }
    }

    /** A wall that goes down to the ground in steps, and ends there. */
    static void wing(Craft f, int len, int tall, int thick) {
        int steps = 3;
        for (int i = 0; i < steps; i++) {
            int x0 = i * len / steps;
            int x1 = (i + 1) * len / steps - 1;
            int top = tall - i * (tall - 3) / (steps - 1) - 1;
            f.set(BlockRole.ASHLAR, x0, -3, 1 - thick, x1, top, 0).set(BlockRole.PLINTH, x0, -3, 1 - thick, x1, 1, 0);
            f.set(BlockRole.BELT, x0, top, 1 - thick, x1, top, 0);
            f.set(BlockRole.PARAPET, BlockShape.SLAB_BOTTOM, x0, top + 1, 1 - thick, x1, top + 1, 0);
            f.set(BlockRole.PARAPET, x0, top + 1, 1 - thick, x0, top + 1, 0);
            pier(f, x1, 0, Math.max(2, top - 1));
            pier(f.at(x1, 0, 1 - thick, com.fluctlight.mc.core.arch.ArchBlueprint.Side.NORTH), 0, 0, Math.max(2, top - 1));
            if (top > 5) {
                int mid = (x0 + x1) / 2;
                f.set(BlockRole.BARS, BlockShape.THIN_X, mid, 3, 0, mid, 4, 0).set(BlockRole.RECESS, mid, 3, -1, mid, 4, -1);
            }
        }
    }
}
