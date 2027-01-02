package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;

/**
 * Who lives in the great gate of the white nation, and what they have left lying about. In every room something is half
 * done, something belongs to one person alone, and the floor is worn where everybody walks.
 *
 * All rooms are drawn from the middle of their tower: the front toward the enemy is where z is 10, the stairs are behind
 * z = -2 between x = -6 and 1, and the door of the stable to the road is where x is -11.
 */
final class WhiteRooms {
    // The dyes of the game
    private static final int ORANGE = 1;
    private static final int LIGHT_BLUE = 3;
    private static final int YELLOW = 4;
    private static final int PINK = 6;
    private static final int PURPLE = 10;
    private static final int BLUE = 11;
    private static final int BROWN = 12;
    private static final int STALL = 5;

    private WhiteRooms() {
    }

    /** A lamp on so many links of chain below a ceiling, which begins at that height. */
    private static void hang(Draft d, int x, int ceiling, int z, int links) {
        for (int i = 1; i <= links; i++) {
            d.furnish(FixtureKind.CHAIN, x, ceiling - i, z, Side.SOUTH);
        }
        d.furnish(FixtureKind.HANGING_LANTERN, x, ceiling - links - 1, z, Side.SOUTH);
    }

    /** Two blocks wide, where the stone has gone smooth. */
    private static void worn(Draft d, int x0, int z0, int x1, int z1) {
        d.paint(new Box(x0, -1, z0, x1, 0, z1), BlockRole.ROAD);
    }

    // ---- The stable -----------------------------------------------------------------------------------

    /** Four stalls along the front. Seven blocks behind them stay free: that is the way from the road to the city. */
    static void stable(Draft t) {
        t.paint(new Box(-10, -1, 5, 11, 0, 10), BlockRole.EARTH);
        worn(t, -11, 3, 5, 5);
        worn(t, 5, -2, 7, 5);
        int[] village = {ORANGE, BLUE, PINK, PURPLE};
        for (int i = 0; i < 4; i++) {
            int a = -10 + STALL * i;
            boolean away = i == 2;
            partition(t, a);
            // The name of the village the rider is from stays on the post, whether the horse is there or not
            t.furnish(FixtureKind.CARPET, a, 2, 5, Side.NORTH, village[i]);
            t.furnish(FixtureKind.WATER_CAULDRON, a + 1, 0, 8, Side.NORTH);
            t.furnish(away ? FixtureKind.COMPOSTER : FixtureKind.HAY, a + 4, 0, 8, Side.NORTH);
            if (!away) {
                for (int x = a + 1; x <= a + 4; x++) {
                    t.furnish(x == a + 1 ? FixtureKind.FENCE : FixtureKind.GATE, x, 0, 5, Side.NORTH);
                }
            }
            if (i == 1 || i == 3) {
                t.furnish(FixtureKind.WARHORSE, a + 2, 0, 7, Side.NORTH);
            }
        }
        partition(t, 10);
        // Out on the road: an open stall, and what was being done there when the horn blew
        t.furnish(FixtureKind.CARPET, 2, 0, 7, Side.NORTH, BROWN);
        t.furnish(FixtureKind.LANTERN, 10, 2, 5, Side.NORTH);
        // Along the wall toward the city
        t.furnish(FixtureKind.HAY, 10, 0, -1, Side.NORTH).furnish(FixtureKind.HAY, 10, 1, -1, Side.NORTH).furnish(FixtureKind.HAY, 10, 0, 0, Side.NORTH);
        t.furnish(FixtureKind.BARREL, -10, 0, -1, Side.NORTH).furnish(FixtureKind.DRIED_FLOWERS, -10, 1, -1, Side.NORTH);
        t.furnish(FixtureKind.STOOL, -9, 0, 0, Side.NORTH);
        for (int x = -8; x <= 8; x += 8) {
            hang(t, x, 10, 3, 4);
        }
    }

