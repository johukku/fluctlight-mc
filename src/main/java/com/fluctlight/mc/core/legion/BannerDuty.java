package com.fluctlight.mc.core.legion;

/**
 * The great banner of a line, in numbers: how it falls, how far it holds people together, and who is the one to pick
 * it up. Four meters of ash and cloth take both hands: whoever carries it does nothing else.
 */
public final class BannerDuty {
    /** Height of the pole, in blocks. */
    public static final double HEIGHT = 4.0;
    /** From upright to the mud. */
    public static final int FALL_TICKS = 16;
    /** So long everything else on the field sounds far away. */
    public static final int HUSH_TICKS = 10;
    public static final double HUSH_RADIUS = 32.0;
    /** Whoever sees it this near feels as steady as at a rallying place. */
    public static final double RALLY_RADIUS = 12.0;
    /** From farther away nobody comes running for it. */
    public static final double CALL_RADIUS = 24.0;
    /** Near enough to take hold of the pole. */
    public static final double GRASP = 1.7;
    /** On one knee, both hands on the wood, until it stands again. */
    public static final int LIFT_TICKS = 12;
    /** So long it is the business of the squad it belonged to. After that anyone of its colors may have it. */
    public static final long OWN_SQUAD_FIRST = 100L;
    /** The hands that have just let go of it do not take it again before this. */
    public static final long LET_GO_FOR = 80L;

    private BannerDuty() {
    }

    /** Degrees from upright. It hesitates, and then it is quick; it lies still in the very tick it arrives. */
    public static double tilt(double age) {
        double t = Math.max(0.0, Math.min(1.0, age / FALL_TICKS));
        return 90.0 * t * t * (1.0 + t) / 2.0;
    }

    /** Degrees from upright while it is being raised, {@code age} ticks after it left the ground. */
    public static double liftTilt(double age) {
        double t = Math.max(0.0, Math.min(1.0, age / LIFT_TICKS));
        double left = 1.0 - t;
        return 90.0 * left * left * (1.0 + 2.0 * t);
    }

    public static boolean isDown(long age) {
        return age >= FALL_TICKS;
    }

    public static boolean isWithinRally(double dx, double dy, double dz) {
        return dx * dx + dy * dy + dz * dz <= RALLY_RADIUS * RALLY_RADIUS;
    }

    /** Whether it is anyone's to take who comes from another squad of the same colors. */
    public static boolean isFor(boolean sameSquad, long age) {
        return sameSquad || age >= OWN_SQUAD_FIRST;
    }

    /**
     * How well this one is suited to take it. Near counts most. One who shoots from behind is missed less in the line
     * than a shield, one who leads is missed most, and the wounded leave it to others.
     */
    public static float aptitude(double distance, float will, float deficit, boolean leads, boolean shoots) {
        float near = (float) (1.0 - Math.max(0.0, distance) / CALL_RADIUS);
        return near + 0.25f * will - 0.60f * deficit - (leads ? 0.60f : 0.0f) + (shoots ? 0.12f : 0.0f);
    }
}
