package com.fluctlight.mc.core.atmos;

/**
 * What the air does between the two nations: milk and pale gold in the west, lead and soot in the east, and a slow
 * change in between. Numbers only; whoever draws it asks for them.
 */
public final class GorgeWeather {
    /** The change begins and ends so far from the middle of the river. */
    public static final double REACH = 150.0;
    public static final int DAY = 24_000;

    /** Where one colour of grass and sky ends and the next begins, from west to east. One more band than edges. */
    private static final int[] EDGES = {-96, -58, -19, 19, 58, 96};

    // Morning, noon, evening, night; the first and the last of a day are the same
    private static final int[] HOURS = {0, 2_500, 10_000, 12_600, 14_000, 22_000, 24_000};
    private static final int[] MOODS = {0, 1, 1, 2, 3, 3, 0};
    private static final float[][] WHITE = {{1.04f, 1.01f, 0.96f}, {1.00f, 1.00f, 1.00f}, {1.10f, 0.98f, 0.84f}, {0.92f, 0.97f, 1.10f}};
    private static final float[][] BLACK = {{0.96f, 0.96f, 1.00f}, {0.97f, 0.94f, 0.92f}, {1.10f, 0.84f, 0.74f}, {1.06f, 0.92f, 0.90f}};

    private GorgeWeather() {
    }

    /** -1 before the white gate, +1 before the black one. */
    public static double side(double x) {
        double t = Math.max(0.0, Math.min(1.0, (x + REACH) / (2.0 * REACH)));
        return 2.0 * t * t * (3.0 - 2.0 * t) - 1.0;
    }

    /** Which of the seven bands, 0 in the west. */
    public static int band(double x) {
        int band = 0;
        while (band < EDGES.length && x >= EDGES[band]) {
            band++;
        }
        return band;
    }

    /** Where the haze begins if one can see so far. It never begins later than without us. */
    public static float hazeFrom(float far, double side) {
        float b = (float) (side + 1.0) / 2.0f;
        return Math.min(far * mix(b, 0.68f, 0.55f), mix(b, 150.0f, 110.0f));
    }

    /** What the colour of the haze is multiplied by. */
    public static void hazeTint(long dayTime, double side, float[] out) {
        int t = (int) Math.floorMod(dayTime, (long) DAY);
        int i = 0;
        while (t >= HOURS[i + 1]) {
            i++;
        }
        float into = (float) (t - HOURS[i]) / (HOURS[i + 1] - HOURS[i]);
        float b = (float) (side + 1.0) / 2.0f;
        for (int c = 0; c < 3; c++) {
            out[c] = mix(b, mix(into, WHITE[MOODS[i]][c], WHITE[MOODS[i + 1]][c]), mix(into, BLACK[MOODS[i]][c], BLACK[MOODS[i + 1]][c]));
        }
    }

    /**
     * Warm where a lamp is near, cold where only the night is.
     *
     * @param block light of lamps, 0 to 15
     * @param day   1 in full daylight, 0 in the night
     * @param share how much of it: 1 for all
     */
    public static void light(int block, float day, double side, float share, float[] out) {
        float lamp = block / 15.0f * share;
        float shade = (1.0f - block / 15.0f) * (1.0f - Math.max(0.0f, Math.min(1.0f, day))) * share;
        out[0] = (1.0f + 0.05f * lamp) * (1.0f - 0.08f * shade);
        out[1] = (1.0f + 0.01f * lamp) * (1.0f - 0.03f * shade);
        out[2] = (1.0f - 0.10f * lamp) * (1.0f + (0.10f - 0.06f * (float) Math.max(0.0, side)) * shade);
    }

    /**
     * The glow around a low sun: pale gold and longer than elsewhere in the west, deep red in the east.
     *
     * @param sun height of the sun, 1 at noon
     * @return false if there is none
     */
    public static boolean dusk(float sun, double side, float[] out) {
        float wide = 0.5f;
        if (sun < -wide || sun > wide) {
            return false;
        }
        float b = (float) (side + 1.0) / 2.0f;
        float h = sun / wide * 0.5f + 0.5f;
        float a = 1.0f - (1.0f - (float) Math.sin(h * Math.PI)) * 0.99f;
        out[0] = mix(b, 0.82f + 0.18f * h, 0.66f + 0.24f * h);
        out[1] = mix(b, 0.42f + 0.48f * h * h, 0.14f + 0.36f * h * h);
        out[2] = mix(b, 0.24f + 0.26f * h * h, 0.10f + 0.10f * h * h);
        out[3] = a * a;
        return true;
    }

    /** 0 by day, 1 in the night, and everything in between while the sun goes. */
    public static float night(long dayTime) {
        int t = (int) Math.floorMod(dayTime, (long) DAY);
        if (t < 12_000 || t > 23_500) {
            return 0.0f;
        }
        return Math.max(0.0f, Math.min(1.0f, Math.min((t - 12_000) / 1_500.0f, (23_500 - t) / 1_500.0f)));
    }

    static float mix(float t, float a, float b) {
        return a + (b - a) * t;
    }
}
