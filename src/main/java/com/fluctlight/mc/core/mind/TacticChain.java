package com.fluctlight.mc.core.mind;

import java.util.Arrays;

/**
 * Two to four moves that belong together. Not a plan: every move ends by itself, the whole is over within a few
 * seconds, and anything more important breaks it off. Never the same trick twice in a row.
 */
public final class TacticChain {
    public enum Step { HIDE, PEEK, TOSS, SHOW, CIRCLE, RUSH, SHOOT, SHIFT, TAKE_POST, HOLD }

    public enum Kind {
        PEEK_AND_THROW(new Step[]{Step.HIDE, Step.PEEK, Step.TOSS, Step.HIDE}, 40, 7, 1, 20),
        FEINT_AND_CIRCLE(new Step[]{Step.SHOW, Step.CIRCLE, Step.RUSH}, 20, 40, 20),
        SHOOT_AND_SHIFT(new Step[]{Step.SHOOT, Step.SHIFT, Step.SHOOT}, 40, 20, 20),
        HOLD_THE_DOOR(new Step[]{Step.TAKE_POST, Step.HOLD}, 30, 50);

        private final Step[] steps;
        private final int[] ticks;

        Kind(Step[] steps, int... ticks) {
            this.steps = steps;
            this.ticks = ticks;
        }

        public int length() {
            return steps.length;
        }

        public Step step(int i) {
            return steps[i];
        }

        /** How long that move may take at most. */
        public int ticks(int i) {
            return ticks[i];
        }
    }

    public static final long MAX = 80L;
    public static final long REPEAT_PAUSE = 120L;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private final long[] readyAt = new long[Kind.values().length];
    private Kind kind;
    private int index;
    private long stepUntil;

    public TacticChain() {
        Arrays.fill(readyAt, NEVER);
    }

    public boolean mayBegin(Kind wanted, long now) {
        return !isRunning(now) && now >= readyAt[wanted.ordinal()];
    }

    public boolean begin(Kind wanted, long now) {
        if (!mayBegin(wanted, now)) {
            return false;
        }
        kind = wanted;
        index = 0;
        stepUntil = now + wanted.ticks[0];
        return true;
    }

    /** The move to make now, or null if there is none. Moves whose time is up are left behind. */
    public Step current(long now) {
        while (kind != null && now >= stepUntil) {
            next(stepUntil);
        }
        return kind == null ? null : kind.steps[index];
    }

    /** This move has done its part already. */
    public void advance(long now) {
        if (current(now) != null) {
            next(now);
        }
    }

    /** Something matters more. */
    public void interrupt(long now) {
        if (current(now) != null) {
            end(now);
        }
    }

    public boolean isRunning(long now) {
        return current(now) != null;
    }

    /** What is under way, or null. */
    public Kind kind() {
        return kind;
    }

    private void next(long at) {
        if (++index >= kind.steps.length) {
            end(at);
        } else {
            stepUntil = at + kind.ticks[index];
        }
    }

    private void end(long at) {
        readyAt[kind.ordinal()] = at + REPEAT_PAUSE;
        kind = null;
    }
}
