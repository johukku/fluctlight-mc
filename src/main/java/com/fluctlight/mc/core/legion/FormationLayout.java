package com.fluctlight.mc.core.legion;

/**
 * Where each place of a line on foot is, counted from the middle of the shields: to the right of whoever looks at the
 * enemy, and back from the shields. Every row is numbered from left to right.
 *
 * A wall of tower shields opens in the middle only. The left half steps to the left and the right half to the right, half
 * a pace each: one shooter looks through the gap, the others past the two ends. No halberd ever stands in those lanes.
 *
 * @param opens whether the wall opens for a volley. If it does not, all shooters stand beside it
 */
public record FormationLayout(FormationDoctrine.Profile profile, int shields, int halberds, int shooters, int reserves, boolean opens) {
    /** From the end of an open wall to the first shooter beside it. */
    private static final double PAST_THE_END = 1.6;
    /** Whoever stands far out looks inward past the end of the wall: so much air has to be left there... */
    private static final double AIR = 0.9;
    /** ...when the enemy is this far before the middle of it. */
    private static final double SHOT_AT = 11.0;
    private static final double SHOOTERS_APART = 1.3;
    /** Great blades need room to swing, and leave the shooter beside them a lane. */
    private static final double RESERVE_BESIDE = 1.5;
    private static final double RESERVES_APART = 1.6;

    /** Where the wall opens: between the two in the middle, or to the left of the one in the middle. */
    public double gap() {
        return shields == 0 ? 0.0 : (shields / 2 - shields / 2.0) * profile.frontSpacing();
    }

    public double shieldSide(int i) {
        return (i - (shields - 1) / 2.0) * profile.frontSpacing();
    }

    /** Between two shields each, and never in the gap through which a shooter looks. */
    public double halberdSide(int i) {
        double apart = profile.frontSpacing();
        if (shooters == 0 || !opens) {
            double between = (shields + halberds) % 2 == 0 ? apart / 2.0 : 0.0;
            return (i - (halberds - 1) / 2.0) * apart + between;
        }
        int left = halberds / 2;
        return i < left ? gap() - (left - i) * apart : gap() + (i - left + 1) * apart;
    }

    public double shooterSide(int i) {
        int left = shootersLeft();
        boolean middle = hasMiddleLane();
        if (i < left) {
            return -firstBeside(-leftEnd()) - (left - 1 - i) * SHOOTERS_APART;
        }
        if (middle && i == left) {
            return gap();
        }
        return firstBeside(rightEnd()) + (i - left - (middle ? 1 : 0)) * SHOOTERS_APART;
    }

    /** On both wings, outside of everybody else. */
    public double reserveSide(int i) {
        int left = reserves / 2;
        if (i < left) {
            double wing = shootersLeft() > 0 ? shooterSide(0) : leftEnd();
            return wing - RESERVE_BESIDE - (left - 1 - i) * RESERVES_APART;
        }
        boolean beside = shooters - shootersLeft() - (hasMiddleLane() ? 1 : 0) > 0;
        double wing = beside ? shooterSide(shooters - 1) : rightEnd();
        return wing + RESERVE_BESIDE + (i - left) * RESERVES_APART;
    }

    /** From the front to the last row that is there. */
    public double depth() {
        return shields == 0 ? 0.0 : shooters > 0 ? profile.shooterRowOffset() : halberds + reserves > 0 ? profile.halberdRowOffset() : 0.0;
    }

    /** From the middle to the farther end of shields and halberds. */
    public double halfFront() {
        return Math.max(rightEnd(), -leftEnd());
    }

    private boolean hasMiddleLane() {
        return shooters > 0 && (opens || shields == 0);
    }

    private int shootersLeft() {
        return hasMiddleLane() ? (shooters - 1) / 2 : shooters / 2;
    }

    private double firstBeside(double end) {
        return shields == 0 ? SHOOTERS_APART
                : Math.max(end + PAST_THE_END, (end + AIR) * (SHOT_AT + profile.shooterRowOffset()) / SHOT_AT);
    }

    private double step() {
        return opens ? VolleyDrill.HALF_STEP : 0.0;
    }

    private double rightEnd() {
        double end = shields == 0 ? 0.0 : shieldSide(shields - 1) + step();
        return halberds == 0 || shields == 0 ? end : Math.max(end, halberdSide(halberds - 1));
    }

    private double leftEnd() {
        // A single shield steps to the right
        double end = shields == 0 ? 0.0 : shields == 1 ? gap() : shieldSide(0) - step();
        return halberds == 0 || shields == 0 ? end : Math.min(end, halberdSide(0));
    }
}
