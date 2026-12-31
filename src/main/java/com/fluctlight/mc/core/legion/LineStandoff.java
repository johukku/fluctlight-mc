package com.fluctlight.mc.core.legion;

/**
 * How near a line on foot goes to the enemy. Black iron always goes all the way, crossbows or none: they shoot on the
 * way there. The white line waits within bowshot for as long as its horses do the work, and goes in when they are gone
 * or when the enemy is upon it anyway. Nobody but shooters without a wall stays at a distance for good.
 */
public final class LineStandoff {
    /** From the front row to the nearest enemy on foot: within reach of every shield. */
    public static final double AT_ARMS = 2.0;
    /** Where the white line waits for its horses. */
    public static final double ANCHOR = 10.5;
    /** Nearer than this the enemy has come to fight, and there is nothing left to wait for. */
    public static final double CLOSES_IN = 8.0;
    /** Where shooters stop who have no wall in front of them. */
    public static final double SHOOTING_DISTANCE = 11.0;
    /** From here on they shoot from where they are. */
    public static final double SHOOTING_LIMIT = 17.0;
    /** Nearer than this no wall opens for a volley any more. */
    public static final double NO_VOLLEY_WITHIN = 3.5;
    /** So long a marching line stands still for a volley that is due, and no longer. */
    public static final long HALTS_FOR = 30L;
    /** Everyone this near is fought hand to hand. */
    public static final double LOCKED_WITHIN = 4.5;

    private LineStandoff() {
    }

    /**
     * How far from the nearest enemy on foot the line wants to stand. If that is more than the distance it has, it
     * stays: a line never walks backwards.
     *
     * @param presses   whether it goes in whatever happens, as black iron does
     * @param walled    whether shields stand in front
     * @param shooters  whether there is anyone who shoots
     * @param ownRiders how many of its own side are still on a horse near here
     */
    public static double keep(boolean presses, boolean walled, boolean shooters, int ownRiders, double distance) {
        if (!walled && shooters) {
            return distance > SHOOTING_LIMIT ? SHOOTING_DISTANCE : distance;
        }
        if (presses || ownRiders <= 0 || distance <= CLOSES_IN) {
            return AT_ARMS;
        }
        return ANCHOR;
    }

    /** Whether a volley is worth standing still for at this distance. */
    public static boolean isWithinVolley(double distance) {
        return distance > NO_VOLLEY_WITHIN && distance <= SHOOTING_LIMIT;
    }

    /** How far a soldier in the line may step out toward an enemy once it is hand to hand: further than while it waits. */
    public static double pressLeash(double leash, double press, boolean locked) {
        return locked ? Math.max(leash, press) : leash;
    }
}
