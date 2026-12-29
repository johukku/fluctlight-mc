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
    private static final double MIN_STEP = 1.5;
    private static final double MAX_STEP = 3.5;

    private FireLane() {
    }

    /**
     * @param low  height of the bystander's feet
     * @param high height of the top of the bystander's head
     * @return whether someone at (px, pz) stands between the shooter and the target
     */
    public static boolean isBlockedBy(double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                                      double px, double low, double high, double pz) {
        double t = along(fromX, fromZ, toX, toZ, px, pz);
        if (t <= 0.0 || t >= 1.0) {
            return false;
        }
        double lineY = fromY + (toY - fromY) * t;
        return lineY >= low - HEIGHT_MARGIN && lineY <= high + HEIGHT_MARGIN
                && Math.abs(offset(fromX, fromZ, toX, toZ, px, pz)) < HALF_WIDTH;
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
        double t = Math.min(0.9, Math.max(0.0, along(fromX, fromZ, toX, toZ, px, pz)));
        double missing = HALF_WIDTH + side * offset(fromX, fromZ, toX, toZ, px, pz);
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
