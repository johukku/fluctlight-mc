package com.fluctlight.mc.core.legion;

/**
 * Riding around somebody. One point runs around the enemy for the whole squad, every rider keeps its own distance to
 * that point, and thereby to the others: far apart all around, or close behind each other. Angles are radians, growing
 * from +x to +z.
 */
public final class CavalryOrbit {
    /** How fast the point goes, in blocks per tick: a canter that everyone can keep up with. */
    public static final double PACE = 0.36;
    public static final double FASTEST = 0.50;
    public static final double SLOWEST = 0.16;
    /** From horse to horse, one behind the other. */
    public static final double NOSE_TO_TAIL = 2.8;
    /** Those who wait for the bows stay within this angle to either side of them. */
    public static final double BESIDE_THE_BOWS = Math.toRadians(80.0);

    /** So far from the circle it rides straight toward it. */
    private static final double STEERS_WITHIN = 5.0;
    /** Radians behind its place at which it rides as fast as it can. */
    private static final double HURRIES_AT = 0.5;

    /** Where to, as a direction of length 1, and how fast. */
    public static final class Rein {
        public double x;
        public double z;
        public double pace;
    }

    private CavalryOrbit() {
    }

    /**
     * How far from the middle of the enemy the circle is.
     *
     * @param spread how far the enemy stands from its own middle
     */
    public static double radius(CavalryPosture posture, double spread) {
        return posture == CavalryPosture.CLUSTER_SKIRMISH ? clamp(spread + 13.0, 14.0, 20.0) : clamp(spread + 13.0, 16.0, 22.0);
    }

    /** How far ahead of the point the place of this rider is. */
    public static double offset(CavalryPosture posture, int rider, int riders, double radius) {
        if (riders <= 1) {
            return 0.0;
        }
        return posture == CavalryPosture.CLUSTER_SKIRMISH
                ? (rider - (riders - 1) / 2.0) * NOSE_TO_TAIL / radius
                : 2.0 * Math.PI * rider / riders;
    }

    /** Radians per tick. */
    public static double turning(double radius) {
        return PACE / radius;
    }

    /**
     * @param dx     from the middle of the circle to the rider
     * @param wanted the angle at which it should be by now
     * @param way    1 or -1: which way round they ride
     */
    public static void steer(double dx, double dz, double radius, double wanted, int way, Rein out) {
        double d = Math.sqrt(dx * dx + dz * dz);
        double nx = d < 1.0e-6 ? 1.0 : dx / d;
        double nz = d < 1.0e-6 ? 0.0 : dz / d;
        double behind = wrap(wanted - Math.atan2(nz, nx)) * way;
        // Whoever is far ahead of its place gets there sooner the other way round
        int round = behind < -Math.PI / 2.0 ? -way : way;
        double lag = round == way ? behind : -behind;
        double inward = clamp((d - radius) / STEERS_WITHIN, -1.0, 1.0);
        double along = 1.0 - 0.6 * Math.abs(inward);
        double x = -nz * round * along - nx * inward;
        double z = nx * round * along - nz * inward;
        double length = Math.sqrt(x * x + z * z);
        out.x = x / length;
        out.z = z / length;
        double share = clamp(lag / HURRIES_AT, -1.0, 1.0);
        out.pace = share >= 0.0 ? PACE + (FASTEST - PACE) * share : PACE + (PACE - SLOWEST) * share;
    }

    /** To between -pi and pi. */
    public static double wrap(double angle) {
        double a = angle % (2.0 * Math.PI);
        return a > Math.PI ? a - 2.0 * Math.PI : a < -Math.PI ? a + 2.0 * Math.PI : a;
    }

    private static double clamp(double v, double least, double most) {
        return Math.max(least, Math.min(most, v));
    }
}
