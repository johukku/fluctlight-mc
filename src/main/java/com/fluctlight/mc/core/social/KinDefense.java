package com.fluctlight.mc.core.social;

/**
 * When a large animal stands up for its own, and how far it goes: it steps in between, pushes away whoever comes
 * too close, and strikes only at one that has drawn blood. All of it ends a few steps from the one it stands for.
 */
public final class KinDefense {
    public static final float BOLD = 0.48f;
    public static final float HEALTHY = 0.45f;
    /** A mother bear does not ask how bold she is, only whether she can still stand. */
    public static final float BEAR_HEALTHY = 0.30f;
    /** Nobody farther than this from the one in danger is any of its business. */
    public static final double RADIUS = 8.0;
    /** An intruder between these two distances from a cub is warned; closer, it is charged. */
    public static final double WARN_RADIUS = 9.0;
    public static final double CHARGE_RADIUS = 6.0;
    /** A pack hunter this close to a calf is a threat, whatever it wants there. */
    public static final double CROWDING = 5.0;
    /** Close enough to go for it instead of standing in its way. */
    public static final double CONTACT = 4.0;

    public enum Answer {
        NONE,
        /** Rears up and growls, between the cub and the intruder. */
        WARN,
        /** Stands in between. */
        STAND,
        SHOVE,
        STRIKE;

        public boolean isContact() {
            return this == SHOVE || this == STRIKE;
        }
    }

    private KinDefense() {
    }

    /** Whether one of a herd has it in it to stand its ground. */
    public static boolean stands(HerdStyle style, boolean young, float boldness, float hp) {
        return style == HerdStyle.STALWART && !young && boldness >= BOLD && hp >= HEALTHY;
    }

    /**
     * @param toWard distance of the foe to the one in danger
     * @param toSelf distance of the foe to the defender
     * @param harmed the foe has hurt one of them
     * @param pet    the foe belongs to someone: it is pushed away, never hurt
     */
    public static Answer ofHerd(double toWard, double toSelf, boolean harmed, boolean pet) {
        if (toWard > RADIUS) {
            return Answer.NONE;
        }
        if (Math.min(toWard, toSelf) > CONTACT) {
            return Answer.STAND;
        }
        return harmed && !pet ? Answer.STRIKE : Answer.SHOVE;
    }

    /** @param hunting the foe is after the cub, or has hurt it: no more warnings */
    public static Answer ofBear(double toCub, boolean hunting, boolean pet) {
        if (toCub > WARN_RADIUS) {
            return Answer.NONE;
        }
        if (toCub > (hunting ? RADIUS : CHARGE_RADIUS)) {
            return Answer.WARN;
        }
        return hunting && !pet ? Answer.STRIKE : Answer.SHOVE;
    }
}
