package com.fluctlight.mc.world.valley;

/**
 * The iron gate: two bastions that lean back from whoever comes, a low keep between them with two red eyes over the
 * raised portcullis, and horns. Nothing here is slender, and nothing is lit that does not have to be.
 */
final class BlackGate {
    private static final int F = ValleyLayout.HEIGHT;
    private static final int X = 39;
    private static final int BASTION_Z = 12;
    private static final int BASTION_TALL = 12;
    private static final int KEEP_TALL = 13;
    private static final int WALL_TALL = 6;
    private static final int WALL_END = 24;

    private static final String BRICK_STAIRS = "polished_blackstone_brick_stairs";
    private static final String TILE_STAIRS = "deepslate_tile_stairs";
    private static final String GLOW = "shroomlight";
    private static final String EYE = "red_stained_glass";
    private static final String SPIKE = "blackstone_wall";

    private final Mason m;

    private BlackGate(Mason m) {
        this.m = m;
    }

    static void build(Mason m) {
        BlackGate g = new BlackGate(m);
        g.wall(-1);
        g.wall(1);
        g.keep();
        g.bastion(-BASTION_Z);
        g.bastion(BASTION_Z);
        g.horns();
        g.endTower(-WALL_END);
        g.endTower(WALL_END);
        g.court();
    }

    private static String stone(int x, int y, int z) {
        double g = 0.6 * Mason.patch(x, y, z, 3.0) + 0.4 * Mason.grain(x, y, z);
        int up = y - F;
        if (up < 2) {
            return g < 0.40 ? "obsidian" : g < 0.46 ? "crying_obsidian" : g < 0.70 ? "polished_deepslate" : "blackstone";
        }
        return g < 0.36 ? "polished_blackstone_bricks" : g < 0.45 ? "cracked_polished_blackstone_bricks" : g < 0.60 ? "deepslate_bricks"
                : g < 0.72 ? "deepslate_tiles" : g < 0.82 ? "blackstone" : "polished_deepslate";
    }

    private void layer(int cx, int cz, int r, int y, Mason.Stone stone) {
        m.box(cx - r, y, cz - r, cx + r, y, cz + r, stone);
    }

    /** What the wall steps back by lies as a slope upon the step. */
    private void slope(int cx, int cz, int r, int y, boolean upsideDown) {
        String block = (y & 1) == 0 ? TILE_STAIRS : BRICK_STAIRS;
        for (int i = -r; i <= r; i++) {
            boolean corner = Math.abs(i) == r;
            put(cx + r, y, cz + i, corner ? cornerStone(upsideDown) : Mason.stairs(block, -1, 0, upsideDown));
            put(cx - r, y, cz + i, corner ? cornerStone(upsideDown) : Mason.stairs(block, 1, 0, upsideDown));
            if (!corner) {
                put(cx + i, y, cz + r, Mason.stairs(block, 0, -1, upsideDown));
                put(cx + i, y, cz - r, Mason.stairs(block, 0, 1, upsideDown));
            }
        }
    }

    private static String cornerStone(boolean upsideDown) {
        return "polished_blackstone_brick_slab[type=" + (upsideDown ? "top" : "bottom") + "]";
    }

    private void put(int x, int y, int z, String state) {
        if (ValleyGrid.isAir(m.grid.at(x, y, z))) {
            m.set(x, y, z, state);
        }
    }

    // ---- Bastions -------------------------------------------------------------------------------------

    private static int half(int up) {
        return up < 4 ? 6 : up < 8 ? 5 : 4;
    }

    private void bastion(int cz) {
        for (int up = 0; up < BASTION_TALL; up++) {
            layer(X, cz, half(up), F + up, BlackGate::stone);
        }
        slope(X, cz, 6, F + 4, false);
        slope(X, cz, 5, F + 8, false);
        // The crown hangs over
        slope(X, cz, 5, F + BASTION_TALL - 1, true);
        layer(X, cz, 5, F + BASTION_TALL, (x, y, z) -> Mason.grain(x, y, z) < 0.35 ? "obsidian" : "polished_blackstone_bricks");
        for (int i = -5; i <= 5; i++) {
            boolean merlon = Math.abs(i) != 2 && i != 0;
            for (int side = -1; side <= 1; side += 2) {
                for (int up = 1; up <= (merlon ? 2 : 1); up++) {
                    m.set(X + 5 * side, F + BASTION_TALL + up, cz + i, merlon ? "polished_blackstone_bricks" : "polished_blackstone_brick_slab[type=bottom]");
                    m.set(X + i, F + BASTION_TALL + up, cz + 5 * side, merlon ? "polished_blackstone_bricks" : "polished_blackstone_brick_slab[type=bottom]");
                }
            }
        }
        for (int dx = -5; dx <= 5; dx += 10) {
            for (int dz = -5; dz <= 5; dz += 10) {
                m.set(X + dx, F + BASTION_TALL + 3, cz + dz, "obsidian");
                m.box(X + dx, F + BASTION_TALL + 4, cz + dz, X + dx, F + BASTION_TALL + 5, cz + dz, SPIKE);
            }
        }
        layer(X, cz, 1, F + BASTION_TALL + 1, (x, y, z) -> "polished_blackstone");
        m.set(X, F + BASTION_TALL + 2, cz, "soul_soil");
        m.set(X, F + BASTION_TALL + 3, cz, "soul_fire");
        for (int face = -1; face <= 1; face += 2) {
            // Slits, too narrow to look out of
            for (int dz = -3; dz <= 3; dz += 6) {
                m.box(X + 4 * face, F + 9, cz + dz, X + 4 * face, F + 10, cz + dz, EYE);
                m.box(X + 3 * face, F + 9, cz + dz, X + 3 * face, F + 10, cz + dz, GLOW);
            }
            strip(cz, face);
        }
    }

