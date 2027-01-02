package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.ReliefSheet;

/**
 * How the white nation draws a wall: round arches set back in three steps, buttresses that grow thinner toward the top,
 * level belts. Light is let in wherever a wall can spare the stone.
 */
final class WhiteWork {
    static final int BAY = 24;
    /** Height of the walkway of the great wall, and of its merlons. */
    static final int WALK = 37;
    static final int TOP = 46;

    private WhiteWork() {
    }

    /**
     * The great wall, a whole number of bays long. Each bay is one blind arch between two buttresses.
     *
     * @param enemy whether the side looks at the enemy: merlons and scars there, a balustrade on the other side
     */
    static ReliefSheet curtain(int u0, int u1, boolean enemy, boolean north, int seed) {
        ReliefSheet s = ReliefSheet.masonry(u0, u1, TOP).batter(2, 12);
        s.ledge(u0, 32, u1, 33, 1, BlockRole.TRIM);
        int deep = enemy ? -5 : -4;
        for (int c = u0 + BAY / 2; c < u1; c += BAY) {
            s.hood(c, 8, 1, 6, 20, 8, 2, BlockRole.TRIM);
            s.arch(c, 8, 6, 20, 8, -1, null);
            s.arch(c, 7, 6, 20, 7, -2, null);
            s.arch(c, 6, 6, 20, 6, -3, BlockRole.TRIM);
            s.arch(c, 5, 6, 20, 5, deep, BlockRole.RECESS);
            // Something of human size at the back of the arch: windows over windows, sills, and a post between them
            s.rect(c - 5, 6, c + 5, 8, -2, BlockRole.TRIM);
            s.rect(c - 1, 8, c + 1, 19, deep + 2, BlockRole.TRIM);
            s.rect(c - 5, 13, c + 5, 14, deep + 1, BlockRole.TRIM);
            s.rect(c - 1, 17, c + 1, 18, deep + 2, BlockRole.LAMP);
            for (int side = -1; side <= 1; side += 2) {
                int m = c + side * BAY / 2;
                s.buttress(m - 3, m + 3, 8, 14, 5, 24, 2, 33);
                s.buttress(m - 1, m + 1, 9, 12, 6, 22, 3, 31);
            }
        }
        s.corbels(u0, 33, u1, 4, 4, 2);
        if (enemy) {
            s.rect(u0, WALK, u1, 42, 4, BlockRole.PARAPET);
            s.ledge(u0, WALK, u1, WALK + 1, 5, BlockRole.TRIM);
            for (int u = u0; u < u1; u++) {
                int k = Math.floorMod(u - u0 + 2, 8);
                if (k < 5) {
                    s.rect(u, 42, u + 1, TOP - 1, 4, BlockRole.PARAPET);
                    s.rect(u, TOP - 1, u + 1, TOP, 5, BlockRole.TRIM);
                } else {
                    s.gap(u, 42, u + 1, TOP);
                }
                if (k == 2) {
                    s.rect(u, 39, u + 1, 43, 3, BlockRole.RECESS);
                }
            }
            s.scars(seed);
        } else {
            s.gap(u0, WALK, u1, TOP);
            s.rect(u0, WALK, u1, WALK + 1, 4, BlockRole.TRIM);
            for (int u = u0; u < u1; u++) {
                if (Math.floorMod(u - u0, 4) < 2) {
                    s.rect(u, WALK + 1, u + 1, WALK + 3, 3, BlockRole.PARAPET);
                }
            }
            s.rect(u0, WALK + 3, u1, WALK + 4, 4, BlockRole.TRIM);
        }
        if (north) {
            s.moss(seed + 3);
        }
        return s.rain(seed + 5);
    }

    /**
     * One side of a tower: a single tall niche with windows over each other, between two corner strips.
     *
     * @param flat half of the width
     * @param top  height of the terrace; the parapet goes five further up
     * @param deep how far the back of the niche lies behind the wall
     */
    static ReliefSheet towerSide(int flat, int top, int deep, boolean north, int seed) {
        ReliefSheet s = ReliefSheet.masonry(-flat, flat, top + 5).batter(2, 12);
        double w = flat - 2.0;
        int spring = top - 12 - (int) w;
        s.hood(0, w, 1, 8, spring, w, 2, BlockRole.TRIM);
        s.arch(0, w, 8, spring, w, -1, null);
        s.arch(0, w - 1.0, 8, spring, w - 1.0, -2, BlockRole.TRIM);
        s.arch(0, w - 2.0, 8, spring, w - 2.0, -deep, BlockRole.RECESS);
        s.rect((int) -w, 8, (int) w, 10, -1, BlockRole.TRIM);
        for (int v = 18; v < spring - 2; v += 10) {
            s.rect((int) -w, v, (int) w, v + 2, -1, BlockRole.TRIM);
            s.rect((int) -w, v + 2, (int) w, v + 3, -2, BlockRole.TRIM);
        }
        s.stroke(-1, 10, 1, spring, (u, v) -> true, (u, v, was) -> Math.max(was, -2), BlockRole.TRIM);
        s.ledge(-flat, top - 10, flat, top - 9, 1, BlockRole.TRIM);
        crown(s, -flat, flat, top, 4, 2);
        if (north) {
            s.moss(seed);
        }
        return s.rain(seed + 1);
    }

    /** A side of a tower that a wall runs into: nothing but courses and the crown. */
    static ReliefSheet towerFlank(int flat, int top, int seed) {
        ReliefSheet s = ReliefSheet.masonry(-flat, flat, top + 5).batter(2, 12);
        s.ledge(-flat, top - 10, flat, top - 9, 1, BlockRole.TRIM);
        crown(s, -flat, flat, top, 4, 2);
        return s.rain(seed);
    }