    private static void partition(Draft t, int x) {
        t.furnish(FixtureKind.STOOL, x, 0, 5, Side.NORTH).furnish(FixtureKind.STOOL, x, 1, 5, Side.NORTH);
        for (int z = 6; z < 9; z++) {
            t.furnish(FixtureKind.FENCE, x, 0, z, Side.NORTH);
        }
    }

    /** Above the horses: saddles on their bars, and the hay in which somebody sleeps when the sergeant is not looking. */
    static void tack(Draft t) {
        worn(t, 5, -2, 7, 3);
        worn(t, -3, 3, 7, 5);
        for (int i = 0; i < 3; i++) {
            int x = -9 + 4 * i;
            t.furnish(FixtureKind.STOOL, x, 0, 7, Side.NORTH).furnish(FixtureKind.TABLE, x + 1, 0, 7, Side.NORTH).furnish(FixtureKind.STOOL, x + 2, 0, 7, Side.NORTH);
            // One bar is empty: that horse is out
            if (i != 1) {
                t.furnish(FixtureKind.CARPET, x + 1, 1, 7, Side.NORTH, BROWN);
                t.furnish(FixtureKind.CARPET, x + 2, 1, 7, Side.NORTH, i == 0 ? ORANGE : BLUE);
            }
        }
        t.furnish(FixtureKind.ANVIL, 9, 0, 4, Side.WEST).furnish(FixtureKind.GRINDSTONE, 9, 0, 6, Side.WEST).furnish(FixtureKind.SMITHING_TABLE, 9, 0, 8, Side.WEST);
        t.furnish(FixtureKind.WATER_CAULDRON, 7, 0, 8, Side.WEST);
        int[][] hay = {{-10, 0, 0}, {-9, 0, 0}, {-8, 0, 0}, {-10, 0, 1}, {-8, 0, 1}, {-10, 0, 2}, {-9, 0, 2}, {-8, 0, 2}, {-10, 1, 0}, {-9, 1, 0}, {-10, 1, 1}, {-10, 1, 2}, {-10, 2, 0}};
        for (int[] h : hay) {
            t.furnish(FixtureKind.HAY, h[0], h[1], h[2], Side.NORTH);
        }
        // The hollow is as long as somebody with the knees drawn up
        t.furnish(FixtureKind.CARPET, -9, 0, 1, Side.NORTH, PINK);
        t.furnish(FixtureKind.LANTERN, -8, 1, 2, Side.NORTH);
        t.furnish(FixtureKind.HOOK, 10, 2, 2, Side.WEST).furnish(FixtureKind.HOOK, 10, 2, 0, Side.WEST);
        hang(t, 2, 8, 2, 2);
        hang(t, -5, 8, 2, 2);
        hang(t, 8, 8, 2, 2);
    }

    // ---- The riders -----------------------------------------------------------------------------------

