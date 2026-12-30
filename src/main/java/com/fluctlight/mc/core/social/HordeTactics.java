package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.mind.TacticalMind;

/**
 * How many who are after the same one share the ground around it, instead of walking behind each other. Bearings are
 * angles as seen from the target, in radians. Nobody has to cross the way of another: whoever is next to someone on
 * the circle stays next to them.
 */
public final class HordeTactics {
    /** More than this do not find room at arm's length. */
    public static final int INNER = 8;
    /** Where the first ones stand, and how much farther out the others wait for a gap. */
    public static final double RING = 2.2;
    public static final double SECOND_RING = 1.8;
    /** One that stands no farther than this from its place goes straight for the target. */
    public static final double ON_STATION = Math.toRadians(24.0);
    /** The way around is walked in legs of at most this angle, each of them a bit closer. */
    private static final double LEG = Math.toRadians(45.0);
    private static final double CLOSER = 0.78;
    private static final double WIDEST_FAN = Math.toRadians(130.0);

    private static final double FULL = Math.PI * 2.0;

    private HordeTactics() {
    }

    /**
     * Spreads everyone evenly around the target, turned so that all of them together walk as little as possible.
     *
     * @param bearings where each of them is now
     * @param slots    receives where each of them should come from, between -pi and pi
     */
    public static void surround(double[] bearings, int count, double[] slots) {
        if (count <= 0) {
            return;
        }
        int[] order = around(bearings, count);
        double step = FULL / count;
        double start = bearings[order[0]];
        double turn = 0.0;
        for (int i = 0; i < count; i++) {
            turn += unwrapped(bearings[order[i]], start) - i * step;
        }
        turn /= count;
        for (int i = 0; i < count; i++) {
            slots[order[i]] = TacticalMind.wrap(start + turn + i * step);
        }
    }

    /**
     * Opens a line of shooters: everyone stays on the side where they are, but no two of them closer than the gap.
     * Whoever has room already stays where it is.
     *
     * @param gap the angle between neighbors; less if there are too many for one side
     */
    public static void fan(double[] bearings, int count, double gap, double[] slots) {
        if (count <= 0) {
            return;
        }
        int[] order = around(bearings, count);
        double step = count == 1 ? 0.0 : Math.min(gap, WIDEST_FAN / (count - 1));
        double start = bearings[order[0]];
        // Pool neighbors who are too close until every pool has room: the smallest moves that do it
        double[] mean = new double[count];
        int[] size = new int[count];
        int pools = 0;
        for (int i = 0; i < count; i++) {
            mean[pools] = unwrapped(bearings[order[i]], start) - i * step;
            size[pools++] = 1;
            while (pools > 1 && mean[pools - 2] > mean[pools - 1]) {
                int both = size[pools - 2] + size[pools - 1];
                mean[pools - 2] = (mean[pools - 2] * size[pools - 2] + mean[pools - 1] * size[pools - 1]) / both;
                size[pools - 2] = both;
                pools--;
            }
        }
        for (int p = 0, i = 0; p < pools; p++) {
            for (int k = 0; k < size[p]; k++, i++) {
                slots[order[i]] = TacticalMind.wrap(start + mean[p] + i * step);
            }
        }
    }

    /** How far from the target the one with this place in the row stands. */
    public static double radius(int place, int count) {
        return count > INNER && (place & 1) == 1 ? RING + SECOND_RING : RING;
    }

    public static boolean onStation(double own, double slot) {
        return Math.abs(TacticalMind.wrap(slot - own)) <= ON_STATION;
    }

    /**
     * The next leg of the way in: around and closer at the same time, so that a horde closes like a hand.
     *
     * @param own      from where it comes now
     * @param distance how far it is from the target now
     */
    public static void approach(double targetX, double targetZ, double own, double distance, double slot, double radius,
                                HerdTactics.Spot out) {
        double turn = TacticalMind.wrap(slot - own);
        double leg = own + Math.max(-LEG, Math.min(LEG, turn));
        double reach = Math.max(radius, distance * CLOSER);
        out.x = targetX + Math.cos(leg) * reach;
        out.z = targetZ + Math.sin(leg) * reach;
    }

    /** The angle from one bearing on to the next, always forward. */
    private static double unwrapped(double angle, double from) {
        double d = (angle - from) % FULL;
        return d < 0.0 ? d + FULL : d;
    }

    /** Everyone in the order in which they stand around the target, beginning behind the widest gap. */
    private static int[] around(double[] bearings, int count) {
        int[] order = new int[count];
        for (int i = 0; i < count; i++) {
            int at = i;
            double own = unwrapped(bearings[i], 0.0);
            while (at > 0 && unwrapped(bearings[order[at - 1]], 0.0) > own) {
                order[at] = order[at - 1];
                at--;
            }
            order[at] = i;
        }
        int first = 0;
        double widest = -1.0;
        for (int i = 0; i < count; i++) {
            double before = bearings[order[(i + count - 1) % count]];
            double gap = count == 1 ? FULL : unwrapped(bearings[order[i]], before);
            if (i == 0 && gap == 0.0 && count > 1 && unwrapped(bearings[order[count - 1]], bearings[order[0]]) == 0.0) {
                gap = FULL; // all of them in one line
            }
            if (gap > widest + 1e-12) {
                widest = gap;
                first = i;
            }
        }
        int[] turned = new int[count];
        for (int i = 0; i < count; i++) {
            turned[i] = order[(first + i) % count];
        }
        return turned;
    }
}
