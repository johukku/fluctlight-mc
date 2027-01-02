package com.fluctlight.mc.core.arch;

import java.util.Arrays;

/**
 * A relief drawn by hand: later strokes go over earlier ones. Strokes come in whole stones and say what the stone does,
 * so there is no way to sprinkle a wall with odd ones.
 */
public final class ReliefSheet implements ReliefBay {
    /** A course of another stone is laid every so many blocks. */
    public static final int COURSE = 8;
    public static final int PLINTH = 6;

    private final int u0;
    private final int wide;
    private final int tall;
    private final int[] depth;
    private final BlockRole[] role;

    private ReliefSheet(int u0, int u1, int tall) {
        this.u0 = u0;
        this.wide = u1 - u0;
        this.tall = tall;
        depth = new int[wide * tall];
        role = new BlockRole[wide * tall];
        Arrays.fill(role, BlockRole.NONE);
    }

    /** Plain masonry on a plinth, a belt every eighth course. */
    public static ReliefSheet masonry(int u0, int u1, int tall) {
        ReliefSheet sheet = new ReliefSheet(u0, u1, tall);
        for (int v = 0; v < tall; v++) {
            Arrays.fill(sheet.role, v * sheet.wide, (v + 1) * sheet.wide, course(v));
        }
        return sheet;
    }

    /** What the stone of a plain wall is at this height above its foot. */
    public static BlockRole course(int v) {
        return v < PLINTH ? BlockRole.PLINTH : v % COURSE == COURSE - 1 ? BlockRole.BELT : BlockRole.ASHLAR;
    }

    public int from() {
        return u0;
    }

    public int to() {
        return u0 + wide;
    }

    public int height() {
        return tall;
    }

    private boolean has(int u, int v) {
        return u >= u0 && u < u0 + wide && v >= 0 && v < tall;
    }

    @Override
    public int depth(int u, int v) {
        return has(u, v) ? depth[v * wide + u - u0] : 0;
    }

    @Override
    public BlockRole role(int u, int v) {
        return has(u, v) ? role[v * wide + u - u0] : BlockRole.NONE;
    }

    public int shallowest() {
        return Math.min(0, Arrays.stream(depth).min().orElse(0));
    }

    public int farthest() {
        return Math.max(0, Arrays.stream(depth).max().orElse(0));
    }

    // ---- Strokes --------------------------------------------------------------------------------------

    /** Which places a stroke covers; u is measured to the middle of the block. */
    @FunctionalInterface
    public interface Stencil {
        boolean covers(double u, double v);
    }

    /** Depth at a place, given what it was before. */
    @FunctionalInterface
    public interface Carver {
        int to(int u, int v, int before);
    }

    /** @param with what the stone does there, or null if that does not change */
    public ReliefSheet stroke(int ua, int va, int ub, int vb, Stencil stencil, Carver carver, BlockRole with) {
        for (int v = Math.max(0, va); v < Math.min(tall, vb); v++) {
            for (int u = Math.max(u0, ua); u < Math.min(u0 + wide, ub); u++) {
                if (stencil.covers(u + 0.5, v + 0.5)) {
                    int i = v * wide + u - u0;
                    depth[i] = carver.to(u, v, depth[i]);
                    if (with != null) {
                        role[i] = with;
                    }
                }
            }
        }
        return this;
    }

    public ReliefSheet rect(int ua, int va, int ub, int vb, int to, BlockRole with) {
        return stroke(ua, va, ub, vb, (u, v) -> true, (u, v, was) -> to, with);
    }

    /** Another stone, and the same depth. */
    public ReliefSheet fit(int ua, int ub, int va, int vb, BlockRole with) {
        return stroke(ua, va, ub, vb, (u, v) -> true, (u, v, was) -> was, with);
    }

    /** Further out, or in if it is negative. */
    public ReliefSheet raise(int ua, int va, int ub, int vb, int by, BlockRole with) {
        return stroke(ua, va, ub, vb, (u, v) -> true, (u, v, was) -> was + by, with);
    }

