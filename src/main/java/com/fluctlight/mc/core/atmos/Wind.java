package com.fluctlight.mc.core.atmos;

/** The one wind there is. Cloaks, banners and smoke all ask here, so that they lean the same way at the same time. */
public final class Wind {
    private Wind() {
    }

    /** How hard it blows, 0 to 1. */
    public static double strength(double now) {
        double t = now % 1_000_000.0;
        double gusts = 0.45 + 0.30 * Math.sin(t * 0.017) + 0.17 * Math.sin(t * 0.053 + 1.3) + 0.08 * Math.sin(t * 0.21 + 0.7);
        return Math.max(0.0, Math.min(1.0, gusts));
    }

    /** Where to, as an angle: it blows toward cos on x and sin on z, and turns once in some seven minutes. */
    public static double angle(double now) {
        return now * 0.0007;
    }
}
