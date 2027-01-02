package com.fluctlight.mc.core.arch;

/**
 * From the drawing board into the building: moved, turned by quarter turns and, if need be, seen in a mirror. Everything
 * maps whole blocks onto whole blocks.
 */
public final class Frame {
    public static final Frame HERE = new Frame(1, 0, 0, 1, 0, 0, 0);

    // (x, z) -> (xx x + xz z, zx x + zz z) for directions; for blocks, tx and tz put the middles in the right place
    private final int xx;
    private final int xz;
    private final int zx;
    private final int zz;
    private final int tx;
    private final int ty;
    private final int tz;

    private Frame(int xx, int xz, int zx, int zz, int tx, int ty, int tz) {
        this.xx = xx;
        this.xz = xz;
        this.zx = zx;
        this.zz = zz;
        this.tx = tx;
        this.ty = ty;
        this.tz = tz;
    }

    public Frame move(int x, int y, int z) {
        return new Frame(xx, xz, zx, zz, tx + xx * x + xz * z, ty + y, tz + zx * x + zz * z);
    }

    /** Quarter turns about the corner the frame stands on. What faced south faces west after the first. */
    public Frame turn(int quarters) {
        Frame f = this;
        for (int i = 0; i < Math.floorMod(quarters, 4); i++) {
            // local x -> z, local z -> -x
            f = new Frame(f.xz, -f.xx, f.zz, -f.zx, f.tx, f.ty, f.tz);
        }
        return f;
    }

    /** West and east change places. */
    public Frame mirror() {
        return new Frame(-xx, xz, -zx, zz, tx, ty, tz);
    }

    boolean swapsAxes() {
        return xx == 0;
    }

    public int turnX(int dx, int dz) {
        return xx * dx + xz * dz;
    }

    public int turnZ(int dx, int dz) {
        return zx * dx + zz * dz;
    }

    // A block (x, z) has its middle at (x + 1/2, z + 1/2), and it is the middles that are turned
    public int worldX(int x, int z) {
        return xx * x + xz * z + tx + (xx + xz - 1) / 2;
    }

    public int worldY(int y) {
        return y + ty;
    }

    public int worldZ(int x, int z) {
        return zx * x + zz * z + tz + (zx + zz - 1) / 2;
    }

    int localX(int wx, int wz) {
        int x = wx - tx - (xx + xz - 1) / 2;
        int z = wz - tz - (zx + zz - 1) / 2;
        return xx * x + zx * z;
    }

    int localY(int wy) {
        return wy - ty;
    }

    int localZ(int wx, int wz) {
        int x = wx - tx - (xx + xz - 1) / 2;
        int z = wz - tz - (zx + zz - 1) / 2;
        return xz * x + zz * z;
    }

    public Box world(Box b) {
        int ax = worldX(b.x0(), b.z0());
        int az = worldZ(b.x0(), b.z0());
        int bx = worldX(b.x1() - 1, b.z1() - 1);
        int bz = worldZ(b.x1() - 1, b.z1() - 1);
        return new Box(Math.min(ax, bx), b.y0() + ty, Math.min(az, bz), Math.max(ax, bx) + 1, b.y1() + ty, Math.max(az, bz) + 1);
    }
}
