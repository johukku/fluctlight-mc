package com.fluctlight.mc.core.arch;

/**
 * A body given by its signed distance: negative inside, zero on the skin. The distance only has to be right in sign and
 * roughly right in size. Blocks are asked at their middles, so a straight edge on whole numbers is never in doubt.
 */
@FunctionalInterface
public interface Solid {
    double EDGE = 1.0e-9;

    double distance(double x, double y, double z);

    default boolean holds(int x, int y, int z) {
        return distance(x + 0.5, y + 0.5, z + 0.5) <= EDGE;
    }

    // ---- Put together ---------------------------------------------------------------------------------

    default Solid or(Solid other) {
        return (x, y, z) -> Math.min(distance(x, y, z), other.distance(x, y, z));
    }

    default Solid and(Solid other) {
        return (x, y, z) -> Math.max(distance(x, y, z), other.distance(x, y, z));
    }

    default Solid minus(Solid other) {
        return (x, y, z) -> Math.max(distance(x, y, z), 1.0e-6 - other.distance(x, y, z));
    }

    default Solid at(double dx, double dy, double dz) {
        return (x, y, z) -> distance(x - dx, y - dy, z - dz);
    }

    /** Lying on its side: what ran from south to north now runs from west to east. */
    default Solid across() {
        return (x, y, z) -> distance(z, y, x);
    }

    // ---- Primitives -----------------------------------------------------------------------------------

    /** All there is; for a part that fills its box. */
    static Solid all() {
        return (x, y, z) -> -1.0;
    }

    static Solid box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return (x, y, z) -> Math.max(Math.max(Math.max(x0 - x, x - x1), Math.max(y0 - y, y - y1)), Math.max(z0 - z, z - z1));
    }

    /**
     * An upright prism over a square with its corners cut off at 45 degrees, around the origin.
     *
     * @param half half of the width
     * @param cut  blocks that are missing at each corner, along either side
     */
    static Solid octagon(double half, double cut) {
        return (x, y, z) -> {
            double ax = Math.abs(x);
            double az = Math.abs(z);
            return Math.max(Math.max(ax, az) - half, (ax + az - (2.0 * half - cut)) * Math.sqrt(0.5));
        };
    }

    /** The same, as wide at every height as the profile says. */
    static Solid spire(Profile half, double cutShare) {
        return (x, y, z) -> octagon(half.at(y), half.at(y) * cutShare).distance(x, y, z);
    }

    /** A passage from south to north under a half ellipse. The floor is at 0, the spring at the given height. */
    static Solid vault(double halfWidth, double spring, double rise) {
        return (x, y, z) -> {
            if (y <= spring) {
                return Math.max(Math.abs(x) - halfWidth, -y);
            }
            double h = Math.hypot(x / halfWidth, (y - spring) / rise);
            return (h - 1.0) * Math.min(halfWidth, rise);
        };
    }

    /** A passage from south to north whose upper corners are cut off at 45 degrees. */
    static Solid hexVault(double halfWidth, double spring, double top) {
        return (x, y, z) -> Math.max(Math.max(Math.abs(x) - halfWidth, Math.max(-y, y - top)), (Math.abs(x) + y - halfWidth - spring) * Math.sqrt(0.5));
    }

    /** A wall along x that leans back on both sides: so thick to each side at every height. */
    static Solid batter(Profile half) {
        return (x, y, z) -> Math.abs(z) - half.at(y);
    }

    /** A number for every height. */
    @FunctionalInterface
    interface Profile {
        double at(double y);

        /** Straight from one value to the other, and level outside. */
        static Profile slope(double y0, double v0, double y1, double v1) {
            return y -> y <= y0 ? v0 : y >= y1 ? v1 : v0 + (v1 - v0) * (y - y0) / (y1 - y0);
        }
    }
}
