package com.fluctlight.mc.world.valley;

/**
 * The gate of the lamps: two slender towers with a lantern house between them, a wheel of light over an open passage,
 * and in the lee of the wall the stables of the warhorses.
 */
final class WhiteGate {
    private static final int F = ValleyLayout.HEIGHT;
    /** Middle of gatehouse and towers. */
    private static final int X = -38;
    private static final int TOWER_Z = 9;
    private static final int TOWER_TALL = 23;
    private static final int GATE_TALL = 16;
    private static final int WALL_TALL = 7;
    private static final int WALL_END = 24;

    private static final int STALL_BACK = -35;
    private static final int STALL_FRONT = -30;
    private static final int STALLS_FROM = 14;
    private static final int STALLS_TO = 26;

    private static final String GOLD = "gold_block";
    private static final String LIGHT = "glowstone";
    private static final String GLASS = "yellow_stained_glass";
    private static final String LEDGE = "smooth_quartz_slab[type=top]";
    private static final String CAP = "smooth_quartz_slab[type=bottom]";
    private static final String TRIM = "chiseled_quartz_block";

    private final Mason m;

    private WhiteGate(Mason m) {
        this.m = m;
    }

    static void build(Mason m) {
        WhiteGate g = new WhiteGate(m);
        g.wall(-1);
        g.wall(1);
        g.gatehouse();
        g.tower(-TOWER_Z);
        g.tower(TOWER_Z);
        g.lanternHouse();
        g.turret(-WALL_END);
        g.stables();
        g.turret(WALL_END);
        g.court();
    }

    /** Weathered at the foot, clean at the top. */
    private static String stone(int x, int y, int z) {
        double g = 0.6 * Mason.patch(x, y, z, 3.0) + 0.4 * Mason.grain(x, y, z);
        int up = y - F;
        if (up < 2) {
            return g < 0.35 ? "diorite" : g < 0.62 ? "polished_diorite" : g < 0.72 ? "mossy_stone_bricks" : "calcite";
        }
        if (up < 6 && g < 0.24) {
            return "diorite";
        }
        return g < 0.40 ? "calcite" : g < 0.56 ? "smooth_quartz" : g < 0.62 ? "polished_diorite" : "quartz_bricks";
    }

    private static boolean isOctagon(int dx, int dz, int r) {
        int a = Math.abs(dx);
        int b = Math.abs(dz);
        return a <= r && b <= r && a + b <= r + (r + 1) / 2;
    }

