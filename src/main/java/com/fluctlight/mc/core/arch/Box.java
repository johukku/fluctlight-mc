package com.fluctlight.mc.core.arch;

/** A box of whole blocks; the upper corner is not part of it. */
public record Box(int x0, int y0, int z0, int x1, int y1, int z1) {
    public Box {
        if (x0 > x1 || y0 > y1 || z0 > z1) {
            throw new IllegalArgumentException("inside out: " + x0 + " " + y0 + " " + z0 + " to " + x1 + " " + y1 + " " + z1);
        }
    }

    public int width() {
        return x1 - x0;
    }

    public int height() {
        return y1 - y0;
    }

    public int depth() {
        return z1 - z0;
    }

    public boolean contains(int x, int y, int z) {
        return x >= x0 && x < x1 && y >= y0 && y < y1 && z >= z0 && z < z1;
    }

    public Box grow(int by) {
        return new Box(x0 - by, y0, z0 - by, x1 + by, y1, z1 + by);
    }

    public Box union(Box o) {
        return new Box(Math.min(x0, o.x0), Math.min(y0, o.y0), Math.min(z0, o.z0), Math.max(x1, o.x1), Math.max(y1, o.y1), Math.max(z1, o.z1));
    }
}
