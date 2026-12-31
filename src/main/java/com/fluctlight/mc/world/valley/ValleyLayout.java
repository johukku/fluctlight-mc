package com.fluctlight.mc.world.valley;

/**
 * What stands where in the valley of the two gates. West is white and east is black; between them two raised banks fall
 * off to a shallow river, and one bridge goes across. The banks are heaped up on the ground and hardly dug into it, so
 * that the valley is as deep in a flat world as in any other.
 */
public final class ValleyLayout {
    /** Height of both banks, of the bridge and of everything that is built on them, above the ground around. */
    public static final int HEIGHT = 9;
    /** From the middle of the bridge to the middle of each army. */
    public static final int LINE = 15;

    private static final int BANK_X = 45;
    private static final int BANK_Z = 27;
    private static final double FALLS_X = 17.0;
    private static final double FALLS_Z = 19.0;
    private static final int ROAD = 3;
    private static final int POND = 46;
    private static final double POND_END = 12.0;

    private static ValleyGrid built;

    private final ValleyGrid grid = new ValleyGrid();
    private final Mason mason = new Mason(grid);
    private final int[][] heights = new int[2 * ValleyGrid.HALF + 1][2 * ValleyGrid.HALF + 1];

    private ValleyLayout() {
    }

    /** Always the same valley. Drawn up once, on first use. */
    public static synchronized ValleyGrid get() {
        if (built == null) {
            built = new ValleyLayout().draw();
        }
        return built;
    }

    private ValleyGrid draw() {
        measure();
        heap();
        pave();
        ValleyBridge.build(mason);
        WhiteGate.build(mason);
        BlackGate.build(mason);
        plant();
        mason.join();
        return grid;
    }

    // ---- The lie of the land --------------------------------------------------------------------------

    private static double riverMiddle(int z) {
        return 1.9 * Math.sin(z / 8.0) * Mason.smooth((Math.abs(z) - 9.0) / 9.0);
    }

    private static double riverHalf(int z) {
        double half = 5.2 + 0.9 * Math.sin(z / 11.0 + 1.0);
        double past = (Math.abs(z) - POND) / POND_END;
        return past <= 0.0 ? half : past >= 1.0 ? 0.0 : half * Math.sqrt(1.0 - past * past);
    }

    private static boolean isRiver(int x, int z) {
        return Math.abs(x - riverMiddle(z)) < riverHalf(z);
    }

    /** Where the flat of the bank begins. The valley opens toward both ends. */
    private static double edge(int z) {
        return 10.5 + 0.24 * Math.pow(Math.max(0.0, Math.abs(z) - 17.0), 1.2);
    }

    private static double hill(int x, int z) {
        double dx = Math.max(0.0, Math.abs(x) - BANK_X) / FALLS_X;
        double dz = Math.max(0.0, Math.abs(z) - BANK_Z) / FALLS_Z;
        double d = Math.hypot(dx, dz);
        double rough = (Mason.patch(x, 0.0, z, 7.0) - 0.5) * 4.4 * 4.0 * d * (1.0 - Math.min(1.0, d));
        return HEIGHT * Mason.smooth(1.0 - d) + rough;
    }

    private static double bank(int x, int z) {
        double off = Math.abs(x - riverMiddle(z)) - riverHalf(z);
        double wide = Math.max(2.0, edge(z) - riverHalf(z));
        double t = Math.max(0.0, Math.min(1.0, off / wide));
        double rough = (Mason.patch(x, 40.0, z, 3.5) - 0.5) * 7.0 * t * (1.0 - t) * 2.0;
        return HEIGHT * Math.pow(t, 0.8) + rough;
    }

    private void measure() {
        for (int x = -ValleyGrid.HALF; x <= ValleyGrid.HALF; x++) {
            for (int z = -ValleyGrid.HALF; z <= ValleyGrid.HALF; z++) {
                double h = Math.min(hill(x, z), bank(x, z));
                heights[x + ValleyGrid.HALF][z + ValleyGrid.HALF] = (int) Math.round(Math.max(0.0, Math.min(HEIGHT, h)));
            }
        }
    }

    private int height(int x, int z) {
        return Math.abs(x) > ValleyGrid.HALF || Math.abs(z) > ValleyGrid.HALF ? 0 : heights[x + ValleyGrid.HALF][z + ValleyGrid.HALF];
    }

    /** How far it goes down to the lowest of the four sides. */
    private int drop(int x, int z) {
        int h = height(x, z);
        return h - Math.min(Math.min(height(x + 1, z), height(x - 1, z)), Math.min(height(x, z + 1), height(x, z - 1)));
    }

