package com.fluctlight.mc.core.mind;

/**
 * Geometry of a shot: who stands in the way, and to which side the shooter has to step. A question about
 * bodies, not about walls; it costs no raycast.
 */
public final class FireLane {
    /** Half the width kept free of friends: half a body plus the spread of an arrow. */
    public static final double HALF_WIDTH = 0.95;
    /** Arrows fly in an arc, and heads and feet move. */
    private static final double HEIGHT_MARGIN = 0.6;
    /** Half a body, what an arrow counts as a hit beside it, and a little more. */
    private static final double BODY = 0.75;
    private static final double MAX_HALF_WIDTH = 1.5;
    /** For those who would rather not throw at all than hit one of their own. */
    public static final double CAREFUL_HALF_WIDTH = 2.4;
    /** Half as wide as most: a person, a pillager. */
    private static final double SLIM = 0.3;
    /** Sideways per block and point of inaccuracy, as projectiles have it. */
    private static final double SPREAD = 0.0172275;
    private static final double MIN_STEP = 1.5;
    private static final double MAX_STEP = 3.5;

    private FireLane() {
    }

    /** Half the width to keep free at this distance from the shooter: arrows spread the farther they fly. */
    public static double halfWidth(double distance, double inaccuracy) {
        return halfWidth(distance, inaccuracy, 2.0 * SLIM, false);
    }

    /**
     * @param friendWidth how wide the one is who must not be hit: a ravager takes more room than a pillager
     * @param careful     waits for a wide lane rather than taking the small risk of a stray shot
     */
    public static double halfWidth(double distance, double inaccuracy, double friendWidth, boolean careful) {
        double spread = Math.min(careful ? CAREFUL_HALF_WIDTH : MAX_HALF_WIDTH, Math.max(HALF_WIDTH, BODY + SPREAD * inaccuracy * distance));
        return spread + Math.max(0.0, 0.5 * friendWidth - SLIM);
    }

    public static boolean isBlockedBy(double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                                      double px, double low, double high, double pz) {
        return isBlockedBy(fromX, fromY, fromZ, toX, toY, toZ, px, low, high, pz, HALF_WIDTH);
    }

    /**
     * @param low  height of the bystander's feet
     * @param high height of the top of the bystander's head
     * @return whether someone at (px, pz) stands between the shooter and the target
     */
    public static boolean isBlockedBy(double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                                      double px, double low, double high, double pz, double halfWidth) {
        double t = along(fromX, fromZ, toX, toZ, px, pz);
        if (t <= 0.0 || t >= 1.0) {
            return false;
        }
        double lineY = fromY + (toY - fromY) * t;
        return lineY >= low - HEIGHT_MARGIN && lineY <= high + HEIGHT_MARGIN
                && Math.abs(offset(fromX, fromZ, toX, toZ, px, pz)) < halfWidth;
    }

    /**
     * The side to step to so that the bystander leaves the lane by the shorter way, or {@code undecided} if they
     * stand right in the middle of it.
     */
    public static int clearSide(double fromX, double fromZ, double toX, double toZ, double px, double pz, int undecided) {
        double off = offset(fromX, fromZ, toX, toZ, px, pz);
        return Math.abs(off) < 0.05 ? undecided : (off > 0.0 ? -1 : 1);
    }

    /** How far to step to that side. A friend close to the target hides it from a wider angle. */
    public static double stepLength(double fromX, double fromZ, double toX, double toZ, double px, double pz, int side) {
        return stepLength(fromX, fromZ, toX, toZ, px, pz, side, HALF_WIDTH);
    }

    public static double stepLength(double fromX, double fromZ, double toX, double toZ, double px, double pz, int side,
                                    double halfWidth) {
        double t = Math.min(0.9, Math.max(0.0, along(fromX, fromZ, toX, toZ, px, pz)));
        double missing = halfWidth + side * offset(fromX, fromZ, toX, toZ, px, pz);
        return Math.min(MAX_STEP, Math.max(MIN_STEP, missing / (1.0 - t) + 0.4));
    }

    /** Position along the lane: 0 at the shooter, 1 at the target. */
    private static double along(double fromX, double fromZ, double toX, double toZ, double px, double pz) {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        double len2 = dx * dx + dz * dz;
        return len2 < 1e-6 ? -1.0 : ((px - fromX) * dx + (pz - fromZ) * dz) / len2;
    }

    /** Signed distance from the lane, positive on side +1 (see {@link TacticalMind}). */
    private static double offset(double fromX, double fromZ, double toX, double toZ, double px, double pz) {
        double ux = fromX - toX;
        double uz = fromZ - toZ;
        double len = Math.sqrt(ux * ux + uz * uz);
        return len < 1e-3 ? 0.0 : ((px - fromX) * -uz + (pz - fromZ) * ux) / len;
    }
}
