package com.fluctlight.mc.core.social;

/**
 * What one member already heard about. The same report counts once, by whichever way and however often it comes, and
 * nobody is alarmed by the echo of its own call.
 */
public final class ObservationLog {
    private static final int SIZE = 8;

    private final long selfMost;
    private final long selfLeast;
    private final long[] most = new long[SIZE];
    private final long[] least = new long[SIZE];
    private final int[] seq = new int[SIZE];
    private final long[] until = new long[SIZE];
    private int cursor;

    public ObservationLog(long selfMost, long selfLeast) {
        this.selfMost = selfMost;
        this.selfLeast = selfLeast;
    }

    /** @return true if this is news. It is remembered as known from now on. */
    public boolean accept(Observation o, long now) {
        if (!o.isFresh(now) || o.isFrom(selfMost, selfLeast)) {
            return false;
        }
        for (int i = 0; i < SIZE; i++) {
            if (until[i] > now && seq[i] == o.seq && most[i] == o.sourceMost && least[i] == o.sourceLeast) {
                return false;
            }
        }
        most[cursor] = o.sourceMost;
        least[cursor] = o.sourceLeast;
        seq[cursor] = o.seq;
        until[cursor] = o.expiresAt;
        cursor = (cursor + 1) % SIZE;
        return true;
    }
}