    private static boolean isBeside(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (isRiver(x + dx, z + dz)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void heap() {
        for (int x = -ValleyGrid.HALF; x <= ValleyGrid.HALF; x++) {
            for (int z = -ValleyGrid.HALF; z <= ValleyGrid.HALF; z++) {
                int h = height(x, z);
                boolean river = isRiver(x, z);
                if (h == 0 && !river && !isBeside(x, z)) {
                    continue;
                }
                if (river) {
                    boolean deep = Math.abs(x - riverMiddle(z)) < riverHalf(z) - 2.0;
                    mason.set(x, -3, z, bed(x, z));
                    mason.set(x, -2, z, deep ? "water" : bed(x, z));
                    mason.set(x, -1, z, "water");
                } else {
                    boolean steep = drop(x, z) >= 2;
                    int from = isBeside(x, z) ? -3 : -1;
                    for (int y = from; y < h || y < 0; y++) {
                        int deep = Math.max(0, h) - 1 - y;
                        mason.set(x, y, z, steep || deep > 2 ? rock(x, y, z) : deep == 0 ? turf(x, z) : "dirt");
                    }
                }
                for (int y = river ? 0 : h; y <= ValleyGrid.HIGHEST; y++) {
                    mason.set(x, y, z, ValleyGrid.AIR);
                }
            }
        }
    }

    /** Whose land this is. In the middle it is nobody's. */
    static boolean isBlack(int x, int y, int z) {
        return x + (Mason.patch(x, y, z, 4.0) - 0.5) * 9.0 > 0.0;
    }

    private static String bed(int x, int z) {
        double g = Mason.patch(x, 9.0, z, 2.5);
        return g < 0.35 ? "clay" : g < 0.5 ? "mossy_cobblestone" : g < 0.68 ? "andesite" : "stone";
    }

    private static String turf(int x, int z) {
        if (!isBlack(x, 0, z)) {
            return "grass_block";
        }
        double g = Mason.patch(x, 21.0, z, 4.0) + 0.15 * Mason.grain(x, 3, z);
        return g > 0.62 ? "coarse_dirt" : g < 0.30 ? "podzol" : "grass_block";
    }

    /** In layers, as rock lies. */
    private static String rock(int x, int y, int z) {
        double layer = Mason.patch(x, y * 2.6, z, 6.0) + 0.18 * Mason.grain(x, y, z);
        if (isBlack(x, y, z)) {
            return layer < 0.42 ? "deepslate" : layer < 0.56 ? "tuff" : layer < 0.70 ? "blackstone" : "cobbled_deepslate";
        }
        return layer < 0.42 ? "stone" : layer < 0.55 ? "andesite" : layer < 0.72 ? "diorite" : "calcite";
    }

    // ---- Roads ----------------------------------------------------------------------------------------

    static String whitePaving(int x, int z) {
        double g = 0.6 * Mason.patch(x, 60.0, z, 2.5) + 0.4 * Mason.grain(x, 5, z);
        return g < 0.36 ? "calcite" : g < 0.55 ? "polished_diorite" : g < 0.68 ? "stone_bricks" : g < 0.76 ? "mossy_stone_bricks" : "smooth_stone";
    }

    static String blackPaving(int x, int z) {
        double g = 0.6 * Mason.patch(x, 60.0, z, 2.5) + 0.4 * Mason.grain(x, 5, z);
        return g < 0.36 ? "deepslate_tiles" : g < 0.50 ? "cracked_deepslate_tiles" : g < 0.68 ? "polished_blackstone_bricks" : "cobbled_deepslate";
    }

    private static String paving(int x, int z) {
        return x < 0 ? whitePaving(x, z) : blackPaving(x, z);
    }

    /** From the bridge through the gate, and down the far side in half steps, which a horse does not even notice. */
    private void pave() {
        for (int side = -1; side <= 1; side += 2) {
            for (int far = 11; far <= BANK_X + 17; far++) {
                int x = side * far;
                boolean court = far < 33;
                for (int z = -8; z <= 8; z++) {
                    double wide = court ? 5.2 + 2.6 * (Mason.patch(x, 70.0, z, 3.0) - 0.3) : ROAD + 0.5;
                    if (far <= BANK_X) {
                        if (Math.abs(z) <= wide) {
                            mason.set(x, HEIGHT - 1, z, paving(x, z));
                        }
                        continue;
                    }
                    int halves = 2 * HEIGHT - (far - BANK_X);
                    if (Math.abs(z) <= ROAD) {
                        cut(x, z, halves / 2);
                        mason.set(x, halves / 2 - 1, z, paving(x, z));
                        if (halves % 2 == 1) {
                            mason.set(x, halves / 2, z, side < 0 ? "polished_diorite_slab[type=bottom]" : "polished_blackstone_brick_slab[type=bottom]");
                        }
                    } else {
                        // The ground comes up or down to the road, never more than a step at a time
                        int h = height(x, z);
                        int near = (halves + 1) / 2;
                        int may = Math.abs(z) - ROAD;
                        int to = Math.max(near - may, Math.min(near + may, h));
                        if (to != h) {
                            cut(x, z, to);
                            if (to > 0) {
                                mason.set(x, to - 1, z, turf(x, z));
                            }
                        }
                    }
                }
            }
        }
    }

    /** Makes the ground exactly so high there. */
    private void cut(int x, int z, int to) {
        for (int y = Math.min(-1, to - 1); y < to; y++) {
            mason.set(x, y, z, y < to - 3 ? rock(x, y, z) : "dirt");
        }
        for (int y = Math.max(0, to); y <= ValleyGrid.HIGHEST; y++) {
            mason.set(x, y, z, ValleyGrid.AIR);
        }
        heights[x + ValleyGrid.HALF][z + ValleyGrid.HALF] = Math.max(0, to);
    }

    // ---- What grows -----------------------------------------------------------------------------------

    private void plant() {
        int[][] birches = {{-51, -21}, {-53, 15}, {-41, -35}, {-27, -35}, {-30, 36}, {-47, 31}, {-20, 33}};
        for (int[] at : birches) {
            birch(at[0], at[1]);
        }
        int[][] dead = {{51, -19}, {53, 16}, {42, -36}, {25, 34}, {28, -34}, {45, 33}};
        for (int[] at : dead) {
            deadTree(at[0], at[1]);
        }
        for (int x = -ValleyGrid.HALF; x <= ValleyGrid.HALF; x++) {
            for (int z = -ValleyGrid.HALF; z <= ValleyGrid.HALF; z++) {
                int h = Math.max(0, height(x, z));
                String ground = grid.at(x, h - 1, z);
                if (ground == null || !ValleyGrid.AIR.equals(grid.at(x, h, z))) {
                    continue;
                }
                double g = Mason.grain(x, 77, z);
                double thick = Mason.patch(x, 80.0, z, 5.0);
                if (ground.equals("grass_block") && g < 0.05 + 0.32 * thick) {
                    boolean black = isBlack(x, 0, z);
                    double kind = Mason.grain(x, 78, z);
                    mason.set(x, h, z, black || kind < 0.80 ? kind > 0.95 ? "fern" : "short_grass" : kind < 0.88 ? "oxeye_daisy"
                            : kind < 0.95 ? "azure_bluet" : "lily_of_the_valley");
                } else if ((ground.equals("coarse_dirt") || ground.equals("podzol")) && g < 0.06) {
                    mason.set(x, h, z, "dead_bush");
                }
            }
        }
    }

    private void birch(int x, int z) {
        int h = height(x, z);
        if (h == 0) {
            return;
        }
        int tall = 6 + (int) (Mason.grain(x, 1, z) * 3.0);
        for (int y = tall - 4; y <= tall + 1; y++) {
            int r = y >= tall ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
                    if (corner && (y >= tall || Mason.grain(x + dx, y, z + dz) < 0.5) || !isOpen(x + dx, h + y, z + dz)) {
                        continue;
                    }
                    mason.set(x + dx, h + y, z + dz, "birch_leaves[persistent=true,distance=1]");
                }
            }
        }
        mason.box(x, h, z, x, h + tall - 1, z, "birch_log");
        mason.set(x, h - 1, z, "dirt");
    }

