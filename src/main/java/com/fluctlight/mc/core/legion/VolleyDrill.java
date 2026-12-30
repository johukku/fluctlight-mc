package com.fluctlight.mc.core.legion;

/**
 * How the wall and the crossbows behind it keep time: two knocks on the ground, the shields step half a pace apart,
 * three ranks shoot one after the other, the shields close. All of it counts from the first knock.
 */
public final class VolleyDrill {
    public static final int RANKS = 3;
    public static final long RANK_GAP = 6L;
    public static final long OPENS_AT = 12L;
    /** The first rank waits until the shields are really apart. */
    public static final long FIRST_SHOT = 16L;
    public static final long CLOSES_AT = 34L;
    /** From one first knock to the next. */
    public static final long CYCLE = 90L;
    /** Each shield moves this far to its side. */
    public static final double HALF_STEP = 0.55;

    private VolleyDrill() {
    }

    public static boolean isOpen(long age) {
        return age >= OPENS_AT && age < CLOSES_AT;
    }

    public static int rankOf(int ordinal) {
        return Math.floorMod(ordinal, RANKS);
    }

    public static long shotAt(int rank) {
        return FIRST_SHOT + RANK_GAP * Math.floorMod(rank, RANKS);
    }

    public static boolean isOver(long age) {
        return age < 0L || age >= CYCLE;
    }
}
