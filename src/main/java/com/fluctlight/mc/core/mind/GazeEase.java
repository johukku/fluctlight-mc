package com.fluctlight.mc.core.mind;

/** How a head turns: quickly at first, softly at the end, and never to a beat. */
public final class GazeEase {
    /** How much the occasion hurries the neck, in degrees per tick at most. */
    public enum Urgency {
        CRISIS(45.0f),
        CALL(28.0f),
        CALM(12.0f);

        public final float cap;

        Urgency(float cap) {
            this.cap = cap;
        }
    }

    /** How many ticks ahead the eyes go when they follow someone who moves. */
    public static final long LEAD = 5L;
    private static final float SHARE = 0.45f;
    private static final float SLOWEST = 4.0f;
    private static final int SHORTEST_PAUSE = 8;
    private static final int LONGEST_PAUSE = 30;
    private static final double WIDEST = Math.toRadians(65.0);

    private GazeEase() {
    }

    /** A share of what is left, so the turn starts fast and comes to rest gently. */
    public static float turnSpeed(double remainingDegrees, float cap) {
        return (float) Math.max(SLOWEST, Math.min(cap, Math.abs(remainingDegrees) * SHARE));
    }

    /** How long the n-th look around rests on one spot. */
    public static long scanPause(long seed, int n) {
        return Noise.between(seed, 2L * n, SHORTEST_PAUSE, LONGEST_PAUSE);
    }

    /** How far to the side the n-th look around goes, in radians. */
    public static double scanAngle(long seed, int n) {
        return (Noise.of(seed, 2L * n + 1L) * 2.0 - 1.0) * WIDEST;
    }
}
