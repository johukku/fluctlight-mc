package com.fluctlight.mc.core.mind;

/**
 * How long it takes until something seen or heard becomes a movement. Nobody reacts at once, and no two in the same
 * moment: an alarm runs through a group like a wave.
 */
public final class ReactionDelay {
    private static final int QUICKEST = 3;
    private static final float DROWSY = 3.0f;
    private static final int SCATTER = 2;

    private ReactionDelay() {
    }

    /**
     * @param seed      the individual
     * @param occasion  what it reacts to, so that the same one is not always the first
     * @param alertness 0 dozing, 1 on its guard
     */
    public static int ticks(long seed, long occasion, float alertness) {
        float awake = Math.max(0.0f, Math.min(1.0f, alertness));
        return QUICKEST + Math.round(DROWSY * (1.0f - awake)) + Noise.between(seed, occasion, 0, SCATTER);
    }
}
