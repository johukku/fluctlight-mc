package com.fluctlight.mc.core.legion;

/**
 * Five lengths of cloth on a string: each follows the one above it a little later, is pushed back by the ride and the
 * wind, and falls forward again when the wearer stops. Angles only, relative to the wearer; client side, but free of
 * everything that belongs to the game.
 *
 * The ride decides where the whole cloak would come to rest. That news travels from the collar to the hem, and every
 * length swings toward its place on a soft spring, taking part of the swing of the one above. So a stop shows at the
 * collar first and at the hem last, and nothing can build up: every length obeys bounded input on a damped spring.
 */
public final class CloakChain {
    public static final int SEGMENTS = 5;
    /** No length ever leans further into the back than this, in degrees. */
    public static final double INTO_BACK = -4.0;
    /** And none ever flies higher than this, in degrees from hanging straight down. */
    public static final double HIGHEST = 115.0;

    /** A cloak that hangs still stands off the back by this much. */
    private static final double HANG = 3.0;
    /** The push of the ride against the weight of the cloth, for one block per tick. */
    private static final double DRAG = 9.0;
    /** Falling this fast, in blocks per tick, lifts it half of the way up. */
    private static final double HALF_LIFT = 0.7;
    private static final double WIDEST_ROLL = 38.0;
    /** At this speed it flutters in full. */
    private static final double FULL_FLUTTER = 0.62;

    /** Where each length stands when the cloak as a whole stands at 1. The hem droops a little again. */
    private static final double[] PITCH_SHAPE = {0.46, 0.76, 0.95, 1.03, 0.99};
    /** The collar is pinned to the shoulders, the hem is free. */
    private static final double[] ROLL_SHAPE = {0.10, 0.24, 0.44, 0.70, 1.0};
    private static final double[] FLUTTER_SHAPE = {0.15, 0.4, 0.7, 1.0, 1.35};

    private static final double NEWS_AT_COLLAR = 0.40;
    private static final double NEWS_DOWNWARD = 0.62;
    private static final double SPRING = 0.17;
    private static final double DAMPING = 0.33;
    /** How much of the swing of the length above goes over to this one. */
    private static final double CARRY = 0.55;

    private final double[] pitchGoal = new double[SEGMENTS];
    private final double[] pitchAt = new double[SEGMENTS];
    private final double[] pitchSpeed = new double[SEGMENTS];
    private final double[] rollGoal = new double[SEGMENTS];
    private final double[] rollAt = new double[SEGMENTS];
    private final double[] rollSpeed = new double[SEGMENTS];

    /** What is seen, in degrees against the body: now, and one tick ago. */
    private final double[] pitchNow = new double[SEGMENTS];
    private final double[] pitchBefore = new double[SEGMENTS];
    private final double[] rollNow = new double[SEGMENTS];
    private final double[] rollBefore = new double[SEGMENTS];

    private double flutter;
    private double phase;

    public CloakChain() {
        settle();
    }

    /**
     * Moves everything on by one tick. Speeds are blocks per tick, seen from the body that wears the cloak. Whatever is
     * not a number counts as zero.
     *
     * @param forward  positive when it moves where it faces
     * @param sideways positive when it moves to its own left
     * @param vertical negative when it falls
     * @param yawRate  degrees the body turned in this tick, positive to its right, as the yaw of the game counts
     * @param wind     from -1 to 1, positive when it blows toward the wearer's right
     */
    public void step(double forward, double sideways, double vertical, double yawRate, double wind) {
        double ahead = bounded(forward, 4.0);
        double aside = bounded(sideways, 4.0);
        double up = bounded(vertical, 4.0);
        double turn = bounded(yawRate, 60.0);
        double air = bounded(wind, 1.0);

        double pitch = pitchWanted(ahead, up, air);
        double sway = aside * 2.2 + turn * 0.045 + air * 0.28;
        double roll = WIDEST_ROLL * sway / Math.sqrt(1.0 + sway * sway);

        // From the hem upward, so that each one hears what the one above it knew a tick ago.
        for (int i = SEGMENTS - 1; i > 0; i--) {
            pitchGoal[i] += (pitchGoal[i - 1] - pitchGoal[i]) * NEWS_DOWNWARD;
            rollGoal[i] += (rollGoal[i - 1] - rollGoal[i]) * NEWS_DOWNWARD;
            swing(pitchAt, pitchSpeed, i, PITCH_SHAPE[i] * pitchGoal[i]
                    + CARRY * (pitchAt[i - 1] - PITCH_SHAPE[i - 1] * pitchGoal[i - 1]));
            swing(rollAt, rollSpeed, i, ROLL_SHAPE[i] * rollGoal[i]
                    + CARRY * (rollAt[i - 1] - ROLL_SHAPE[i - 1] * rollGoal[i - 1]));
        }
        pitchGoal[0] += (pitch - pitchGoal[0]) * NEWS_AT_COLLAR;
        rollGoal[0] += (roll - rollGoal[0]) * NEWS_AT_COLLAR;
        swing(pitchAt, pitchSpeed, 0, PITCH_SHAPE[0] * pitchGoal[0]);
        swing(rollAt, rollSpeed, 0, ROLL_SHAPE[0] * rollGoal[0]);

        double ride = Math.min(1.0, Math.sqrt(ahead * ahead + aside * aside + up * up) / FULL_FLUTTER);
        flutter += (2.8 * ride + 0.9 * Math.abs(air) - flutter) * 0.2;
        phase = (phase + 0.16 + 0.70 * ride) % (2.0 * Math.PI);
        show();
    }

