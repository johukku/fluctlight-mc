package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Draft.Masonry;
import com.fluctlight.mc.core.arch.ReliefSheet;

/**
 * How the black nation draws a wall: it leans back like a mountain, fins run from the ground to the crown, and between
 * them are slots too narrow for a hand. Every opening is cut at 45 degrees. There is no round arch and no window.
 */
final class BlackWork {
    static final int BAY = 24;
    static final int WALK = 44;
    static final int TOP = 52;
    /** The wall is this much thicker at its foot, on either side, and stands straight from so high on. */
    static final int LEAN = 4;
    static final int STRAIGHT = 24;

    private BlackWork() {
    }

    static ReliefSheet curtain(int u0, int u1, boolean enemy, boolean north, int seed) {
        ReliefSheet s = ReliefSheet.masonry(u0, u1, TOP).batter(LEAN, STRAIGHT);
        for (int c = firstBay(u0, u1); c + BAY / 2 <= u1; c += BAY) {
            for (int slot = c - 6; slot <= c + 6; slot += 6) {
                slot(s, slot, 2, 15, 35, enemy ? 3 : 2);
                if (enemy && slot != c) {
                    ember(s, slot, 2, 17, 23);
                }
            }
            s.fit(c, c + 1, 24, 25, BlockRole.LAMP);
            for (int side = -1; side <= 1; side += 2) {
                int m = c + side * BAY / 2;
                fin(s, m - 3, m + 3, 38, 3);
                fin(s, m - 1, m + 1, 34, 2);
            }
        }
        sill(s, u0, u1, 13);
        crown(s, u0, u1, WALK, 4);
        if (enemy) {
            merlons(s, u0, u1, WALK, 49, TOP, 4);
            s.scars(seed);
        } else {
            s.gap(u0, WALK, u1, TOP);
            s.rect(u0, WALK, u1, WALK + 3, 4, BlockRole.PARAPET);
            s.rect(u0, WALK + 3, u1, WALK + 4, 3, BlockRole.TRIM);
        }
        if (north) {
            s.moss(seed + 3);
        }
        return s.rain(seed + 5);
    }

    /** Middle of the first bay; whatever is left over is shared between both ends. */
    static int firstBay(int u0, int u1) {
        return u0 + Math.floorMod(u1 - u0, BAY) / 2 + BAY / 2;
    }

    /** Fire at the bottom of a slot, from one height to another. */
    static void ember(ReliefSheet s, int middle, int half, int from, int to) {
        s.fit(middle - half + 1, middle + half - 1, from, to, BlockRole.MOLTEN);
    }

    /** The innermost edge of a gate glows, but not where a hand or a horse could touch it. */
    static ReliefSheet emberArch(ReliefSheet s, int half, int spring, int top, int from) {
        int wide = half + 2;
        return s.stroke(-wide, from, wide, top + 2, (u, v) -> Math.abs(u) <= wide && (v <= spring || Math.abs(u) + v - spring <= wide)
                && !(v <= top && Math.abs(u) <= half && (v <= spring || Math.abs(u) + v - spring <= half)), (u, v, was) -> was, BlockRole.MOLTEN);
    }

    /**
     * A horn on a corner, bent outward and back in again like the horn of a bull. The draft stands on the corner, with
     * the outside of the building toward positive x and positive z.
     */
    static void horn(Draft d, int foot, int tall, double thick) {
        int r = (int) Math.ceil(thick + tall * 0.16) + 2;
        d.mass(new Box(-r, foot, -r, r, foot + tall, r), (x, y, z) -> {
            double t = (y - foot) / tall;
            double out = tall * 0.16 * Math.sin(Math.PI * Math.min(1.0, t * 1.15)) - 1.0 + t;
            double half = 0.55 + (thick - 0.55) * Math.pow(1.0 - t, 0.8);
            return Math.max(Math.abs(x - out), Math.abs(z - out)) - half;
        }, Masonry.courses(foot + 3));
    }

    /** A cut as high as a house and two blocks wide, deeper in the middle than at its edge. */
    static void slot(ReliefSheet s, int middle, int half, int foot, int top, int deep) {
        s.stroke(middle - half - 1, foot - 2, middle + half + 1, top + half + 1,
                (u, v) -> Math.abs(u - middle) + Math.max(0.0, v - top + 1) <= half + 1 && v >= foot - 2 + Math.abs(u - middle) * 0.5,
                (u, v, was) -> was - 1, null);
        s.stroke(middle - half, foot, middle + half, top + half, (u, v) -> Math.abs(u - middle) + Math.max(0.0, v - top) <= half,
                (u, v, was) -> was - (Math.abs(u + 0.5 - middle) < half - 1 ? deep : 1), BlockRole.RECESS);
    }