    /** Red cloth, or what looks like it, down the front of the bastion. It ends where it was torn. */
    private void strip(int cz, int face) {
        for (int dz = -1; dz <= 1; dz++) {
            int torn = dz == 0 ? 1 : 3 + (int) (Mason.grain(cz, dz, face) * 2.0);
            for (int up = torn; up < BASTION_TALL; up++) {
                if (up == 4 || up == 8) {
                    m.set(X + face * half(up - 1), F + up, cz + dz, "red_nether_brick_slab[type=bottom]");
                }
                m.set(X + face * half(up), F + up, cz + dz, dz == 0 && up % 4 == 2 ? "crimson_planks" : Mason.grain(cz + dz, up, face) < 0.35
                        ? "red_nether_bricks" : "red_wool");
            }
        }
    }

    // ---- The keep and the way through it --------------------------------------------------------------

    private void keep() {
        for (int x = X - 5; x <= X + 5; x++) {
            for (int z = -6; z <= 6; z++) {
                for (int up = 0; up < KEEP_TALL; up++) {
                    boolean open = Math.abs(z) <= 3 && up < 8;
                    m.set(x, F + up, z, open ? ValleyGrid.AIR : stone(x, F + up, z));
                }
                if (Math.abs(z) == 3) {
                    m.set(x, F + 7, z, Mason.stairs(BRICK_STAIRS, 0, Integer.signum(z), true));
                }
                m.set(x, F - 1, z, ValleyLayout.blackPaving(x, z));
            }
        }
        m.set(X, F + 7, 0, "soul_lantern[hanging=true]");
        m.set(X + 3, F + 7, 0, "soul_lantern[hanging=true]");
        for (int face = -1; face <= 1; face += 2) {
            int x = X + 5 * face;
            for (int z = -3; z <= 3; z++) {
                // Raised, but its teeth still show
                m.box(x - face, F + ((z & 1) == 0 ? 5 : 4), z, x - face, F + 7, z, "iron_bars");
            }
            for (int side = -1; side <= 1; side += 2) {
                m.box(x + face, F, side * 4, x + face, F + 7, side * 5, (xx, y, z) -> Mason.grain(xx, y, z) < 0.4 ? "obsidian" : "polished_blackstone");
                m.box(x + 2 * face, F, side * 4, x + 2 * face, F + 1, side * 5, "polished_deepslate");
                m.set(x + 2 * face, F + 2, side * 4, Mason.stairs(TILE_STAIRS, -face, 0, false));
                m.set(x + 2 * face, F + 2, side * 5, Mason.stairs(TILE_STAIRS, -face, 0, false));
                // The eyes
                for (int i = 1; i <= 3; i++) {
                    int y = F + 9 + (i + 1) / 2;
                    m.set(x, y, side * i, EYE);
                    m.set(x - face, y, side * i, GLOW);
                }
            }
            for (int z = -5; z <= 5; z++) {
                m.set(x + face, F + 8, z, Math.abs(z) == 5 ? "obsidian" : "chiseled_polished_blackstone");
                m.set(x + face, F + 9, z, Mason.stairs(BRICK_STAIRS, -face, 0, false));
                m.set(x + face, F + KEEP_TALL - 1, z, Mason.stairs(BRICK_STAIRS, -face, 0, true));
                m.set(x + face, F + KEEP_TALL, z, "polished_blackstone_bricks");
                if (Math.abs(z) % 3 != 1) {
                    m.set(x + face, F + KEEP_TALL + 1, z, "polished_blackstone_bricks");
                }
            }
        }
        m.box(X - 5, F + KEEP_TALL, -5, X + 5, F + KEEP_TALL, 5, BlackGate::stone);
        m.box(X - 3, F + KEEP_TALL + 1, -4, X + 3, F + KEEP_TALL + 3, 4, BlackGate::stone);
        for (int z = -4; z <= 4; z++) {
            put(X - 4, F + KEEP_TALL + 1, z, Mason.stairs(TILE_STAIRS, 1, 0, false));
            put(X + 4, F + KEEP_TALL + 1, z, Mason.stairs(TILE_STAIRS, -1, 0, false));
            m.set(X - 3, F + KEEP_TALL + 4, z, Mason.stairs(TILE_STAIRS, 1, 0, false));
            m.set(X + 3, F + KEEP_TALL + 4, z, Mason.stairs(TILE_STAIRS, -1, 0, false));
        }
        m.box(X - 2, F + KEEP_TALL + 4, -4, X + 2, F + KEEP_TALL + 4, 4, BlackGate::stone);
    }

