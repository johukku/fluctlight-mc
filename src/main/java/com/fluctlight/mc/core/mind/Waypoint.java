package com.fluctlight.mc.core.mind;

/** A place on the ground to go to, and around which side of the opponent it leads. Rewritten in place. */
public final class Waypoint {
    public double x;
    public double z;
    /** See {@link TacticalMind}: +1 or -1, or 0 for straight ahead. */
    public int side;

    Waypoint set(double x, double z, int side) {
        this.x = x;
        this.z = z;
        this.side = side;
        return this;
    }
}
