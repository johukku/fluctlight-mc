package com.fluctlight.mc.core.village;

import com.fluctlight.mc.core.realm.RealmAtlas;

/**
 * The colour a village mends with, as cloth: the dye nearest to its yarn, and how broad the white stripes between are.
 * Sixteen yarns come down to eleven dyes, so it takes the stripes to tell two villages apart. It belongs on awnings,
 * curtains, the rims of wells and the pennants on the ridges, and nowhere else: a roof in the colour of the yarn would
 * change the warmth of the whole place.
 *
 * @param dye     one of the sixteen dyes of the game in their usual order
 * @param colour  blocks of colour in every stripe
 * @param white   blocks of white beside it
 */
public record VillageCloth(int dye, int colour, int white) {
    public static final int WHITE = 0;
    /** Yarns in the order of {@link RealmAtlas#villageStitchColor}, and the wool that comes closest in Lab. */
    private static final int[][] YARNS = {
            {0xE4572E, 1}, {0xF2A65A, 1}, {0xF6D743, 4}, {0x9BC53D, 5}, {0x3FA34D, 5}, {0x2FB7A3, 9}, {0x3CA7E0, 3}, {0x3F62D9, 11},
            {0x7D5BD0, 10}, {0xB54FC4, 2}, {0xE85D9E, 6}, {0xC9304C, 14}, {0x9C5F33, 12}, {0x7FD1F0, 3}, {0xB6E36A, 5}, {0xF08A8A, 6}};
    private static final int[][] STRIPES = {{1, 1}, {2, 1}, {1, 2}};

    /** @param settlementId see {@link RealmAtlas#settlementId} */
    public static VillageCloth of(long settlementId) {
        int yarn = RealmAtlas.villageStitchColor(settlementId);
        for (int i = 0; i < YARNS.length; i++) {
            if (YARNS[i][0] == yarn) {
                return of(i, (int) Math.floorMod((settlementId ^ settlementId >>> 31) * 0x9E3779B97F4A7C15L >>> 40, (long) STRIPES.length));
            }
        }
        throw new IllegalStateException("no cloth for the yarn " + Integer.toHexString(yarn));
    }

    /**
     * @param stitch which of the sixteen yarns
     * @param stripe 0 as broad as the white, 1 twice as broad, 2 half as broad
     */
    public static VillageCloth of(int stitch, int stripe) {
        int[] s = STRIPES[stripe];
        return new VillageCloth(YARNS[stitch][1], s[0], s[1]);
    }

    /** Dye of a stripe, so far along the cloth. */
    public int at(int along) {
        return Math.floorMod(along, colour + white) < colour ? dye : WHITE;
    }

    /** All yarns there are, as RGB. */
    static int yarns() {
        return YARNS.length;
    }

    static int yarn(int stitch) {
        return YARNS[stitch][0];
    }
}