    /** The diagonal sides in between. Coarser, for each step is one and a half blocks deep. */
    static ReliefSheet towerCorner(int half, int top, int seed) {
        ReliefSheet s = ReliefSheet.masonry(-half, half, top + 5).batter(1, 12);
        int w = half - 2;
        int spring = top - 12 - w;
        s.arch(0, w, 10, spring, 1.4 * w, -2, BlockRole.RECESS);
        for (int v = 18; v < spring - 2; v += 10) {
            s.rect(-w, v, w, v + 2, 0, BlockRole.TRIM);
        }
        s.ledge(-half, top - 10, half, top - 9, 1, BlockRole.TRIM);
        crown(s, -half, half, top, 2, 1);
        return s.rain(seed);
    }

    /**
     * One storey of a great tower, without a crown: corner strips, and between them one niche over the other.
     *
     * @param niches pairs of foot and spring; the arch goes as much further up as the niche is half wide
     */
    static ReliefSheet storey(int flat, int tall, int deep, int seed, int... niches) {
        ReliefSheet s = ReliefSheet.masonry(-flat, flat, tall);
        s.ledge(-flat, 0, 2 - flat, tall, 1, null).ledge(flat - 2, 0, flat, tall, 1, null);
        double w = flat - 2.0;
        for (int i = 0; i < niches.length; i += 2) {
            int foot = niches[i];
            int spring = niches[i + 1];
            s.hood(0, w - 1.0, 1, foot, spring, w - 1.0, 1, BlockRole.TRIM);
            s.arch(0, w - 1.0, foot, spring, w - 1.0, -1, null);
            s.arch(0, w - 2.0, foot, spring, w - 2.0, -deep, BlockRole.RECESS);
            s.rect((int) (1 - w), foot, (int) (w - 1), foot + 2, 1, BlockRole.TRIM);
            s.rect(-1, foot + 2, 1, spring, 1 - deep, BlockRole.TRIM);
            for (int v = foot + 9; v < spring - 1; v += 8) {
                s.rect((int) (2 - w), v, (int) (w - 2), v + 1, 1 - deep, BlockRole.TRIM);
            }
        }
        s.ledge(-flat, tall - 3, flat, tall - 2, 1, BlockRole.TRIM).ledge(-flat, tall - 2, flat, tall, 2, BlockRole.TRIM);
        return s.rain(seed);
    }

    /** The same for the diagonal sides. */
    static ReliefSheet storeyCorner(int half, int tall, int seed, int... niches) {
        ReliefSheet s = ReliefSheet.masonry(-half, half, tall);
        for (int i = 0; i < niches.length; i += 2) {
            s.arch(0, half - 2, niches[i], niches[i + 1], 1.4 * (half - 2), -2, BlockRole.RECESS);
            for (int v = niches[i] + 9; v < niches[i + 1] - 1; v += 8) {
                s.rect(2 - half, v, half - 2, v + 1, -1, BlockRole.TRIM);
            }
        }
        s.ledge(-half, tall - 2, half, tall, 1, BlockRole.TRIM);
        return s.rain(seed);
    }

    /** A long side in bays of twelve: two storeys of windows between flat buttresses, and a balustrade. */
    static ReliefSheet palace(int u0, int u1, int tall, boolean north, int seed) {
        ReliefSheet s = ReliefSheet.masonry(u0, u1, tall + 4).batter(2, 12);
        for (int c = u0 + 6; c + 6 <= u1; c += 12) {
            for (int foot = 8; foot + 20 < tall; foot += 24) {
                s.arch(c, 4, foot, foot + 12, 4, -1, BlockRole.TRIM);
                s.arch(c, 3, foot, foot + 12, 3, -3, BlockRole.RECESS);
                s.rect(c - 4, foot, c + 4, foot + 1, 1, BlockRole.TRIM);
                s.rect(c - 3, foot + 7, c + 3, foot + 8, -2, BlockRole.TRIM);
                s.rect(c - 1, foot + 1, c + 1, foot + 13, -2, BlockRole.TRIM);
            }
            s.buttress(c - 7, c - 5, 4, tall / 3, 3, 2 * tall / 3, 2, tall - 5);
            s.buttress(c + 5, c + 7, 4, tall / 3, 3, 2 * tall / 3, 2, tall - 5);
        }
        balustrade(s, u0, u1, tall);
        if (north) {
            s.moss(seed + 1);
        }
        return s.rain(seed);
    }

    /** Corbels, and a rail on posts above them. The roof is at the given height. */
    static void balustrade(ReliefSheet s, int u0, int u1, int walk) {
        s.corbels(u0, walk - 3, u1, 3, 4, 2);
        s.gap(u0, walk, u1, s.height());
        s.rect(u0, walk, u1, walk + 1, 3, BlockRole.PARAPET);
        for (int u = u0; u < u1; u++) {
            if (Math.floorMod(u - u0, 4) < 2) {
                s.rect(u, walk + 1, u + 1, walk + 2, 2, BlockRole.PARAPET);
            }
        }
        s.rect(u0, walk + 2, u1, walk + 3, 3, BlockRole.TRIM);
    }

    /** Corbels below a terrace and merlons around it. */
    static void crown(ReliefSheet s, int u0, int u1, int top, int out, int stone) {
        s.corbels(u0, top - out, u1, out, 2 * stone, stone);
        s.rect(u0, top, u1, top + 3, out, BlockRole.PARAPET);
        for (int u = u0; u < u1; u++) {
            if (Math.floorMod(u - u0 + 1, 5) < 3) {
                s.rect(u, top + 3, u + 1, top + 5, out, BlockRole.PARAPET);
            } else {
                s.gap(u, top + 3, u + 1, top + 5);
            }
        }
    }
}
