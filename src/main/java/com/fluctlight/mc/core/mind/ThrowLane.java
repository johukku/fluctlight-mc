package com.fluctlight.mc.core.mind;

/** Who stands in the way of something light thrown by hand over a few blocks. Such a throw goes in a low arc. */
public final class ThrowLane {
    /** Half of gravity times time squared, for how fast an arm throws: grows with the square of the distance. */
    private static final double RISE = 0.0047;

    private ThrowLane() {
    }

    /** How high the arc rises above the straight line in its middle. */
    public static double apex(double distance) {
        return RISE * distance * distance;
    }

    /**
     * Whether someone at (px, pz) would be hit, either by the arc or by a throw that falls short of it.
     *
     * @param low  height of the bystander's feet
     * @param high height of the top of the bystander's head
     */
    public static boolean isBlockedBy(double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                                      double px, double low, double high, double pz, double halfWidth) {
        if (FireLane.isBlockedBy(fromX, fromY, fromZ, toX, toY, toZ, px, low, high, pz, halfWidth)) {
            return true;
        }
        double t = FireLane.along(fromX, fromZ, toX, toZ, px, pz);
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        double lift = 4.0 * apex(Math.sqrt(dx * dx + dz * dz)) * t * (1.0 - t);
        return FireLane.isBlockedBy(fromX, fromY + lift, fromZ, toX, toY + lift, toZ, px, low, high, pz, halfWidth);
    }
}