    /** Where the riders wait: lances, a long table, and a straw man who has lost against all of them. */
    static void ready(Draft t) {
        worn(t, 5, -2, 7, 3);
        worn(t, -4, 3, 7, 5);
        rack(t, -8, 8, 3);
        rack(t, 1, 8, -1);
        // Shavings below the gap: somebody is cutting a new shaft
        t.furnish(FixtureKind.CARPET, -5, 0, 7, Side.NORTH, YELLOW).furnish(FixtureKind.CARPET, -4, 0, 7, Side.NORTH, YELLOW);
        t.furnish(FixtureKind.FLETCHING_TABLE, -6, 0, 7, Side.NORTH);
        for (int x = -3; x <= 4; x++) {
            t.furnish(FixtureKind.TABLE, x, 0, 6, Side.NORTH);
            if (x % 2 != 0) {
                t.furnish(FixtureKind.BENCH, x, 0, 5, Side.SOUTH);
            }
        }
        t.furnish(FixtureKind.CANDLE, -2, 1, 6, Side.NORTH).furnish(FixtureKind.CANDLES, 3, 1, 6, Side.NORTH).furnish(FixtureKind.CAKE, 0, 1, 6, Side.NORTH);
        t.furnish(FixtureKind.FLOWER_POT, 4, 1, 6, Side.NORTH);
        dummy(t, -9, 0, 3, Side.EAST, true);
        t.furnish(FixtureKind.SHELF, 10, 0, 0, Side.WEST).furnish(FixtureKind.SHELF, 10, 1, 0, Side.WEST).furnish(FixtureKind.CHEST_BOARDS, 10, 0, 1, Side.WEST);
        t.furnish(FixtureKind.DRIED_FLOWERS, 10, 1, 1, Side.WEST);
        t.furnish(FixtureKind.STOOL, 9, 0, 7, Side.WEST).furnish(FixtureKind.BARREL, 10, 0, 7, Side.WEST).furnish(FixtureKind.CARPET, 10, 1, 7, Side.WEST, LIGHT_BLUE);
        t.furnish(FixtureKind.TARGET, -11, 2, 7, Side.EAST);
        t.furnish(FixtureKind.MAP_TABLE, 9, 0, 3, Side.WEST).furnish(FixtureKind.CANDLE, 9, 1, 3, Side.WEST).furnish(FixtureKind.STOOL, 8, 0, 4, Side.EAST);
        hang(t, -7, 10, 3, 4);
        hang(t, 0, 10, 3, 4);
        hang(t, 7, 10, 3, 4);
    }

    /** Eight shafts in a row against a wall, or seven. */
    private static void rack(Draft t, int x0, int z, int missing) {
        for (int i = 0; i < 8; i++) {
            if (i != missing) {
                t.furnish(FixtureKind.LANCE, x0 + i, 0, z, Side.NORTH).furnish(FixtureKind.LANCE, x0 + i, 1, z, Side.NORTH);
            }
        }
    }

    private static void dummy(Draft t, int x, int y, int z, Side facing, boolean target) {
        boolean alongX = facing == Side.EAST || facing == Side.WEST;
        t.furnish(FixtureKind.HAY, x, y, z, facing).furnish(target ? FixtureKind.TARGET : FixtureKind.HAY, x, y + 1, z, facing);
        t.furnish(FixtureKind.PUMPKIN_HEAD, x, y + 2, z, facing);
        for (int side = -1; side <= 1; side += 2) {
            t.furnish(FixtureKind.LEVER, x + (alongX ? 0 : side), y + 1, z + (alongX ? side : 0), alongX ? side < 0 ? Side.NORTH : Side.SOUTH : side < 0 ? Side.WEST : Side.EAST);
        }
    }

    /** Sand in front of the wall, 32 by 24, with white lines, four straw men and a rack; drawn from its middle. */
    static void yard(Draft d) {
        d.mass(new Box(-16, -2, -12, 16, 0, 12), (x, y, z) -> -1.0, (x, y, z) -> {
            if (y < -1) {
                return BlockRole.PLINTH;
            }
            boolean rim = x == -16 || x == 15 || z == -12 || z == 11;
            boolean ring = Math.abs(Math.hypot(x + 7.5, z + 0.5) - 6.5) < 0.5;
            return rim ? BlockRole.CURB : ring || z == -6 && x > 3 ? BlockRole.STEP : BlockRole.EARTH;
        });
        for (int i = 0; i < 4; i++) {
            int x = 3 + 3 * i;
            if (i == 2) {
                // This one has had enough: the post has gone over, and nobody has picked up the head
                d.furnish(FixtureKind.HAY, x, 0, 6, Side.NORTH).furnish(FixtureKind.PUMPKIN_HEAD, x + 1, 0, 4, Side.EAST);
                d.furnish(FixtureKind.CARPET, x, 0, 5, Side.NORTH, YELLOW);
            } else {
                dummy(d, x, 0, 6, Side.NORTH, i == 0);
            }
        }
        for (int i = 0; i < 6; i++) {
            d.furnish(FixtureKind.FENCE, 5 + i, 0, -11, Side.SOUTH);
            if (i != 4) {
                d.furnish(FixtureKind.LANCE, 5 + i, 0, -10, Side.SOUTH).furnish(FixtureKind.LANCE, 5 + i, 1, -10, Side.SOUTH);
            }
        }
        d.furnish(FixtureKind.BENCH, -14, 0, -4, Side.EAST).furnish(FixtureKind.BENCH, -14, 0, -2, Side.EAST).furnish(FixtureKind.BENCH, -14, 0, 0, Side.EAST);
        d.furnish(FixtureKind.BARREL, -14, 0, 3, Side.EAST).furnish(FixtureKind.FLOWER_POT, -14, 1, 3, Side.EAST).furnish(FixtureKind.WATER_CAULDRON, -14, 0, 5, Side.EAST);
        for (int[] post : new int[][]{{-15, -11}, {14, -11}, {-15, 10}, {14, 10}}) {
            d.furnish(FixtureKind.FENCE, post[0], 0, post[1], Side.SOUTH).furnish(FixtureKind.FENCE, post[0], 1, post[1], Side.SOUTH);
            d.furnish(FixtureKind.LANTERN, post[0], 2, post[1], Side.SOUTH);
        }
    }

