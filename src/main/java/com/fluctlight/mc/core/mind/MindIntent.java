package com.fluctlight.mc.core.mind;

/**
 * What the animal is trying to do. Exactly one holds at a time.
 */
public enum MindIntent {
    /** The body belongs to vanilla for now: reflexes, owner's orders, breeding, work, vanilla combat. */
    YIELD,
    REST,
    WANDER,
    FOLLOW,
    /** Walk to where the partner was last seen or heard, then look around there. */
    SEARCH_LAST_SEEN,
    /** The way is blocked: stop, watch, and try again later. */
    WAIT_BLOCKED,
    /** Take a position around someone under threat. */
    GUARD,
    RESCUE,
    RETREAT,
    KEEP_DISTANCE,
    APPROACH,
    INVESTIGATE,
    /** Stand still and look on purpose. */
    WATCH,
    STALK,
    /** Together or alone after prey, out of hunger. */
    HUNT,
    FAREWELL,
    /** Life after the bond was let go: own territory, no following. */
    INDEPENDENT_LIFE
}
