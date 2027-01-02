package com.fluctlight.mc.core.atmos;

/** When which window is lit. Nobody lights a whole street at once: it takes a minute and a half. */
public final class DuskHours {
    public static final int FIRST = 12_000;
    public static final int SPAN = 1_800;
    public static final int LAST = 22_500;
    private static final int FADE = 24;
    /** An empty house has a light for so long, and not every night. */
    private static final int SECRET = 500;

    private DuskHours() {
    }

    /** Ticks after {@link #FIRST}, the same for everybody who looks. */
    public static int late(int x, int y, int z) {
        return (hash(x, y, z) & 0x7FFF_FFFF) % SPAN;
    }

    /**
     * How bright, 0 to 1.
     *
     * @param late see {@link #late}; 0 for an inn
     */
    public static float glow(long dayTime, int late) {
        int t = (int) Math.floorMod(dayTime, (long) GorgeWeather.DAY);
        int on = t - FIRST - late;
        int off = LAST + late / 2 - t;
        return Math.max(0.0f, Math.min(1.0f, Math.min(on, off) / (float) FADE));
    }

    /** In the house where nobody lives: one short light in one night of three. */
    public static float secret(long dayTime) {
        long night = Math.floorDiv(dayTime, (long) GorgeWeather.DAY);
        int t = (int) Math.floorMod(dayTime, (long) GorgeWeather.DAY);
        int h = hash((int) night, 24, 7) & 0x7FFF_FFFF;
        int on = t - 16_000 - h % 3_000;
        return h % 3 != 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, Math.min(on, SECRET - on) / (float) FADE));
    }

    private static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return h ^ h >>> 16;
    }
}
