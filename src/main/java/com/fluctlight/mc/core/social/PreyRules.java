package com.fluctlight.mc.core.social;

/**
 * Whom a wild hunter leaves alone, hungry or not. What belongs to someone or carries on its kind is no prey.
 */
public final class PreyRules {
    /** At least this many grown animals of a kind are left in a place. */
    public static final int LAST_PAIR = 2;

    /** What can be told about an animal by looking at it and its surroundings. */
    public static final class Candidate {
        public boolean named;
        public boolean leashed;
        /** Carries or is carried by someone. */
        public boolean ridden;
        public boolean tame;
        /** Kept behind fences, or it is not known yet whether it is. */
        public boolean fenced;
        /** In love, or busy with it moments ago. */
        public boolean breeding;
        public boolean young;
        /** Grown animals of its kind around, itself included. */
        public int adultsAround;
        public float hpShare = 1.0f;
        /** Distance to the nearest of its own kind. */
        public double isolation;
        public double distance;

        public void clear() {
            named = false;
            leashed = false;
            ridden = false;
            tame = false;
            fenced = false;
            breeding = false;
            young = false;
            adultsAround = 0;
            hpShare = 1.0f;
            isolation = 0.0;
            distance = 0.0;
        }
    }

    private PreyRules() {
    }

    public static boolean isProtected(Candidate c) {
        return c.named || c.leashed || c.ridden || c.tame || c.fenced || c.breeding || c.young
                || c.adultsAround <= LAST_PAIR;
    }

    /** The hurt and the straggler first. Only meaningful for one that is not protected. */
    public static float score(Candidate c) {
        return (float) (1.0 + 0.9 * (1.0 - c.hpShare) + 0.05 * Math.min(12.0, c.isolation) - 0.05 * c.distance);
    }
}
