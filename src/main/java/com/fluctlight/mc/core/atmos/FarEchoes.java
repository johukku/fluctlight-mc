package com.fluctlight.mc.core.atmos;

/**
 * When something far away can be heard. Each of these gives the next moment from a given one on; nobody has to look
 * every tick, and somebody who was away does not hear everything he has missed.
 */
public final class FarEchoes {
    /** What sound covers in one tick. */
    public static final double SPEED = 17.0;
    /** Morning, noon and evening. */
    private static final int[] BELLS = {100, 6_000, 12_000};
    public static final int STROKES = 3;
    public static final int STROKE = 48;
    public static final int HAMMER = 60;
    private static final int BEAT = 12;
    /** Ta, ta, a pause, ta; then the iron goes back into the fire. */
    private static final int[] SMITH = {0, 1, 3, 8, 9, 11, 16, 17, 19};
    private static final int SMITH_BAR = 44;

    private FarEchoes() {
    }

    /** One sees the hammer fall, and then one hears it. */
    public static int delay(double distance) {
        return (int) Math.round(distance / SPEED);
    }

    /** Ticks from now to the next stroke of the bell, 0 if it is now. By the sun, which somebody may have moved. */
    public static int untilBell(long dayTime) {
        int t = (int) Math.floorMod(dayTime, (long) GorgeWeather.DAY);
        int best = Integer.MAX_VALUE;
        for (int hour : BELLS) {
            for (int s = 0; s < STROKES; s++) {
                best = Math.min(best, Math.floorMod(hour + s * STROKE - t, GorgeWeather.DAY));
            }
        }
        return best;
    }

    /** The great hammer, for ever at the same pace. */
    public static long nextHammer(long now) {
        return ceil(now, HAMMER);
    }

    /** The smith of the village, who works by day only. */
    public static long nextSmith(long now) {
        long bar = Math.floorDiv(now, (long) SMITH_BAR * BEAT);
        for (long b = bar; ; b++) {
            for (int beat : SMITH) {
                long at = (b * SMITH_BAR + beat) * BEAT;
                if (at >= now) {
                    return at;
                }
            }
        }
    }

    private static long ceil(long now, long step) {
        return -Math.floorDiv(-now, step) * step;
    }
}
