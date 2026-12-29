package com.fluctlight.mc.core.social;

/**
 * The moment in which someone goes beyond itself for another. Rare, short, and earned by a bond or by a resolve that
 * has hardened: never a lasting strength. One per individual, not saved.
 */
public final class SoulSurge {
    public enum Cause {
        /** Sees someone dear in acute danger. */
        DEAR_ONE_IN_DANGER,
        /** Grief has turned into a vow. */
        AVENGING,
        /** Steps between someone and what is after them. */
        HEROIC_STAND
    }

    public static final long DURATION = 80L;
    /** Counted from the beginning. */
    public static final long COOLDOWN = 1200L;
    /** Share by which it is quicker on its feet meanwhile. */
    public static final float SPEED = 0.18f;
    /** Share by which it is harder to push around meanwhile. */
    public static final float STEADFAST = 0.30f;
    public static final float DEEP_BOND = 0.55f;
    public static final float ACUTE = 0.55f;
    /** Below this nobody is dear, however hardened the heart. */
    private static final float DEAR = 0.30f;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private long until = NEVER;
    private long readyAt = NEVER;

    /**
     * @param lambda          what the other means to it
     * @param dearOnesDeficit how badly off the other is
     * @param dearOneHurt     the other is being hurt right now
     * @return true if it begins now
     */
    public boolean ignite(Cause cause, float lambda, int stigmaLevel, float dearOnesDeficit, boolean dearOneHurt, long now) {
        if (now < readyAt || !(lambda >= DEEP_BOND || stigmaLevel >= 1)) {
            return false;
        }
        if (cause == Cause.DEAR_ONE_IN_DANGER && (lambda <= DEAR || !(dearOneHurt || dearOnesDeficit >= ACUTE))) {
            return false;
        }
        until = now + DURATION;
        readyAt = now + COOLDOWN;
        return true;
    }

    public boolean isBurning(long now) {
        return now < until;
    }

    public long until() {
        return until;
    }

    public long readyAt() {
        return readyAt;
    }
}