    /** Lets everything hang still, for example after a teleport. */
    public void settle() {
        for (int i = 0; i < SEGMENTS; i++) {
            pitchGoal[i] = HANG;
            pitchAt[i] = PITCH_SHAPE[i] * HANG;
            pitchSpeed[i] = 0.0;
            rollGoal[i] = rollAt[i] = rollSpeed[i] = 0.0;
        }
        flutter = 0.0;
        phase = 0.0;
        show();
        show(); // twice: there is no movement to show between then and now
    }

    /** Radians by which this length is lifted away from the back, measured from the one above it. */
    public float pitch(int segment, float partialTick) {
        return joint(pitchBefore, pitchNow, segment, partialTick);
    }

    /** Radians by which it swings sideways, measured from the one above it. Positive: toward the wearer's right. */
    public float roll(int segment, float partialTick) {
        return joint(rollBefore, rollNow, segment, partialTick);
    }

    /** Degrees at which the cloak as a whole would come to rest. */
    private static double pitchWanted(double ahead, double up, double air) {
        double push = DRAG * Math.max(0.0, ahead) * ahead;
        double back = Math.toDegrees(Math.atan2(push, 1.0 + Math.max(0.0, up)));
        double standing = Math.max(back, HANG * (1.0 + Math.min(0.0, ahead)) + 2.0 * Math.abs(air));
        double fall = Math.max(0.0, -up) / HALF_LIFT;
        double lift = fall * fall / (1.0 + fall * fall);
        return standing + (HIGHEST - 10.0 - standing) * lift;
    }

    private static void swing(double[] at, double[] speed, int i, double goal) {
        speed[i] += (goal - at[i]) * SPRING - speed[i] * DAMPING;
        at[i] = Math.max(-180.0, Math.min(180.0, at[i] + speed[i]));
    }

    private void show() {
        for (int i = 0; i < SEGMENTS; i++) {
            pitchBefore[i] = pitchNow[i];
            rollBefore[i] = rollNow[i];
            pitchNow[i] = againstTheBack(pitchAt[i] + flutter * FLUTTER_SHAPE[i] * Math.sin(phase - 1.15 * i));
            rollNow[i] = Math.max(-60.0, Math.min(60.0, rollAt[i]));
        }
    }

    /** The back gives way like flesh under cloth: the closer to it, the harder it pushes. No bump when they meet. */
    private static double againstTheBack(double degrees) {
        if (degrees >= 0.0) {
            return Math.min(HIGHEST, degrees);
        }
        return INTO_BACK * (1.0 - Math.exp(degrees / -INTO_BACK));
    }

    private static float joint(double[] before, double[] now, int i, float partialTick) {
        double t = partialTick >= 0.0f ? Math.min(1.0, partialTick) : 0.0;
        double own = before[i] + (now[i] - before[i]) * t;
        double above = i == 0 ? 0.0 : before[i - 1] + (now[i - 1] - before[i - 1]) * t;
        return (float) Math.toRadians(own - above);
    }

    private static double bounded(double value, double limit) {
        return Double.isFinite(value) ? Math.max(-limit, Math.min(limit, value)) : 0.0;
    }
}