    private void deadTree(int x, int z) {
        int h = height(x, z);
        if (h == 0) {
            return;
        }
        int tall = 5 + (int) (Mason.grain(x, 1, z) * 3.0);
        mason.box(x, h, z, x, h + tall, z, "dark_oak_log");
        mason.set(x, h - 1, z, "coarse_dirt");
        int[][] arms = {{1, 0, tall - 1, 3}, {-1, 0, tall - 3, 2}, {0, 1, tall - 2, 2}, {0, -1, tall, 2}};
        for (int[] arm : arms) {
            for (int i = 1; i <= arm[3]; i++) {
                int up = h + arm[2] + (i == arm[3] ? 1 : 0);
                if (i == arm[3] && isOpen(x + arm[0] * i, up - 1, z + arm[1] * i)) {
                    mason.set(x + arm[0] * i, up - 1, z + arm[1] * i, "dark_oak_log");
                    mason.set(x + arm[0] * i, up, z + arm[1] * i, "dark_oak_fence");
                } else if (isOpen(x + arm[0] * i, up, z + arm[1] * i)) {
                    mason.set(x + arm[0] * i, up, z + arm[1] * i, "dark_oak_log[axis=" + (arm[0] != 0 ? "x" : "z") + "]");
                }
            }
        }
    }

    private boolean isOpen(int x, int y, int z) {
        return ValleyGrid.isInside(x, y, z) && ValleyGrid.isAir(grid.at(x, y, z));
    }
}
