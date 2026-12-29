package com.fluctlight.mc.core.mind;

/**
 * A blow that can be seen coming: draws back, strikes, recovers, rests. No faster than a blow without all that, and
 * whoever steps away while it draws back is missed.
 */
public final class StrikeRhythm {
    public enum Phase { READY, WINDUP, STRIKE, FOLLOW, REST }

    public static final long WINDUP = 6L;
    public static final long FOLLOW = 6L;
    /** From one drawing back to the next. */
    public static final long CYCLE = 20L;
    /** The blow may wait this long for a raycast or for the other's guard to drop, then it goes into thin air. */
    private static final long GRACE = 2L;
    private static final long AFTER_CANCEL = 4L;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private long startedAt = NEVER;
    private long struckAt = NEVER;
    private long readyAt = NEVER;

    /** Starts to draw back, if the last blow is over. */
    public boolean begin(long now) {
        if (phase(now) != Phase.READY) {
            return false;
        }
        startedAt = now;
        struckAt = NEVER;
        return true;
    }

    public Phase phase(long now) {
        if (startedAt == NEVER || now >= startedAt + CYCLE) {
            return now < readyAt ? Phase.REST : Phase.READY;
        }
        if (struckAt == NEVER) {
            long age = now - startedAt;
            if (age < WINDUP) {
                return Phase.WINDUP;
            }
            if (age <= WINDUP + GRACE) {
                return Phase.STRIKE;
            }
        }
        long over = struckAt == NEVER ? startedAt + WINDUP + GRACE : struckAt;
        return now <= over + FOLLOW ? Phase.FOLLOW : Phase.REST;
    }

    /** The blow was dealt, whether it met anyone or not. */
    public void struck(long now) {
        if (phase(now) == Phase.STRIKE) {
            struckAt = now;
        }
    }

    /** Breaks off while it still draws back. A blow already dealt is not taken back, nor is its pause. */
    public void cancel(long now) {
        Phase at = phase(now);
        if (at == Phase.WINDUP || at == Phase.STRIKE) {
            startedAt = NEVER;
            postpone(now + AFTER_CANCEL);
        }
    }

    /** No new blow before that time. */
    public void postpone(long until) {
        readyAt = Math.max(readyAt, until);
    }
}