    private void disc(int cx, int y, int cz, int r, Mason.Stone stone) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (isOctagon(dx, dz, r)) {
                    m.set(cx + dx, y, cz + dz, stone.at(cx + dx, y, cz + dz));
                }
            }
        }
    }

    /** Only where it stands out beyond what is there. */
    private void ledge(int cx, int y, int cz, int r, String state) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (isOctagon(dx, dz, r) && !isOctagon(dx, dz, r - 1) && ValleyGrid.isAir(m.grid.at(cx + dx, y, cz + dz))) {
                    m.set(cx + dx, y, cz + dz, state);
                }
            }
        }
    }

    // ---- Towers ---------------------------------------------------------------------------------------

    private void tower(int cz) {
        for (int y = F; y < F + TOWER_TALL; y++) {
            disc(X, y, cz, y < F + 2 ? 5 : 4, WhiteGate::stone);
        }
        ledge(X, F + 2, cz, 5, "polished_diorite_slab[type=bottom]");
        ledge(X, F + 9, cz, 5, LEDGE);
        disc(X, F + 20, cz, 4, (x, y, z) -> GOLD);
        for (int i = 0; i < 4; i++) {
            int dx = i == 0 ? 1 : i == 1 ? -1 : 0;
            int dz = i == 2 ? 1 : i == 3 ? -1 : 0;
            window(X + dx * 4, F + 4, cz + dz * 4, dx, dz, 3);
            window(X + dx * 4, F + 12, cz + dz * 4, dx, dz, 5);
        }
        // The gallery under the roof
        disc(X, F + 22, cz, 5, (x, y, z) -> Mason.grain(x, y, z) < 0.5 ? "smooth_quartz" : TRIM);
        ledge(X, F + 21, cz, 5, LEDGE);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (isOctagon(dx, dz, 5) && !isOctagon(dx, dz, 4)) {
                    boolean merlon = (dx + dz & 1) == 0;
                    m.set(X + dx, F + 23, cz + dz, merlon ? "quartz_bricks" : CAP);
                    if (merlon) {
                        m.set(X + dx, F + 24, cz + dz, CAP);
                    }
                }
            }
        }
        int[] roof = {3, 3, 3, 3, 3, 2, 2, 2, 1, 1, 1, 0};
        for (int i = 0; i < roof.length; i++) {
            int y = F + 23 + i;
            boolean open = i == 1 || i == 2;
            disc(X, y, cz, roof[i], (x, yy, z) -> open ? LIGHT : Mason.grain(x, yy, z) < 0.3 ? "calcite" : "smooth_quartz");
            if (open) {
                // Light between slim posts
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        if (isOctagon(dx, dz, 3) && !isOctagon(dx, dz, 2)) {
                            m.set(X + dx, y, cz + dz, Math.abs(dx) == 3 && dz == 0 || dx == 0 && Math.abs(dz) == 3 ? GLASS : "quartz_pillar[axis=y]");
                        }
                    }
                }
            }
        }
        ledge(X, F + 26, cz, 4, LEDGE);
        m.set(X, F + 35, cz, GOLD);
        m.set(X, F + 36, cz, GOLD);
        m.set(X, F + 37, cz, "lightning_rod[facing=up]");
    }

    /** A slit with light behind it, and something to throw a shadow over it. */
    private void window(int x, int y, int z, int dx, int dz, int tall) {
        for (int i = 0; i < tall; i++) {
            m.set(x, y + i, z, "yellow_stained_glass_pane");
            m.set(x - dx, y + i, z - dz, LIGHT);
        }
        if (ValleyGrid.isAir(m.grid.at(x + dx, y - 1, z + dz))) {
            m.set(x + dx, y - 1, z + dz, Mason.stairs("smooth_quartz_stairs", -dx, -dz, true));
        }
        if (ValleyGrid.isAir(m.grid.at(x + dx, y + tall, z + dz))) {
            m.set(x + dx, y + tall, z + dz, CAP);
        }
    }

    // ---- The passage ----------------------------------------------------------------------------------

    /** Height of the vault over the way, by the distance from its middle. */
    private static int vault(int z) {
        return switch (Math.abs(z)) {
            case 0, 1 -> 8;
            case 2 -> 7;
            default -> 6;
        };
    }

    private void gatehouse() {
        for (int x = X - 3; x <= X + 3; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = F; y < F + GATE_TALL; y++) {
                    boolean open = Math.abs(z) <= 3 && y < F + vault(z);
                    m.set(x, y, z, open ? ValleyGrid.AIR : stone(x, y, z));
                }
                if (Math.abs(z) == 2 || Math.abs(z) == 3) {
                    m.set(x, F + vault(z), z, Mason.stairs("smooth_quartz_stairs", 0, Integer.signum(z), true));
                }
                m.set(x, F - 1, z, ValleyLayout.whitePaving(x, z));
            }
        }
        for (int x = X - 2; x <= X + 2; x += 2) {
            m.set(x, F + 7, 0, "lantern[hanging=true]");
        }
        for (int face = -1; face <= 1; face += 2) {
            int x = X + 3 * face;
            // Frame of the way in, one step out
            for (int side = -1; side <= 1; side += 2) {
                m.box(x + face, F, side * 4, x + face, F + 6, side * 4, "quartz_pillar[axis=y]");
                m.set(x + face, F + 7, side * 4, TRIM);
                m.set(x + face, F + 7, side * 3, Mason.stairs("quartz_stairs", 0, side, true));
                m.set(x + face, F + 8, side * 3, "quartz_bricks");
                m.set(x + face, F + 8, side * 4, Mason.stairs("quartz_stairs", 0, -side, false));
            }
            for (int z = -2; z <= 2; z++) {
                m.set(x + face, F + 8, z, z == 0 ? GOLD : TRIM);
            }
            wheel(x, face);
            for (int z = -5; z <= 5; z++) {
                m.set(x + face, F + GATE_TALL - 1, z, (z & 1) == 0 ? GOLD : TRIM);
                m.set(x + face, F + GATE_TALL - 2, z, Mason.stairs("quartz_stairs", -face, 0, true));
                m.set(x + face, F + GATE_TALL, z, (z & 1) == 0 ? "quartz_bricks" : CAP);
                if ((z & 1) == 0) {
                    m.set(x + face, F + GATE_TALL + 1, z, CAP);
                }
            }
        }
    }

    /** The wheel of the lamp, seven blocks across: white spokes in a rim of gold, and light between them. */
    private void wheel(int x, int face) {
        int cy = F + 11;
        for (int z = -3; z <= 3; z++) {
            for (int dy = -3; dy <= 3; dy++) {
                double r = Math.sqrt(z * z + dy * dy);
                if (r > 3.3 || cy + dy > F + GATE_TALL - 3) {
                    continue;
                }
                boolean rim = r > 2.6;
                boolean spoke = z == 0 || dy == 0 || Math.abs(z) == Math.abs(dy);
                m.set(x, cy + dy, z, rim || r < 0.5 ? GOLD : spoke ? "smooth_quartz" : GLASS);
                m.set(x - face, cy + dy, z, LIGHT);
            }
        }
    }

    /** A lantern as large as a house, between the towers and lower than they are. */
    private void lanternHouse() {
        int y = F + GATE_TALL;
        m.box(X - 3, y, -3, X + 3, y, 3, WhiteGate::stone);
        m.box(X - 2, y + 1, -2, X + 2, y + 1, 2, "smooth_quartz");
        for (int dx = -2; dx <= 2; dx += 4) {
            for (int dz = -2; dz <= 2; dz += 4) {
                m.box(X + dx, y + 2, dz, X + dx, y + 5, dz, "quartz_pillar[axis=y]");
            }
        }
        m.box(X - 1, y + 2, -1, X + 1, y + 5, 1, GLASS);
        m.box(X, y + 2, 0, X, y + 5, 0, LIGHT);
        m.box(X - 1, y + 2, -1, X + 1, y + 2, 1, GOLD);
        m.box(X - 3, y + 6, -3, X + 3, y + 6, 3, LEDGE);
        m.box(X - 2, y + 6, -2, X + 2, y + 6, 2, "smooth_quartz");
        m.box(X - 2, y + 7, -2, X + 2, y + 7, 2, "calcite");
        m.box(X - 1, y + 8, -1, X + 1, y + 9, 1, "smooth_quartz");
        m.box(X, y + 10, 0, X, y + 11, 0, GOLD);
        m.set(X, y + 12, 0, "lightning_rod[facing=up]");
    }

    // ---- Walls ----------------------------------------------------------------------------------------

    private void wall(int side) {
        for (int far = 12; far <= WALL_END; far++) {
            int z = side * far;
            for (int x = X - 2; x <= X + 2; x++) {
                for (int y = F; y < F + WALL_TALL; y++) {
                    m.set(x, y, z, stone(x, y, z));
                }
            }
            for (int face = -1; face <= 1; face += 2) {
                int x = X + 2 * face;
                boolean merlon = far % 3 != 0;
                m.set(x + face, F + WALL_TALL - 1, z, Mason.stairs("smooth_quartz_stairs", -face, 0, true));
                m.set(x + face, F + WALL_TALL, z, "quartz_bricks");
                m.set(x + face, F + WALL_TALL + 1, z, merlon ? "quartz_bricks" : CAP);
                if (merlon) {
                    m.set(x + face, F + WALL_TALL + 2, z, CAP);
                }
                m.set(x, F + WALL_TALL, z, "polished_diorite_slab[type=bottom]");
                boolean stalls = face > 0 && side > 0;
                if (far % 5 == 1 && !stalls) {
                    m.box(x + face, F, z, x + face, F + 4, z, WhiteGate::stone);
                    m.set(x + face, F + 5, z, Mason.stairs("smooth_quartz_stairs", -face, 0, false));
                    m.set(x + 2 * face, F, z, "polished_diorite");
                    m.set(x + 2 * face, F + 1, z, Mason.stairs("polished_diorite_stairs", -face, 0, false));
                }
            }
        }
    }

    private void turret(int cz) {
        for (int y = F; y < F + 11; y++) {
            disc(X, y, cz, 3, WhiteGate::stone);
        }
        ledge(X, F + 10, cz, 4, LEDGE);
        disc(X, F + 11, cz, 3, (x, y, z) -> GOLD);
        disc(X, F + 12, cz, 3, (x, y, z) -> "smooth_quartz");
        disc(X, F + 13, cz, 2, (x, y, z) -> "calcite");
        disc(X, F + 14, cz, 2, (x, y, z) -> "smooth_quartz");
        disc(X, F + 15, cz, 1, (x, y, z) -> "smooth_quartz");
        disc(X, F + 16, cz, 1, (x, y, z) -> "calcite");
        m.set(X, F + 17, cz, GOLD);
        m.set(X, F + 18, cz, "lightning_rod[facing=up]");
        window(X + 3, F + 4, cz, 1, 0, 3);
        window(X - 3, F + 4, cz, -1, 0, 3);
        window(X, F + 4, cz + 3 * Integer.signum(cz), 0, Integer.signum(cz), 3);
    }

    // ---- The stables ----------------------------------------------------------------------------------

    /** Four stalls under one roof that leans against the wall. */
    private void stables() {
        for (int z = STALLS_FROM; z <= STALLS_TO; z++) {
            boolean divider = (z - STALLS_FROM) % 3 == 0;
            boolean end = z == STALLS_FROM || z == STALLS_TO;
            for (int x = STALL_BACK; x <= STALL_FRONT; x++) {
                int up = STALL_FRONT + 1 - x;
                int roof = F + 4 + (up + 1) / 2;
                m.set(x, F - 1, z, divider ? "polished_diorite" : Mason.grain(x, 0, z) < 0.6 ? "packed_mud" : "coarse_dirt");
                if (end) {
                    m.box(x, F, z, x, x == STALL_BACK ? F + 5 : roof - 1, z, x == STALL_BACK || x == STALL_FRONT ? "stripped_birch_log[axis=y]" : "birch_planks");
                } else if (divider) {
                    m.set(x, F, z, "birch_planks");
                    m.set(x, F + 1, z, "birch_fence");
                }
            }
            for (int x = STALL_BACK + 1; x <= STALL_FRONT + 1; x++) {
                int up = STALL_FRONT + 1 - x;
                String half = up % 2 == 1 ? "bottom" : end && up > 0 ? "double" : "top";
                m.set(x, F + 4 + (up + 1) / 2, z, "waxed_cut_copper_slab[type=" + half + "]");
            }
            if (divider) {
                m.box(STALL_FRONT, F, z, STALL_FRONT, F + 3, z, "stripped_birch_log[axis=y]");
            }
            m.set(STALL_FRONT, F + 4, z, "stripped_birch_log[axis=z]");
            if (end) {
                continue;
            }
            int in = (z - STALLS_FROM) % 3;
            if (divider) {
                m.set(STALL_FRONT + 1, F + 3, z, "birch_fence");
                m.set(STALL_FRONT + 1, F + 2, z, "lantern[hanging=true]");
            } else {
                m.set(STALL_BACK, F, z, in == 1 ? "hay_block[axis=y]" : "water_cauldron[level=3]");
                if (in == 1 && z > 18) {
                    m.set(STALL_BACK, F + 1, z, "hay_block[axis=x]");
                }
                if (z >= 21) {
                    m.set(STALL_FRONT, F, z, "birch_fence_gate[facing=east,in_wall=false,open=false]");
                }
            }
        }
        m.box(STALL_FRONT + 2, F, STALLS_TO, STALL_FRONT + 2, F, STALLS_TO - 1, "hay_block[axis=z]");
        m.set(STALL_FRONT + 2, F + 1, STALLS_TO, "hay_block[axis=y]");
    }

    /** Lamps along the way to the bridge. */
    private void court() {
        for (int x = -30; x <= -20; x += 10) {
            for (int side = -1; side <= 1; side += 2) {
                int z = side * 10;
                m.set(x, F - 1, z, "polished_diorite");
                m.set(x, F, z, TRIM);
                m.box(x, F + 1, z, x, F + 2, z, "diorite_wall");
                m.set(x, F + 3, z, GOLD);
                m.set(x, F + 4, z, "lantern[hanging=false]");
            }
        }
    }
}
