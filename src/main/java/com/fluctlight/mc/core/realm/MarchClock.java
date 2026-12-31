package com.fluctlight.mc.core.realm;

/**
 * The time of a march. It only passes while somebody is there: a village nobody can reach does not lose its patience
 * over a letter that nobody could have answered. Everything that has a deadline there is measured by this clock, so
 * that all deadlines move along when it stands still, and none has to be touched.
 */
public final class MarchClock {
    private int day;
    private long ticks;
    private long worldDay;
    private long worldTicks;
    private boolean awake;

    public MarchClock() {
    }

    public MarchClock(int day, long ticks) {
        this.day = Math.max(0, day);
        this.ticks = Math.max(0L, ticks);
    }

    /**
     * Somebody is here at this time of the world.
     *
     * @return whether a new day has dawned since the last time
     */
    public boolean pass(long worldDay, long worldTicks) {
        int before = day;
        if (awake) {
            // Somebody may turn the sun back: that is another night, but not a day that has not been
            day += (int) Math.max(0L, Math.min(Integer.MAX_VALUE - day, worldDay - this.worldDay));
            ticks += Math.max(0L, worldTicks - this.worldTicks);
        }
        awake = true;
        this.worldDay = worldDay;
        this.worldTicks = worldTicks;
        return day != before;
    }

    /** The last one has left. */
    public void rest() {
        awake = false;
    }

    public boolean isAwake() {
        return awake;
    }

    public int day() {
        return day;
    }

    public long ticks() {
        return ticks;
    }
}