    /** At least so far out; whatever already stands out further stays. */
    public ReliefSheet ledge(int ua, int va, int ub, int vb, int to, BlockRole with) {
        for (int v = Math.max(0, va); v < Math.min(tall, vb); v++) {
            for (int u = Math.max(u0, ua); u < Math.min(u0 + wide, ub); u++) {
                int i = v * wide + u - u0;
                if (depth[i] < to) {
                    depth[i] = to;
                    if (with != null) {
                        role[i] = with;
                    }
                }
            }
        }
        return this;
    }

    /** The wall leans: so much thicker at its foot, in whole blocks up to the height where it stands straight. */
    public ReliefSheet batter(int foot, int until) {
        return stroke(u0, 0, u0 + wide, until, (u, v) -> true, (u, v, was) -> was + (foot * (until - v) + until - 1) / until, null);
    }

    /** An opening under a half ellipse; everything under it goes to that depth. */
    public ReliefSheet arch(double middle, double half, int foot, int spring, double rise, int to, BlockRole with) {
        return stroke((int) Math.floor(middle - half), foot, (int) Math.ceil(middle + half), (int) Math.ceil(spring + rise),
                round(middle, half, spring, rise), (u, v, was) -> to, with);
    }

    /** Only the stones around such an opening, down to its foot. */
    public ReliefSheet hood(double middle, double half, int thick, int foot, int spring, double rise, int to, BlockRole with) {
        Stencil inside = round(middle, half, spring, rise);
        Stencil outside = round(middle, half + thick, spring, rise + thick);
        return stroke((int) Math.floor(middle - half - thick), foot, (int) Math.ceil(middle + half + thick), (int) Math.ceil(spring + rise + thick),
                (u, v) -> outside.covers(u, v) && !inside.covers(u, v), (u, v, was) -> to, with);
    }

    /** Nothing at all there, not even the wall. Only makes sense above the top of the body. */
    public ReliefSheet gap(int ua, int va, int ub, int vb) {
        return rect(ua, va, ub, vb, 0, BlockRole.NONE);
    }

    public static Stencil round(double middle, double half, double spring, double rise) {
        return (u, v) -> {
            double x = Math.abs(u - middle) / half;
            double y = v <= spring ? 0.0 : (v - spring) / rise;
            return x * x + y * y <= 1.0;
        };
    }

    /** An opening whose upper corners are cut off at 45 degrees. */
    public ReliefSheet gable(double middle, double half, int foot, int spring, int top, int to, BlockRole with) {
        return stroke((int) Math.floor(middle - half), foot, (int) Math.ceil(middle + half), top,
                (u, v) -> Math.abs(u - middle) <= half && (v <= spring || Math.abs(u - middle) + v - spring <= half), (u, v, was) -> to, with);
    }

    /**
     * A buttress that gets thinner toward the top: full depth to the first height, then one block less per course until
     * the next depth is reached, and so on.
     *
     * @param steps pairs of depth and the height up to which it goes
     */
    public ReliefSheet buttress(int ua, int ub, int... steps) {
        for (int i = 0; i + 1 < steps.length; i += 2) {
            int from = i == 0 ? 0 : steps[i - 1];
            int thick = steps[i];
            int before = i == 0 ? thick : steps[i - 2];
            for (int v = from; v < Math.min(tall, steps[i + 1]); v++) {
                int d = Math.max(thick, before - (v - from) - 1);
                ledge(ua, v, ub, v + 1, d, d > thick || v == from && i > 0 ? BlockRole.TRIM : course(v));
            }
        }
        return this;
    }

