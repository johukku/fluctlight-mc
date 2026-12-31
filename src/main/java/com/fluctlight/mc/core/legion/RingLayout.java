package com.fluctlight.mc.core.legion;

/**
 * Where each place of a ring is: shields and halberds take turns on the outside, the points a little behind the edges of
 * the shields, and everyone looks away from the middle. Shooters and great blades share the inside. There is no front and
 * no flank, and whoever rides around it has the same in front of it all the way.
 *
 * Angles are radians from the direction in which the ring was formed; every row is numbered the way they grow.
 */
public record RingLayout(FormationDoctrine.Profile profile, int shields, int halberds, int shooters, int reserves) {
    /** Fewer shields than this do not close a ring. */
    public static final int LEAST_SHIELDS = 3;
    private static final double INSIDE_APART = 1.25;
    /** The middle belongs to whoever carries the banner. */
    private static final double INSIDE_LEAST = 0.9;

    /** How many stand on the outside. */
    public int posts() {
        return shields + halberds;
    }

    public double innerRadius() {
        return Math.max(INSIDE_LEAST, (shooters + reserves) * INSIDE_APART / (2.0 * Math.PI));
    }

    public double shieldRadius() {
        return Math.max(innerRadius() + profile.shooterRowOffset(), posts() * profile.frontSpacing() / (2.0 * Math.PI));
    }

    public double halberdRadius() {
        return shieldRadius() - profile.halberdRowOffset();
    }

    public double shieldAngle(int i) {
        return angle(place(i, halberds, posts(), false), posts(), 0.0);
    }

    public double halberdAngle(int i) {
        return angle(place(i, halberds, posts(), true), posts(), 0.0);
    }

    /** Behind the gaps of the ring, as far as the numbers allow. */
    public double shooterAngle(int i) {
        return angle(place(i, reserves, shooters + reserves, false), shooters + reserves, 0.5);
    }

    public double reserveAngle(int i) {
        return angle(place(i, reserves, shooters + reserves, true), shooters + reserves, 0.5);
    }

    private static double angle(int place, int places, double shift) {
        return places == 0 ? 0.0 : (place + shift) * 2.0 * Math.PI / places;
    }

    /**
     * Two kinds share a circle as evenly as they can.
     *
     * @param some how many of all there are of the one kind
     * @param one  whether the i-th of that kind is meant, or of the others
     */
    private static int place(int i, int some, int all, boolean one) {
        int seen = 0;
        for (int k = 0; k < all; k++) {
            boolean is = (k + 1) * some / all > k * some / all;
            if (is == one && seen++ == i) {
                return k;
            }
        }
        return 0;
    }
}
