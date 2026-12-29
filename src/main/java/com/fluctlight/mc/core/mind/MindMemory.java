package com.fluctlight.mc.core.mind;

/**
 * Short-lived working memory of the policy: running search, blocked way, rest periods. Never saved.
 */
public final class MindMemory {
    /** Individual, fixed: replaces randomness so that equal inputs give equal decisions. */
    public final int seed;

    long searchStartedAt = -1L;
    long searchedFor = -1L;
    int searchPhase;
    long lookAroundUntil;

    int blockedAttempts;
    long blockedAt;
    long waitUntil;
    long rescueWaitUntil;
    double blockedX;
    double blockedY;
    double blockedZ;

    final Waypoint waypoint = new Waypoint();
    int retreatTurns;
    long corneredUntil;

    long reactAt;
    long ringHoldUntil;

    long restUntil;
    long detourReadyAt;
    long visitReadyAt;
    private int rolls;

    public MindMemory(int seed) {
        this.seed = seed;
    }

    /** Deterministic stand-in for a dice roll, in [0, 1). */
    float roll() {
        return noise(++rolls);
    }

    float noise(long n) {
        long h = (seed * 0x9E3779B97F4A7C15L) ^ (n * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 32;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        return (h & 0xFFFFFFL) / (float) 0x1000000;
    }

    void clearSearch() {
        searchStartedAt = -1L;
        searchPhase = 0;
        lookAroundUntil = 0L;
    }

    void clearBlocked() {
        blockedAttempts = 0;
        waitUntil = 0L;
    }

    /**
     * Still waiting in front of this obstacle? A destination that moved elsewhere is worth a new try sooner.
     */
    boolean waitingFor(double x, double y, double z, long now) {
        if (now >= waitUntil) {
            return false;
        }
        double dx = x - blockedX;
        double dy = y - blockedY;
        double dz = z - blockedZ;
        return dx * dx + dy * dy + dz * dz < 9.0 || now < blockedAt + 20L;
    }
}