    /** Stands out from whatever the wall does below it, and ends in a slope of 45 degrees. */
    static void fin(ReliefSheet s, int ua, int ub, int top, int out) {
        s.stroke(ua, 0, ub, top, (u, v) -> true, (u, v, was) -> was + Math.min(out, top - v), null);
        s.stroke(ua, top - out, ub, top, (u, v) -> true, (u, v, was) -> was, BlockRole.TRIM);
    }

    /** A band that throws one long shadow. */
    static void sill(ReliefSheet s, int u0, int u1, int v) {
        s.raise(u0, v, u1, v + 1, 1, BlockRole.TRIM);
    }

    /** The wall goes outward at 45 degrees; every fourth stone is missing, and through the gaps things are thrown down. */
    static void crown(ReliefSheet s, int u0, int u1, int walk, int out) {
        for (int i = 0; i < out; i++) {
            int v = walk - out + i;
            for (int u = u0; u < u1; u++) {
                if (i == out - 1 || Math.floorMod(u - u0, 4) != 1) {
                    s.ledge(u, v, u + 1, v + 1, i + 1, BlockRole.TRIM);
                }
            }
        }
    }

    /** Six wide, two apart, their shoulders cut off. */
    static void merlons(ReliefSheet s, int u0, int u1, int walk, int notch, int top, int out) {
        s.rect(u0, walk, u1, notch, out, BlockRole.PARAPET);
        s.ledge(u0, walk, u1, walk + 1, out + 1, BlockRole.TRIM);
        for (int u = u0; u < u1; u++) {
            int k = Math.floorMod(u - u0 + 3, 8);
            int height = k >= 6 ? notch : Math.min(top, notch + 2 + Math.min(k, 5 - k));
            s.rect(u, notch, u + 1, height, out, BlockRole.PARAPET);
            s.gap(u, height, u + 1, top);
        }
    }

    /**
     * One side of a tower: corner fins and one in the middle, and two slots from the knee to the crown.
     *
     * @param flat half of the width
     * @param top  height of the terrace
     * @param deep how far the slots go in
     */
    static ReliefSheet towerSide(int flat, int top, int parapet, int deep, boolean north, int seed) {
        ReliefSheet s = ReliefSheet.masonry(-flat, flat, top + parapet).batter(LEAN, STRAIGHT);
        int between = (flat + 1) / 2;
        for (int side = -1; side <= 1; side += 2) {
            slot(s, side * between, 2, 17, top - 14, deep);
            fin(s, side < 0 ? -flat : flat - 3, side < 0 ? 3 - flat : flat, top - 8, 2);
        }
        fin(s, -2, 2, top - 12, 3);
        sill(s, -flat, flat, 13);
        crown(s, -flat, flat, top, 4);
        merlons(s, -flat, flat, top, top + parapet - 3, top + parapet, 4);
        if (north) {
            s.moss(seed);
        }
        return s.rain(seed + 1);
    }

    /** A side a wall runs into. */
    static ReliefSheet towerFlank(int flat, int top, int parapet, int seed) {
        ReliefSheet s = ReliefSheet.masonry(-flat, flat, top + parapet).batter(LEAN, STRAIGHT);
        crown(s, -flat, flat, top, 4);
        merlons(s, -flat, flat, top, top + parapet - 3, top + parapet, 4);
        return s.rain(seed);
    }

    static ReliefSheet towerCorner(int half, int top, int parapet, int seed) {
        ReliefSheet s = ReliefSheet.masonry(-half, half, top + parapet).batter(3, STRAIGHT);
        s.rect(-1, 16, 1, top - 12, -2, BlockRole.RECESS);
        for (int i = 0; i < 3; i++) {
            s.ledge(-half, top - 3 + i, half, top - 2 + i, i + 1, BlockRole.TRIM);
        }
        s.rect(-half, top, half, top + parapet - 2, 3, BlockRole.PARAPET);
        s.gap(-half, top + parapet - 2, half, top + parapet);
        return s.rain(seed);
    }

