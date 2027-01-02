package com.fluctlight.mc.core.atmos;

/** Smoke of a great chimney: fourteen large puffs that rise, widen and lean with the {@link Wind}. */
public final class PlumeShape {
    public static final int PUFFS = 14;
    public static final double TALL = 70.0;
    /** The lowest ones are lit from the furnace at night. */
    public static final double LIT = 3.0 / PUFFS;
    private static final double RISE = 560.0;

    private PlumeShape() {
    }

    /** How far on its way a puff is, 0 at the mouth and 1 where it is gone. */
    public static double age(int puff, double now, int chimney) {
        double a = now / RISE + (double) puff / PUFFS + chimney * 0.37;
        return a - Math.floor(a);
    }

    public static double height(double age) {
        return TALL * (1.0 - Math.pow(1.0 - age, 1.25));
    }

    public static double width(double age) {
        return 6.0 + 12.0 * Math.sqrt(age);
    }

    /** How far it has been blown, at the strength the wind has now. */
    public static double drift(double age, double strength) {
        return age * 9.0 + age * age * (12.0 + 22.0 * strength);
    }

    /** Thick above the mouth, nothing at the end. */
    public static double density(double age) {
        return Math.min(1.0, age * 12.0) * Math.pow(1.0 - age, 1.1);
    }
}