    /** Two of them, bent outward and up again. They are what one sees first of the iron gate. */
    private void horns() {
        int y = F + KEEP_TALL + 5;
        for (int side = -1; side <= 1; side += 2) {
            m.box(X - 1, y - 1, side * 4, X + 1, y, side * 4, "obsidian");
            m.box(X - 1, y, side * 5, X + 1, y + 1, side * 5, "obsidian");
            m.box(X - 1, y + 1, side * 6, X, y + 2, side * 6, "obsidian");
            m.box(X, y + 2, side * 7, X, y + 4, side * 7, "obsidian");
            m.box(X, y + 4, side * 8, X, y + 6, side * 8, "blackstone");
            m.box(X, y + 7, side * 8, X, y + 8, side * 8, SPIKE);
        }
    }

    // ---- Walls ----------------------------------------------------------------------------------------

    private void wall(int side) {
        for (int far = 16; far <= WALL_END; far++) {
            int z = side * far;
            for (int up = 0; up < WALL_TALL; up++) {
                int r = up < 3 ? 4 : 3;
                for (int x = X - r; x <= X + r; x++) {
                    m.set(x, F + up, z, stone(x, F + up, z));
                }
            }
            for (int face = -1; face <= 1; face += 2) {
                m.set(X + 4 * face, F + 3, z, Mason.stairs(TILE_STAIRS, -face, 0, false));
                m.set(X + 4 * face, F + WALL_TALL - 1, z, Mason.stairs(BRICK_STAIRS, -face, 0, true));
                m.set(X + 4 * face, F + WALL_TALL, z, "polished_blackstone_bricks");
                boolean merlon = far % 3 != 1;
                m.set(X + 4 * face, F + WALL_TALL + 1, z, merlon ? "blackstone" : "polished_blackstone_brick_slab[type=bottom]");
                if (far % 3 == 2) {
                    m.box(X + 4 * face, F + WALL_TALL + 2, z, X + 4 * face, F + WALL_TALL + 3, z, SPIKE);
                }
                m.set(X + 3 * face, F + WALL_TALL, z, "blackstone_slab[type=bottom]");
            }
        }
    }

    private void endTower(int cz) {
        for (int up = 0; up < 9; up++) {
            layer(X, cz, up < 4 ? 5 - (Math.abs(cz) + 5 > 28 ? 1 : 0) : 3, F + up, BlackGate::stone);
        }
        slope(X, cz, 4, F + 4, false);
        slope(X, cz, 4, F + 8, true);
        layer(X, cz, 4, F + 9, (x, y, z) -> "polished_blackstone_bricks");
        for (int i = -4; i <= 4; i += 2) {
            for (int side = -1; side <= 1; side += 2) {
                m.set(X + 4 * side, F + 10, cz + i, "blackstone");
                m.set(X + i, F + 10, cz + 4 * side, "blackstone");
            }
        }
        for (int dx = -4; dx <= 4; dx += 8) {
            for (int dz = -4; dz <= 4; dz += 8) {
                m.box(X + dx, F + 11, cz + dz, X + dx, F + 12, cz + dz, SPIKE);
            }
        }
        for (int face = -1; face <= 1; face += 2) {
            m.box(X + 3 * face, F + 5, cz, X + 3 * face, F + 6, cz, EYE);
            m.box(X + 2 * face, F + 5, cz, X + 2 * face, F + 6, cz, GLOW);
        }
    }

    /** Fire bowls along the way to the bridge. */
    private void court() {
        for (int x = 20; x <= 30; x += 10) {
            for (int side = -1; side <= 1; side += 2) {
                int z = side * 10;
                m.set(x, F - 1, z, "polished_deepslate");
                m.set(x, F, z, "polished_blackstone");
                m.set(x, F + 1, z, "polished_blackstone_wall");
                m.set(x, F + 2, z, "soul_soil");
                m.set(x, F + 3, z, "soul_fire");
            }
        }
    }
}