    /**
     * The face of a great body, in bays of twelve around the middle: fins from the foot to just below the crown, and
     * slots between them, a new row every thirty blocks.
     *
     * @param lean  how much further out the foot is...
     * @param until ...and up to where
     * @param hidden so much of it stands in something else
     */
    static ReliefSheet rampart(int u0, int u1, int walk, int parapet, int lean, int until, boolean north, int seed, int hidden) {
        ReliefSheet s = ReliefSheet.masonry(u0, u1, walk + parapet).batter(lean, until);
        for (int c = Math.ceilDiv(u0 - 2, 12) * 12; c - 2 < u1; c += 12) {
            fin(s, c - 2, c + 2, walk - 9, 3);
            fin(s, c - 1, c + 1, walk - 14, 1);
            for (int foot = 17; foot + 16 < walk - 12; foot += 30) {
                if (foot > hidden) {
                    slot(s, c + 6, 2, foot, Math.min(foot + 20, walk - 14), 3);
                }
            }
        }
        for (int v = 13; v < walk - 12; v += 30) {
            sill(s, u0, u1, v);
        }
        crown(s, u0, u1, walk, 4);
        merlons(s, u0, u1, walk, walk + parapet - 3, walk + parapet, 4);
        if (north) {
            s.moss(seed + 1);
        }
        return s.rain(seed).gap(u0, 0, u1, hidden);
    }

    /** A gate in such a face: openings within openings, each two blocks deeper, all of them cut at 45 degrees. */
    static ReliefSheet portal(ReliefSheet s, int half, int spring, int top, int steps) {
        for (int i = 0; i < steps; i++) {
            int r = half + 2 * (steps - i);
            s.gable(0, r, 0, spring, top + 2 * (steps - i), i == 0 ? 2 : -2 * i, i % 2 == 0 ? BlockRole.TRIM : BlockRole.PARAPET);
        }
        return s;
    }

    /** Both walls of a passage: shallow niches cut at 45 degrees. Nothing stands out into the road. */
    static ReliefSheet passageWall(int u0, int u1, int tall) {
        ReliefSheet s = ReliefSheet.masonry(u0, u1, tall);
        for (int u = u0 + 4; u + 4 <= u1; u += 8) {
            s.gable(u, 3, 1, 9, 12, -1, BlockRole.TRIM);
            s.gable(u, 2, 2, 9, 11, -2, BlockRole.RECESS);
            s.rect(u - 1, 14, u + 1, tall - 2, -2, BlockRole.RECESS);
            s.rect(u - 1, 14, u + 1, 15, -1, BlockRole.LAMP);
        }
        return s;
    }

    /** One straight side of a bastion, without openings below the knee. */
    static ReliefSheet bastionSide(int flat, int walk, int parapet, int lean, int until, int deep, boolean slots, int seed) {
        ReliefSheet s = ReliefSheet.masonry(-flat, flat, walk + parapet).batter(lean, until);
        fin(s, -flat, 3 - flat, walk - 9, 2);
        fin(s, flat - 3, flat, walk - 9, 2);
        if (slots) {
            fin(s, -2, 2, walk - 12, 3);
            for (int foot = 18; foot + 20 < walk - 8; foot += 28) {
                slot(s, -flat / 2, 2, foot, foot + 18, deep);
                slot(s, flat / 2, 2, foot, foot + 18, deep);
                ember(s, -flat / 2, 2, foot + 1, foot + 17);
                ember(s, flat / 2, 2, foot + 1, foot + 17);
                s.fit(-flat / 2 - 1, 1 - flat / 2, foot + 4, foot + 6, BlockRole.LAMP).fit(flat / 2 - 1, flat / 2 + 1, foot + 4, foot + 6, BlockRole.LAMP);
            }
        }
        sill(s, -flat, flat, 14);
        sill(s, -flat, flat, 42);
        crown(s, -flat, flat, walk, 4);
        merlons(s, -flat, flat, walk, walk + parapet - 3, walk + parapet, 4);
        return s.rain(seed);
    }

    static ReliefSheet bastionCorner(int half, int walk, int parapet, int lean, int until, int seed) {
        ReliefSheet s = ReliefSheet.masonry(-half, half, walk + parapet).batter(lean, until);
        fin(s, -1, 1, walk - 10, 2);
        for (int side = -1; side <= 1; side += 2) {
            int m = side * (half + 1) / 2;
            for (int foot = 18; foot + 20 < walk - 8; foot += 28) {
                s.raise(m - 1, foot, m + 1, foot + 18, -2, BlockRole.RECESS);
            }
        }
        sill(s, -half, half, 14);
        sill(s, -half, half, 42);
        for (int i = 0; i < 3; i++) {
            s.ledge(-half, walk - 3 + i, half, walk - 2 + i, i + 1, BlockRole.TRIM);
        }
        s.rect(-half, walk, half, walk + parapet - 2, 3, BlockRole.PARAPET);
        s.gap(-half, walk + parapet - 2, half, walk + parapet);
        return s.rain(seed);
    }
}
