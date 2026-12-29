package com.fluctlight.mc.core.social;

/**
 * A duty that is open to be taken. Members offer themselves, one is given it, and it lapses by itself. Who takes it
 * does not depend on the order in which they asked.
 */
public final class Opportunity {
    public CollectiveRole role = CollectiveRole.FOLLOWER;
    /** What it is about: a young one, a quarry, or zero. */
    public long subjectMost;
    public long subjectLeast;
    int epoch;
    boolean open;
    long decideAt;
    long expiresAt;

    private long bestMost;
    private long bestLeast;
    private float bestAptitude;
    long holderMost;
    long holderLeast;

    void begin(CollectiveRole role, long subjectMost, long subjectLeast, int epoch, long decideAt, long expiresAt) {
        this.role = role;
        this.subjectMost = subjectMost;
        this.subjectLeast = subjectLeast;
        this.epoch = epoch;
        this.decideAt = decideAt;
        this.expiresAt = expiresAt;
        open = true;
        bestMost = 0L;
        bestLeast = 0L;
        bestAptitude = Float.NEGATIVE_INFINITY;
        holderMost = 0L;
        holderLeast = 0L;
    }

    public boolean isTaken() {
        return holderMost != 0L || holderLeast != 0L;
    }

    public boolean isHeldBy(long most, long least) {
        return open && isTaken() && holderMost == most && holderLeast == least;
    }

    public long holderMost() {
        return holderMost;
    }

    public long holderLeast() {
        return holderLeast;
    }

    public long expiresAt() {
        return expiresAt;
    }

    void offer(long most, long least, float aptitude) {
        boolean better = aptitude > bestAptitude + 1e-6f
                || (Math.abs(aptitude - bestAptitude) <= 1e-6f && (most < bestMost || (most == bestMost && least < bestLeast)));
        if (better) {
            bestMost = most;
            bestLeast = least;
            bestAptitude = aptitude;
        }
    }

    void withdraw(long most, long least) {
        if (bestMost == most && bestLeast == least) {
            bestMost = 0L;
            bestLeast = 0L;
            bestAptitude = Float.NEGATIVE_INFINITY;
        }
        if (isHeldBy(most, least)) {
            holderMost = 0L;
            holderLeast = 0L;
        }
    }

    /** Gives the duty to the best offer once everyone had time to answer. */
    void settle(long now) {
        if (open && now >= expiresAt) {
            open = false;
            holderMost = 0L;
            holderLeast = 0L;
        }
        if (open && !isTaken() && now >= decideAt && bestAptitude > Float.NEGATIVE_INFINITY) {
            holderMost = bestMost;
            holderLeast = bestLeast;
            bestAptitude = Float.NEGATIVE_INFINITY;
        }
    }
}