    // ---- The little lamp ------------------------------------------------------------------------------

    /** Where one lights a candle before riding out. Thirty-two stand there; one has just gone out. */
    static void chapel(Draft t) {
        int y = 16;
        Draft d = t.move(0, y, 0);
        worn(d, 5, -2, 7, 1);
        worn(d, -1, 1, 7, 3);
        worn(d, -1, 3, 1, 6);
        d.fit(new Box(-7, 0, 7, 7, 1, 10), BlockRole.TRIM);
        d.fit(new Box(-5, 1, 8, 5, 2, 10), BlockRole.TRIM);
        int n = 0;
        for (int x = -7; x < 7; x++) {
            candles(d, x, 1, 7, n++);
        }
        for (int x = -5; x < 5; x++) {
            candles(d, x, 2, 8, n++);
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 4; i++) {
                int x = side < 0 ? -10 : 9;
                d.furnish(FixtureKind.STOOL, x, 0, 2 + 2 * i, Side.NORTH);
                candles(d, x, 1, 2 + 2 * i, n++);
            }
            for (int row = 0; row < 2; row++) {
                for (int i = 0; i < 4; i++) {
                    if (side < 0 || row > 0) {
                        d.furnish(FixtureKind.BENCH, side < 0 ? -2 - i : 2 + i, 0, 3 + 2 * row, Side.SOUTH);
                    }
                }
            }
        }
        // What the window would throw on the floor, if glass could dye the light
        int[][] pool = {{-1, 6, BLUE}, {0, 6, LIGHT_BLUE}, {1, 6, YELLOW}, {-2, 6, LIGHT_BLUE}, {2, 4, LIGHT_BLUE}, {1, 4, BLUE}};
        for (int[] p : pool) {
            d.furnish(FixtureKind.CARPET, p[0], 0, p[1], Side.NORTH, p[2]);
        }
        // Somebody's scarf, in the colour of a village, and a loaf for whoever keeps the lamps
        d.furnish(FixtureKind.BARREL, -10, 0, 0, Side.EAST).furnish(FixtureKind.CAKE, -10, 1, 0, Side.EAST);
        d.furnish(FixtureKind.CARPET, -9, 0, 0, Side.EAST, PINK).furnish(FixtureKind.FLOWER_POT, 6, 1, 8, Side.NORTH);
        d.furnish(FixtureKind.STONECUTTER, 10, 0, 0, Side.WEST);
        hang(d, -5, 8, 2, 1);
        hang(d, 5, 8, 2, 1);
    }

    private static void candles(Draft d, int x, int y, int z, int n) {
        d.furnish(n == 17 ? FixtureKind.COLD_CANDLES : FixtureKind.CANDLES, x, y, z, Side.NORTH, n % 5 == 2 ? YELLOW : n % 7 == 3 ? LIGHT_BLUE : Fixture.PLAIN);
    }
}
