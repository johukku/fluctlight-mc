package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;

/**
 * Roofs as heights over a floor plan. What is under the tiles is filled: nobody gets up there, and nobody has to draw a
 * loft that is never seen.
 */
final class Roof {
    /** Height of the tiles above the eaves, by how far one has come in from each of the four edges. */
    @FunctionalInterface
    interface Profile {
        int at(int west, int east, int north, int south);
    }

    /** The eaves run along the street. */
    static final Profile EAVES = (w, e, n, s) -> Math.min(n, s);
    /** The gable looks into the street. */
    static final Profile GABLE = (w, e, n, s) -> Math.min(w, e);
    static final Profile HIP = (w, e, n, s) -> Math.min(Math.min(w, e), Math.min(n, s));
    /** Steep as far as somebody might live behind it, and nearly flat above that. */
    static final Profile MANSARD = (w, e, n, s) -> {
        int in = Math.min(n, s);
        return in < 3 ? 2 * in : Math.min(6, 4 + (in - 1) / 2);
    };
    /** A point, three times as steep as an ordinary roof. */
    static final Profile SPIRE = (w, e, n, s) -> 3 * Math.min(Math.min(w, e), Math.min(n, s));

    private Roof() {
    }

    /** One gable in the middle of a long front, so many blocks wide to either side, in front of whatever is behind it. */
    static Profile dormered(Profile behind, int from, int half) {
        return (w, e, n, s) -> Math.max(behind.at(w, e, n, s), n > 1 ? half - Math.abs(w - from) : 0);
    }

    /**
     * @param x0   first and last row of tiles, eaves included, as all the others
     * @param eave height of the lowest row
     * @param west whether the roof ends there in the open, with a board along its edge; else the next house begins
     * @param sharp whole beams along the ridge instead of half ones
     * @return height of the highest row
     */
    static int lay(Craft c, Profile p, BlockRole tiles, BlockRole gable, int x0, int z0, int x1, int z1, int eave, boolean west, boolean east, boolean sharp) {
        return lay(c, p, tiles, gable, BlockRole.RIDGE, x0, z0, x1, z1, eave, west, east, sharp);
    }

    /** @param verge along the ridge and along the edges of the roof */
    static int lay(Craft c, Profile p, BlockRole tiles, BlockRole gable, BlockRole verge, int x0, int z0, int x1, int z1, int eave, boolean west, boolean east, boolean sharp) {
        int wide = x1 - x0 + 1;
        int deep = z1 - z0 + 1;
        int[][] h = new int[wide + 2][deep + 2];
        int top = eave;
        for (int i = 0; i < wide + 2; i++) {
            for (int j = 0; j < deep + 2; j++) {
                boolean in = i > 0 && j > 0 && i <= wide && j <= deep;
                h[i][j] = in ? eave + p.at(i - 1, wide - i, j - 1, deep - j) : eave - 1;
                top = Math.max(top, h[i][j]);
            }
        }
        int ridge = top;
        for (int i = 1; i <= wide; i++) {
            for (int j = 1; j <= deep; j++) {
                int x = x0 + i - 1;
                int z = z0 + j - 1;
                int y = h[i][j];
                int low = Math.min(Math.min(at(h, i - 1, j, y), at(h, i + 1, j, y)), Math.min(at(h, i, j - 1, y), at(h, i, j + 1, y)));
                boolean edge = i == 1 && west || i == wide && east;
                boolean out = edge || j == 1 || j == deep;
                if (!out) {
                    boolean wall = i == 1 || i == wide || i == 2 && west || i == wide - 1 && east || j == 2 || j == deep - 1;
                    if (y > eave) {
                        c.set(wall ? gable : BlockRole.STREAK, x, eave, z, x, y - 1, z);
                    }
                }
                if (low < y - 1 && !edge && !(i == 1 || i == wide)) {
                    c.set(tiles, x, Math.max(eave, low + 1), z, x, y - 1, z);
                }
                BlockShape shape = null;
                if (i > 1 && h[i - 1][j] > y) {
                    shape = BlockShape.stair(-1, 0);
                } else if (i < wide && h[i + 1][j] > y) {
                    shape = BlockShape.stair(1, 0);
                }
                // On a hip the longer side decides, and that is the one along the street
                if (j > 1 && h[i][j - 1] > y) {
                    shape = BlockShape.stair(0, -1);
                } else if (j < deep && h[i][j + 1] > y) {
                    shape = BlockShape.stair(0, 1);
                }
                boolean crown = shape == null;
                if (crown && y < ridge && (at(h, i - 1, j - 1, y) > y || at(h, i + 1, j - 1, y) > y || at(h, i - 1, j + 1, y) > y || at(h, i + 1, j + 1, y) > y)) {
                    // Where two slopes meet, half a tile
                    shape = BlockShape.SLAB_BOTTOM;
                    crown = false;
                }
                c.set(edge || crown && y == ridge ? verge : tiles, crown ? y == ridge && !sharp ? BlockShape.SLAB_BOTTOM : BlockShape.FULL : shape, x, y, z);
                if (edge && (shape == BlockShape.STAIR_NORTH || shape == BlockShape.STAIR_SOUTH) && y > eave && low < y - 1) {
                    c.set(verge, x, low + 1, z, x, y - 1, z);
                }
            }
        }
        return top;
    }

    private static int at(int[][] h, int i, int j, int otherwise) {
        return i < 1 || j < 1 || i > h.length - 2 || j > h[0].length - 2 ? otherwise : h[i][j];
    }

    /** A chimney through the tiles; whoever has a fire below sends smoke up. */
    static void chimney(Craft c, int x, int z, int from, int top, boolean smokes) {
        c.set(BlockRole.RECESS, x, from, z, x, top, z);
        c.set(BlockRole.TRIM, x, top, z);
        if (smokes) {
            c.put(com.fluctlight.mc.core.arch.FixtureKind.CAMPFIRE, x, top + 1, z);
        } else {
            c.set(BlockRole.TRIM, BlockShape.SLAB_BOTTOM, x, top + 1, z);
        }
    }
}
