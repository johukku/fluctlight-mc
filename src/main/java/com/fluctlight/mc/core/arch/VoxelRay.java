package com.fluctlight.mc.core.arch;

/** Follows a straight line from block to block. */
public final class VoxelRay {
    @FunctionalInterface
    public interface Stop {
        /** @param side 0, 1 or 2 for the axis along which the line came in; -1 for the block it starts in */
        boolean at(int x, int y, int z, double way, int side);
    }

    private VoxelRay() {
    }

    /** @return how far it went until somebody said stop, or NaN if nobody did */
    public static double cast(double ox, double oy, double oz, double dx, double dy, double dz, double from, double far, Stop stop) {
        double sx = ox + dx * from;
        double sy = oy + dy * from;
        double sz = oz + dz * from;
        int x = (int) Math.floor(sx);
        int y = (int) Math.floor(sy);
        int z = (int) Math.floor(sz);
        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        double eachX = dx == 0.0 ? 1.0e9 : Math.abs(1.0 / dx);
        double eachY = dy == 0.0 ? 1.0e9 : Math.abs(1.0 / dy);
        double eachZ = dz == 0.0 ? 1.0e9 : Math.abs(1.0 / dz);
        double nextX = dx == 0.0 ? 1.0e9 : from + ((dx > 0 ? x + 1 : x) - sx) / dx;
        double nextY = dy == 0.0 ? 1.0e9 : from + ((dy > 0 ? y + 1 : y) - sy) / dy;
        double nextZ = dz == 0.0 ? 1.0e9 : from + ((dz > 0 ? z + 1 : z) - sz) / dz;
        double t = from;
        int side = -1;
        while (t <= far) {
            if (stop.at(x, y, z, t, side)) {
                return t;
            }
            if (nextX < nextY && nextX < nextZ) {
                t = nextX;
                nextX += eachX;
                x += stepX;
                side = 0;
            } else if (nextY < nextZ) {
                t = nextY;
                nextY += eachY;
                y += stepY;
                side = 1;
            } else {
                t = nextZ;
                nextZ += eachZ;
                z += stepZ;
                side = 2;
            }
        }
        return Double.NaN;
    }

    /** Where a line enters a box, or NaN if it misses it. Zero if it starts inside. */
    public static double enter(Box b, double ox, double oy, double oz, double dx, double dy, double dz) {
        double near = 0.0;
        double far = 1.0e9;
        double[] o = {ox, oy, oz};
        double[] d = {dx, dy, dz};
        double[] lo = {b.x0(), b.y0(), b.z0()};
        double[] hi = {b.x1(), b.y1(), b.z1()};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1.0e-12) {
                if (o[i] < lo[i] || o[i] > hi[i]) {
                    return Double.NaN;
                }
                continue;
            }
            double a = (lo[i] - o[i]) / d[i];
            double c = (hi[i] - o[i]) / d[i];
            near = Math.max(near, Math.min(a, c));
            far = Math.min(far, Math.max(a, c));
        }
        return near <= far ? near : Double.NaN;
    }
}
