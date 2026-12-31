package com.fluctlight.mc.world.valley;

/** The hands that build on a {@link ValleyGrid}: which stone comes next, and how the thin ones join. */
final class Mason {
    /** Picks the stone for a place, so that no wall is all of one kind. */
    interface Stone {
        String at(int x, int y, int z);
    }

    final ValleyGrid grid;

    Mason(ValleyGrid grid) {
        this.grid = grid;
    }

    void set(int x, int y, int z, String state) {
        grid.set(x, y, z, state);
    }

    void box(int x0, int y0, int z0, int x1, int y1, int z1, Stone stone) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                    grid.set(x, y, z, stone.at(x, y, z));
                }
            }
        }
    }

    void box(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
        box(x0, y0, z0, x1, y1, z1, (x, y, z) -> state);
    }

    // ---- Chance that is the same every time -----------------------------------------------------------

    /** 0 to 1, different for every place. */
    static double grain(int x, int y, int z) {
        long h = x * 73428767L ^ y * 9122569L ^ z * 43831801L;
        h = (h ^ h >>> 13) * 0x5DEECE66DL;
        h = (h ^ h >>> 17) * 0x9E3779B97F4A7C15L;
        return (h >>> 40 & 0xFFFFFF) / (double) 0x1000000;
    }

    /** 0 to 1, in soft patches about this many blocks wide. */
    static double patch(double x, double y, double z, double wide) {
        double px = x / wide;
        double py = y / wide;
        double pz = z / wide;
        int x0 = (int) Math.floor(px);
        int y0 = (int) Math.floor(py);
        int z0 = (int) Math.floor(pz);
        double sum = 0.0;
        for (int i = 0; i < 8; i++) {
            int dx = i & 1;
            int dy = i >> 1 & 1;
            int dz = i >> 2;
            sum += weight(px - x0, dx) * weight(py - y0, dy) * weight(pz - z0, dz) * grain(x0 + dx + 911, y0 + dy + 577, z0 + dz + 283);
        }
        return sum;
    }

    private static double weight(double t, int corner) {
        double s = smooth(t);
        return corner == 1 ? s : 1.0 - s;
    }

    static double smooth(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }

    // ---- Joints ---------------------------------------------------------------------------------------

    private static final int[][] SIDES = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
    private static final String[] NAMES = {"north", "east", "south", "west"};

    static String facing(int dx, int dz) {
        return dx > 0 ? "east" : dx < 0 ? "west" : dz > 0 ? "south" : "north";
    }

    static String stairs(String block, int dx, int dz, boolean upsideDown) {
        return block + "[facing=" + facing(dx, dz) + ",half=" + (upsideDown ? "top" : "bottom") + "]";
    }

    /** Walls, fences, bars and panes get told which of their neighbours they hold on to: nobody will ask them later. */
    void join() {
        for (int x = -ValleyGrid.HALF; x <= ValleyGrid.HALF; x++) {
            for (int z = -ValleyGrid.HALF; z <= ValleyGrid.HALF; z++) {
                for (int y = ValleyGrid.LOWEST; y <= ValleyGrid.HIGHEST; y++) {
                    String state = grid.at(x, y, z);
                    if (state != null && isThin(state)) {
                        grid.set(x, y, z, joined(state, x, y, z));
                    }
                }
            }
        }
    }

    private static boolean isThin(String state) {
        String b = ValleyGrid.block(state);
        return b.endsWith("_wall") || b.endsWith("_fence") || b.endsWith("_bars") || b.endsWith("_pane");
    }

    private String joined(String state, int x, int y, int z) {
        String b = ValleyGrid.block(state);
        boolean wall = b.endsWith("_wall");
        String above = grid.at(x, y + 1, z);
        boolean covered = ValleyGrid.isFull(above) || !ValleyGrid.isAir(above) && isThin(above) && wall;
        StringBuilder out = new StringBuilder(b).append('[');
        boolean[] held = new boolean[4];
        for (int i = 0; i < 4; i++) {
            String other = grid.at(x + SIDES[i][0], y, z + SIDES[i][1]);
            held[i] = ValleyGrid.isFull(other) || !ValleyGrid.isAir(other) && isThin(other) && kin(b, ValleyGrid.block(other));
            out.append(NAMES[i]).append('=').append(wall ? held[i] ? covered ? "tall" : "low" : "none" : String.valueOf(held[i])).append(',');
        }
        if (wall) {
            boolean straight = held[0] && held[2] && !held[1] && !held[3] || held[1] && held[3] && !held[0] && !held[2];
            out.append("up=").append(!straight || covered);
        } else {
            out.setLength(out.length() - 1);
        }
        return out.append(']').toString();
    }

    private static boolean kin(String one, String other) {
        boolean fence = one.endsWith("_fence");
        return fence == other.endsWith("_fence");
    }
}
