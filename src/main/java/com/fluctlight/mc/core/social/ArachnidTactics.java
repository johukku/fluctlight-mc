package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.mind.TacticalMind;

/**
 * How one hunts who does not want to be seen coming: around the eyes of the prey and in from the side or from behind.
 * Angles are seen from the prey, in radians.
 */
public final class ArachnidTactics {
    /** From this on (the cosine of the angle to where it looks) the prey sees it coming. */
    public static final double GAZE = 0.65;
    private static final double HALF_CONE = Math.acos(GAZE);
    /** This far around it is well out of the corner of the eye, and still on a short way in. */
    public static final double FLANK = Math.toRadians(105.0);
    /** The nearest to the gaze that anyone lies in wait. */
    private static final double EDGE = HALF_CONE + Math.toRadians(14.0);
    private static final double LEG = Math.toRadians(50.0);
    private static final double FULL = Math.PI * 2.0;

    private ArachnidTactics() {
    }

    /** @param lookX where the prey looks, on the ground plane; need not be of length one */
    public static boolean isSeen(double lookX, double lookZ, double preyX, double preyZ, double x, double z) {
        double dx = x - preyX;
        double dz = z - preyZ;
        double length = Math.sqrt((lookX * lookX + lookZ * lookZ) * (dx * dx + dz * dz));
        return length > 1e-6 && (lookX * dx + lookZ * dz) / length > GAZE;
    }

    /** The side on which it is out of sight sooner; {@code undecided} for one right before its eyes. */
    public static int side(double gaze, double own, int undecided) {
        double off = TacticalMind.wrap(own - gaze);
        return Math.abs(off) < 0.05 ? undecided : (off > 0.0 ? 1 : -1);
    }

    /** From where a single hunter comes in. One that is out of sight already may stay on its line. */
    public static double flank(double gaze, double own, int side) {
        double off = TacticalMind.wrap(own - gaze);
        return Math.abs(off) >= FLANK ? own : TacticalMind.wrap(gaze + side * FLANK);
    }

    /**
     * From where each of a swarm comes in: all of them out of sight, evenly around the back of the prey, and the first
     * two from opposite sides.
     *
     * @param bearings where each of them is now
     * @param slots    receives where each of them should come from, between -pi and pi
     */
    public static void ambush(double gaze, double[] bearings, int count, double[] slots) {
        double arc = (FULL - 2.0 * EDGE) / Math.max(1, count);
        // Neighbors stay neighbors; of all ways to deal out the places like that, the one with the shortest ways.
        // It stays the best one while they walk, so nobody changes its mind halfway
        int best = 0;
        double shortest = Double.MAX_VALUE;
        for (int shift = 0; shift < count; shift++) {
            double ways = 0.0;
            for (int i = 0; i < count; i++) {
                double turn = TacticalMind.wrap(place(gaze, arc, (rank(gaze, bearings, count, i) + shift) % count) - bearings[i]);
                ways += turn * turn;
            }
            if (ways < shortest - 1e-9) {
                shortest = ways;
                best = shift;
            }
        }
        for (int i = 0; i < count; i++) {
            slots[i] = TacticalMind.wrap(place(gaze, arc, (rank(gaze, bearings, count, i) + best) % count));
        }
    }

    private static double place(double gaze, double arc, int number) {
        return gaze + EDGE + (number + 0.5) * arc;
    }

    private static int rank(double gaze, double[] bearings, int count, int who) {
        double own = off(gaze, bearings[who]);
        int rank = 0;
        for (int k = 0; k < count; k++) {
            double other = off(gaze, bearings[k]);
            rank += other < own || (other == own && k < who) ? 1 : 0;
        }
        return rank;
    }

    private static double off(double gaze, double bearing) {
        double d = (bearing - gaze) % FULL;
        return d < 0.0 ? d + FULL : d;
    }

    /**
     * The next leg of the way around the prey, never straight through its view: one before its eyes goes sideways, one
     * out of sight stays out of it on the way to the other side.
     *
     * @param own    from where it comes now
     * @param wanted from where it wants to come
     */
    public static void circle(double preyX, double preyZ, double gaze, double own, double wanted, double radius,
                              HerdTactics.Spot out) {
        double turn = TacticalMind.wrap(wanted - own);
        double ownOff = TacticalMind.wrap(own - gaze);
        double wantedOff = TacticalMind.wrap(wanted - gaze);
        if (Math.abs(ownOff) > HALF_CONE && ownOff * wantedOff < 0.0) {
            // Behind its back, even if the way before its eyes is shorter
            turn = ownOff > 0.0 ? wantedOff - ownOff + FULL : wantedOff - ownOff - FULL;
        }
        double leg = own + Math.max(-LEG, Math.min(LEG, turn));
        out.x = preyX + Math.cos(leg) * radius;
        out.z = preyZ + Math.sin(leg) * radius;
    }

    public static boolean onStation(double own, double wanted) {
        return Math.abs(TacticalMind.wrap(wanted - own)) <= Math.toRadians(20.0);
    }
}
