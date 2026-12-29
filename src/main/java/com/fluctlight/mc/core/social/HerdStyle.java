package com.fluctlight.mc.core.social;

/** How a herd meets danger. The kinds of herd differ only in these numbers; the mind behind them is the same. */
public enum HerdStyle {
    /** Small and quick: a short glance, a start, and everyone runs another way. Nobody stays with the young. */
    SCATTER(16L, 2L, 13.0, Math.PI / 4.0, 1.15f, false),
    /** Takes turns on watch, shields the young, remembers the ways out, and runs together. */
    FLOCK(40L, 5L, 10.0, 0.0, 1.0f, true),
    /** Large and stubborn: like a flock, but the bold among them go for whoever threatens one of theirs. */
    STALWART(40L, 5L, 10.0, 0.0, 1.0f, true);

    private final long lookUpTicks;
    private final long glimpseTicks;
    private final double run;
    private final double fan;
    private final float haste;
    private final boolean shieldsYoung;

    HerdStyle(long lookUpTicks, long glimpseTicks, double run, double fan, float haste, boolean shieldsYoung) {
        this.lookUpTicks = lookUpTicks;
        this.glimpseTicks = glimpseTicks;
        this.run = run;
        this.fan = fan;
        this.haste = haste;
        this.shieldsYoung = shieldsYoung;
    }

    /** How long a call makes it raise its head. */
    public long lookUpTicks() {
        return lookUpTicks;
    }

    /** How soon it looks for the caller again if it did not see them. */
    public long glimpseTicks() {
        return glimpseTicks;
    }

    /** How far it runs in one go. */
    public double run() {
        return run;
    }

    /** Multiplier on the pace of a flight. */
    public float haste() {
        return haste;
    }

    /** Whether a grown one stays between a young one and the danger. */
    public boolean shieldsYoung() {
        return shieldsYoung;
    }

    /**
     * How far from straight away this one runs, in radians: always the same for one animal, spread evenly over the
     * herd. 0 for a herd that runs together.
     */
    public double fanAngle(long id) {
        if (fan == 0.0) {
            return 0.0;
        }
        long h = id * 0x9E3779B97F4A7C15L;
        return ((h >>> 40) / (double) (1L << 24) * 2.0 - 1.0) * fan;
    }
}
