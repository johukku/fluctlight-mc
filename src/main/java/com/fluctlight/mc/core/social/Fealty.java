package com.fluctlight.mc.core.social;

/** What one that was called into the world by someone does when it sees them die. */
public final class Fealty {
    /** What a summoned one feels for its summoner from the first moment. */
    public static final float BOND = 0.75f;
    private static final float KEPT = 0.40f;
    private static final float FRACTURE = 0.25f;

    private Fealty() {
    }

    /**
     * Whether it goes for the killer. Otherwise nothing holds it here any more.
     *
     * @param lambda what the dead meant to it
     */
    public static boolean avenges(float lambda, float integrity, int fractures) {
        return 0.6f * lambda + 0.4f * integrity - FRACTURE * Math.min(2, fractures) >= KEPT;
    }
}
