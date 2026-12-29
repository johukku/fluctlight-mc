package com.fluctlight.mc.core.mind;

/**
 * Tells "still on the way" from "stuck": a body that stays within half a block for two seconds while it
 * is supposed to walk, or whose finished path brought it no closer, is not getting there.
 */
public final class ProgressTracker {
    private static final int STALL_TICKS = 40;
    private static final double STALL_DISTANCE_SQ = 0.5 * 0.5;
    private static final double MIN_GAIN = 1.0;

    private double sampleX;
    private double sampleY;
    private double sampleZ;
    private long sampleAt = -1L;
    private double distanceAtIssue;

    /** A new path was just issued from this position, this far from its destination. */
    public void issued(double x, double y, double z, double distance, long now) {
        distanceAtIssue = distance;
        sample(x, y, z, now);
    }

    public boolean stalled(double x, double y, double z, long now) {
        double dx = x - sampleX;
        double dy = y - sampleY;
        double dz = z - sampleZ;
        if (sampleAt < 0L || dx * dx + dy * dy + dz * dz > STALL_DISTANCE_SQ) {
            sample(x, y, z, now);
            return false;
        }
        return now - sampleAt >= STALL_TICKS;
    }

    /** Whether the path that just ended brought the body meaningfully closer. */
    public boolean gained(double distanceNow) {
        return distanceAtIssue - distanceNow >= MIN_GAIN;
    }

    private void sample(double x, double y, double z, long now) {
        sampleX = x;
        sampleY = y;
        sampleZ = z;
        sampleAt = now;
    }
}
