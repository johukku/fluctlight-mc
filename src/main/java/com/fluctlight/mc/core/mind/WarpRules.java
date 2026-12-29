package com.fluctlight.mc.core.mind;

/**
 * When a pet may still use the vanilla teleport to its owner: only as an insurance against losing a bonded
 * companion, never to erase a distance the animal chose.
 */
public final class WarpRules {
    public static final double UNSEEN_DISTANCE = 24.0;
    public static final double ALWAYS_DISTANCE = 32.0;
    public static final float BONDED_LAMBDA = 0.35f;

    private WarpRules() {
    }

    /**
     * An animal that let its bond go neither follows nor teleports to its former owner. This holds in every
     * cortex mode and before the first thought, so it depends on nothing but the saved bond.
     */
    public static boolean mayFollowOwner(boolean released) {
        return !released;
    }

    /** Whether the answer depends on the owner seeing the pet (the only case worth a raycast). */
    public static boolean needsSight(double distanceSq) {
        return distanceSq >= UNSEEN_DISTANCE * UNSEEN_DISTANCE && distanceSq < ALWAYS_DISTANCE * ALWAYS_DISTANCE;
    }

    public static boolean mayWarp(double distanceSq, Sight ownerSeesPet, float lambda, boolean released, boolean deliberate) {
        if (!mayFollowOwner(released) || deliberate || lambda < BONDED_LAMBDA) {
            return false;
        }
        return distanceSq >= ALWAYS_DISTANCE * ALWAYS_DISTANCE
                || (needsSight(distanceSq) && ownerSeesPet == Sight.HIDDEN);
    }

    /** Intents during which the distance to the owner is the animal's own choice. */
    public static boolean isDeliberate(MindIntent intent) {
        return switch (intent) {
            case KEEP_DISTANCE, FAREWELL, INDEPENDENT_LIFE, STALK, WATCH -> true;
            default -> false;
        };
    }
}
