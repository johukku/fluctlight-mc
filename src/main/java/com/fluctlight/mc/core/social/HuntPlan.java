package com.fluctlight.mc.core.social;

/**
 * One hunt of a pack, from the first glimpse to the meal. Counts what the hunters tell; knows no position of the prey.
 *
 * Every hunt ends: with one kill, or because it takes too long, or because the prey is out of sight. Then there is
 * a rest, so a pack never goes through a whole herd.
 */
public final class HuntPlan {
    public enum Phase { REST, ENCIRCLE, CLOSE, FEED }

    static final long ENCIRCLE_MAX = 100L;
    static final long CLOSE_MAX = 400L;
    static final long LOST_AFTER = 80L;
    static final long FEED_TICKS = 100L;
    static final long REST_AFTER_FAILURE = 300L;
    static final long REST_AFTER_KILL = 1200L;
    static final long TRAIL_TICKS = 400L;

    private Phase phase = Phase.REST;
    private long preyMost;
    private long preyLeast;
    private long since;
    private long seenAt;
    private long readyAt;
    private int hunt;
    private double driverBearing;
    private int inPlace;
    private double trail;
    private long trailUntil = Long.MIN_VALUE;

    /** @return true if the pack is after this one from now on. Only one hunt at a time. */
    public boolean begin(long most, long least, long now) {
        settle(now);
        if (phase != Phase.REST || now < readyAt) {
            return isAfter(most, least);
        }
        phase = Phase.ENCIRCLE;
        preyMost = most;
        preyLeast = least;
        since = now;
        seenAt = now;
        inPlace = 0;
        hunt++;
        return true;
    }

    public Phase phase(long now) {
        settle(now);
        return phase;
    }

    public boolean isHunting(long now) {
        Phase p = phase(now);
        return p == Phase.ENCIRCLE || p == Phase.CLOSE;
    }

    /** How long the current phase has lasted. */
    public long age(long now) {
        return now - since;
    }

    /**
     * Which way the pack roams while it looks for prey. All go the same way for a while.
     *
     * @param roll from 0 to 1, the next direction if it is time for one
     */
    public double trail(double roll, long now) {
        if (now >= trailUntil) {
            trail = roll * 2.0 * Math.PI;
            trailUntil = now + TRAIL_TICKS;
        }
        return trail;
    }

    /** It leads nowhere. */
    public void leaveTrail() {
        trailUntil = Long.MIN_VALUE;
    }

    /** Whether a new hunt could begin. */
    public boolean isIdle(long now) {
        return phase(now) == Phase.REST && now >= readyAt;
    }

    public boolean isAfter(long most, long least) {
        return (phase == Phase.ENCIRCLE || phase == Phase.CLOSE) && preyMost == most && preyLeast == least;
    }

    public long preyMost() {
        return preyMost;
    }

    public long preyLeast() {
        return preyLeast;
    }

    /** Running number of the current hunt. */
    public int number() {
        return hunt;
    }

    /** One of the hunters sees the prey. */
    public void sighted(long now) {
        seenAt = Math.max(seenAt, now);
    }

    /** From which side the one who drives comes, as the others can hear it. */
    public void driveFrom(double bearing) {
        driverBearing = bearing;
    }

    public double driverBearing() {
        return driverBearing;
    }

    /** A hunter says that it is where it should be. */
    public void inPlace(int seat) {
        inPlace |= 1 << Math.min(30, Math.max(0, seat));
    }

    public int countInPlace() {
        return Integer.bitCount(inPlace);
    }

    /**
     * Whether it is time to close in: everyone is where they should be, or the prey noticed and runs.
     */
    public void ready(boolean everyoneInPlace, boolean preyRuns, long now) {
        if (phase(now) == Phase.ENCIRCLE && (everyoneInPlace || preyRuns)) {
            phase = Phase.CLOSE;
            since = now;
        }
    }

    public void killed(long now) {
        phase = Phase.FEED;
        since = now;
        readyAt = now + REST_AFTER_KILL;
    }

    public void giveUp(long now) {
        if (phase == Phase.ENCIRCLE || phase == Phase.CLOSE) {
            phase = Phase.REST;
            readyAt = now + REST_AFTER_FAILURE;
        }
    }

    private void settle(long now) {
        if (phase == Phase.FEED && now - since >= FEED_TICKS) {
            phase = Phase.REST;
        }
        if ((phase == Phase.ENCIRCLE || phase == Phase.CLOSE) && now - seenAt > LOST_AFTER) {
            giveUp(now);
        }
        if (phase == Phase.ENCIRCLE && now - since >= ENCIRCLE_MAX) {
            phase = Phase.CLOSE;
            since = now;
        }
        if (phase == Phase.CLOSE && now - since >= CLOSE_MAX) {
            giveUp(now);
        }
    }

    /**
     * Bearing (seen from the prey) at which a hunter waits: the finder where it is, the others behind the prey and to
     * both sides, so that it is driven from one toward the others.
     *
     * @param seat 0 for the one who drives, then 1, 2, 3...
     */
    public static double bearing(double driverBearing, int seat) {
        if (seat <= 0) {
            return driverBearing;
        }
        double side = (seat & 1) == 1 ? 1.0 : -1.0;
        int pair = (seat + 1) / 2;
        return driverBearing + Math.PI - side * Math.PI / 4.0 * Math.min(pair, 3) * (pair == 1 ? 1.0 : 0.8);
    }
}