    /** Stones that carry an overhang: pairs of blocks with gaps between them, each course one further out. */
    public ReliefSheet corbels(int ua, int va, int ub, int out, int pitch, int stone) {
        for (int v = 0; v < out; v++) {
            boolean closed = v == out - 1;
            for (int u = Math.max(u0, ua); u < Math.min(u0 + wide, ub); u++) {
                if (closed || Math.floorMod(u, pitch) < stone) {
                    ledge(u, va + v, u + 1, va + v + 1, v + 1, BlockRole.TRIM);
                }
            }
        }
        return this;
    }

    // ---- Time -----------------------------------------------------------------------------------------

    /** 0 to 1, the same for the same place for ever. */
    static double chance(int a, int b, int seed) {
        long h = a * 73428767L ^ b * 9122569L ^ seed * 43831801L;
        h = (h ^ h >>> 13) * 0x5DEECE66DL;
        h = (h ^ h >>> 17) * 0x9E3779B97F4A7C15L;
        return (h >>> 40 & 0xFFFFFF) / (double) 0x1000000;
    }

    /** Rain runs down from sills and belts: two blocks wide, five to twelve long, on the plain of the wall only. */
    public ReliefSheet rain(int seed) {
        for (int v = tall - 1; v > 0; v--) {
            for (int pair = Math.floorDiv(u0, 2); pair * 2 < u0 + wide; pair++) {
                int u = pair * 2;
                if (!drips(u, v) || chance(pair, v, seed) > 0.045) {
                    continue;
                }
                int length = 5 + (int) (8 * chance(pair, v, seed + 1));
                for (int down = 1; down <= length; down++) {
                    boolean any = false;
                    for (int i = u; i < u + 2; i++) {
                        if (has(i, v - down) && role(i, v - down) == BlockRole.ASHLAR && depth(i, v - down) <= depth(i, v)) {
                            role[(v - down) * wide + i - u0] = BlockRole.STREAK;
                            any = true;
                        }
                    }
                    if (!any) {
                        break;
                    }
                }
            }
        }
        return this;
    }

    private boolean drips(int u, int v) {
        BlockRole r = role(u, v);
        return (r == BlockRole.BELT || r == BlockRole.TRIM) && role(u, v - 1) == BlockRole.ASHLAR;
    }

    /** Wet feet: one to three courses, in long soft waves. */
    public ReliefSheet moss(int seed) {
        for (int u = u0; u < u0 + wide; u++) {
            int cell = Math.floorDiv(u, 6);
            double t = (Math.floorMod(u, 6) + 0.5) / 6.0;
            double wave = chance(cell, 0, seed) * (1.0 - t) + chance(cell + 1, 0, seed) * t;
            for (int v = 0; v < Math.min(3, (int) (wave * 4.0)); v++) {
                if (role(u, v) == BlockRole.PLINTH || role(u, v) == BlockRole.ANCIENT_WALL) {
                    role[v * wide + u - u0] = BlockRole.MOSS;
                }
            }
        }
        return this;
    }

    /** Where stones and bolts have struck: bowls in the wall, 4 to 20 blocks up. Only for walls that look at the enemy. */
    public ReliefSheet scars(int seed) {
        int pitch = 22;
        for (int cell = Math.floorDiv(u0, pitch); cell * pitch < u0 + wide; cell++) {
            if (chance(cell, 7, seed) > 0.6) {
                continue;
            }
            double cu = (cell + 0.2 + 0.6 * chance(cell, 1, seed)) * pitch;
            double cv = 7.0 + 10.0 * chance(cell, 2, seed);
            double r = 2.2 + 1.3 * chance(cell, 3, seed);
            stroke((int) (cu - 4), (int) (cv - 4), (int) (cu + 5), (int) (cv + 5), (u, v) -> Math.hypot(u - cu, v - cv) <= r && v >= 4.0 && v <= 20.0,
                    (u, v, was) -> was - (Math.hypot(u + 0.5 - cu, v + 0.5 - cv) < r - 1.4 ? 2 : 1), BlockRole.SCAR);
        }
        return this;
    }
}
