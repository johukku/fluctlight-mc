package com.fluctlight.mc.core.mind;

/**
 * Urgency class of a pathfinding request. Waiting slowly promotes a request past fresher, more urgent ones.
 */
public enum PathLane {
    /** Rescue, retreat, farewell. */
    URGENT(0, 8),
    /** Following, searching, keeping a distance. */
    COMPANION(30, 10),
    /** Everyday wandering and curiosity. */
    AMBIENT(120, 20);

    private final int handicapTicks;
    private final int repathTicks;

    PathLane(int handicapTicks, int repathTicks) {
        this.handicapTicks = handicapTicks;
        this.repathTicks = repathTicks;
    }

    public int handicapTicks() {
        return handicapTicks;
    }

    /** Minimum ticks between two path computations of the same body in this lane. */
    public int repathTicks() {
        return repathTicks;
    }
}
