package com.fluctlight.mc.world.valley;

/** One wide arch from bank to bank. It was begun from both sides, and one can see where they met. */
final class ValleyBridge {
    private static final int TOP = ValleyLayout.HEIGHT;
    private static final int LONG = 12;
    /** Where the parapet stands; five blocks to each side of the middle are free. */
    private static final int RAIL = 6;
    private static final double SPAN = 8.5;
    private static final double RISE = 6.6;

    private final Mason m;

    private ValleyBridge(Mason m) {
        this.m = m;
    }

    static void build(Mason m) {
        new ValleyBridge(m).build();
    }

    private static boolean isBlack(int x, int y, int z) {
        return x + (Mason.grain(x, y, z) - 0.5) * 5.0 > 0.0;
    }

    /** First block of the vault above the water. */
    private static int vault(int x) {
        double t = Math.abs(x) / SPAN;
        return t >= 1.0 ? -4 : (int) Math.round(RISE * Math.sqrt(1.0 - t * t)) ;
    }

    private void build() {
        for (int x = -LONG; x <= LONG; x++) {
            int from = vault(x);
            for (int z = -RAIL; z <= RAIL; z++) {
                for (int y = Math.max(-3, from); y < TOP - 1; y++) {
                    m.set(x, y, z, stone(x, y, z));
                }
                // The ring of the arch, a little lighter than what it carries
                if (from >= -3 && Math.abs(z) == RAIL) {
                    int down = Math.max(from, Math.min(TOP - 2, Math.max(vault(x - 1), vault(x + 1))));
                    for (int y = Math.max(0, from); y <= Math.max(from, down); y++) {
                        m.set(x, y, z, isBlack(x, y, z) ? "polished_blackstone" : "chiseled_stone_bricks");
                    }
                }
                m.set(x, TOP - 1, z, isBlack(x, TOP, z) ? ValleyLayout.blackPaving(x, z) : ValleyLayout.whitePaving(x, z));
            }
            edge(x, -1);
            edge(x, 1);
        }
        pier(-10, -1);
        pier(-10, 1);
        pier(10, -1);
        pier(10, 1);
        // Two lamps in the middle, one of each kind, for whoever gets that far
        post(0, -1, false);
        post(0, 1, true);
    }

    private static String stone(int x, int y, int z) {
        double g = 0.55 * Mason.patch(x, y, z, 2.5) + 0.45 * Mason.grain(x, y, z);
        if (isBlack(x, y, z)) {
            return g < 0.40 ? "deepslate_bricks" : g < 0.52 ? "cracked_deepslate_bricks" : g < 0.70 ? "polished_blackstone_bricks" : "cobbled_deepslate";
        }
        if (y < 2 && g < 0.45) {
            return "mossy_stone_bricks";
        }
        return g < 0.45 ? "stone_bricks" : g < 0.55 ? "andesite" : g < 0.68 ? "polished_andesite" : "diorite";
    }

    /** Parapet, and the ledge below it that throws a line of shadow along the whole bridge. */
    private void edge(int x, int side) {
        int z = side * RAIL;
        boolean black = isBlack(x, TOP, z);
        if (Math.abs(x) <= LONG - 1) {
            m.set(x, TOP - 1, z + side, Mason.stairs(black ? "polished_blackstone_brick_stairs" : "stone_brick_stairs", 0, -side, true));
        }
        m.set(x, TOP, z, black ? "polished_blackstone_brick_wall" : "stone_brick_wall");
    }

    /** Stands before the bank where the arch begins, and carries a lamp. */
    private void pier(int x, int side) {
        boolean black = x > 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int out = 1; out <= 2; out++) {
                int high = out == 1 ? TOP - 1 : TOP - 4;
                for (int y = -3; y <= high; y++) {
                    m.set(x + dx, y, side * (RAIL + out), stone(x + dx, y, side * (RAIL + out)));
                }
                for (int y = high + 1; y < TOP; y++) {
                    if (y == high + 1) {
                        m.set(x + dx, y, side * (RAIL + out), Mason.stairs(black ? "deepslate_brick_stairs" : "stone_brick_stairs", 0, -side, false));
                    }
                }
            }
            for (int y = TOP; y <= TOP + 1; y++) {
                m.set(x + dx, y, side * (RAIL + 1), y == TOP ? black ? "polished_blackstone" : "polished_diorite" : ValleyGrid.AIR);
                m.set(x + dx, y, side * RAIL, y == TOP ? black ? "polished_blackstone" : "polished_diorite" : ValleyGrid.AIR);
            }
        }
        int z = side * RAIL;
        String shaft = black ? "polished_blackstone_bricks" : "quartz_pillar[axis=y]";
        m.set(x, TOP + 1, z, shaft);
        m.set(x, TOP + 2, z, shaft);
        m.set(x, TOP + 3, z, black ? "obsidian" : "chiseled_quartz_block");
        m.set(x, TOP + 4, z, black ? "soul_lantern[hanging=false]" : "lantern[hanging=false]");
        for (int d = -1; d <= 1; d += 2) {
            m.set(x + d, TOP + 1, z, black ? "polished_blackstone_wall" : "diorite_wall");
        }
    }

    private void post(int x, int side, boolean black) {
        int z = side * RAIL;
        m.set(x, TOP, z, black ? "polished_blackstone" : "polished_diorite");
        m.set(x, TOP + 1, z, black ? "polished_blackstone_wall" : "diorite_wall");
        m.set(x, TOP + 2, z, black ? "soul_lantern[hanging=false]" : "lantern[hanging=false]");
    }
}
