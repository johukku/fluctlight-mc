package com.fluctlight.mc.core.legion;

/**
 * Few against many: the one of them who has strayed farthest from its friends is dealt with first, by everybody at once,
 * and then the next.
 */
public final class FocusChoice {
    /** Farther than this from its friends nobody is any more alone. */
    public static final double ALONE_AT = 14.0;
    /** Farther away than this it is nobody's business yet. */
    public static final double WITHIN = 28.0;
    /** What a block of distance from the squad costs, against a block between it and its friends. */
    public static final double DISTANCE_COSTS = 0.45;
    /** Nobody on foot catches a horse that runs. */
    public static final double RUNNING_COSTS = 9.0;
    /** Another one has to be this much better before everyone turns to it. */
    public static final double STAYS_WITH = 4.0;

    private FocusChoice() {
    }

    /** The higher, the sooner. */
    public static double score(double isolation, double distance, boolean running, boolean current) {
        return Math.min(isolation, ALONE_AT) - DISTANCE_COSTS * distance - (running ? RUNNING_COSTS : 0.0) + (current ? STAYS_WITH : 0.0);
    }

    /**
     * @param x       where the enemies are
     * @param running which of them ride past at speed
     * @param count   how many there are
     * @param current the one it has been until now, or -1
     * @return which one it is, or -1 if nobody is near enough
     */
    public static int pick(double[] x, double[] z, boolean[] running, int count, double fromX, double fromZ, int current) {
        int best = -1;
        double most = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++) {
            double distance = Math.hypot(x[i] - fromX, z[i] - fromZ);
            if (!(distance <= WITHIN)) {
                continue;
            }
            double score = score(isolation(x, z, count, i), distance, running[i], i == current);
            if (score > most) {
                most = score;
                best = i;
            }
        }
        return best;
    }

    /** Distance to the nearest friend; {@link #ALONE_AT} if it has none or none is nearer. */
    public static double isolation(double[] x, double[] z, int count, int who) {
        double nearest = ALONE_AT;
        for (int i = 0; i < count; i++) {
            if (i != who) {
                nearest = Math.min(nearest, Math.hypot(x[i] - x[who], z[i] - z[who]));
            }
        }
        return nearest;
    }
}
