package com.fluctlight.mc.core.mind;

/**
 * What the animal knows about where someone is: the last place it saw or heard them, never where they
 * are now. This is the only channel through which positions enter the mind, so nothing behind a wall leaks.
 */
public final class Sighting {
    /** Hearing only tells the rough direction: positions snap to cells of this size. */
    public static final double HEARING_CELL = 3.0;
    /** A look this old no longer counts as seeing, however long the server owes the next raycast. */
    public static final long STALE_AFTER = 40L;
    private static final long FORESIGHT = 10L;
    private static final long MAX_LEAD = 15L;

    public long most;
    public long least;
    public double x;
    public double y;
    public double z;
    public double headingX;
    public double headingZ;
    /** Last resolved answer; stays HIDDEN until first seen. Never UNKNOWN. */
    public Sight sight = Sight.HIDDEN;
    /** Time of the latest seen or heard position, or -1. */
    public long knownAt = -1L;
    public long seenAt = -1L;

    /**
     * Feeds one look. The coordinates are taken over only when the look really succeeded.
     */
    public void look(Sight result, long most, long least, double x, double y, double z,
                     double headingX, double headingZ, long now) {
        identify(most, least);
        switch (result) {
            case VISIBLE -> {
                this.x = x;
                this.y = y;
                this.z = z;
                this.headingX = headingX;
                this.headingZ = headingZ;
                sight = Sight.VISIBLE;
                knownAt = now;
                seenAt = now;
            }
            case HIDDEN -> sight = Sight.HIDDEN;
            case UNKNOWN -> {
                // No budget: neither seen nor lost, for a while
                if (sight == Sight.VISIBLE && now - seenAt > STALE_AFTER) {
                    sight = Sight.HIDDEN;
                }
            }
        }
    }

    /** A footstep, a scream, a bite: a rough position without sight. */
    public void hear(long most, long least, double x, double y, double z, long now) {
        identify(most, least);
        if (sight == Sight.VISIBLE) {
            return;
        }
        this.x = (Math.floor(x / HEARING_CELL) + 0.5) * HEARING_CELL;
        this.y = Math.floor(y);
        this.z = (Math.floor(z / HEARING_CELL) + 0.5) * HEARING_CELL;
        headingX = 0.0;
        headingZ = 0.0;
        knownAt = now;
    }

    /** Takes over what is known about the same person elsewhere, including how old it is. */
    public void copyFrom(Sighting other) {
        most = other.most;
        least = other.least;
        x = other.x;
        y = other.y;
        z = other.z;
        headingX = other.headingX;
        headingZ = other.headingZ;
        sight = other.sight;
        knownAt = other.knownAt;
        seenAt = other.seenAt;
    }

    /**
     * Where someone in sight should be by now, judged from the last look alone. Between two raycasts this
     * stands in for the real position, which may already be behind a wall.
     */
    public double expectedX(long now) {
        return x + headingX * foresight(now);
    }

    public double expectedZ(long now) {
        return z + headingZ * foresight(now);
    }

    /** Where someone in sight will be a few ticks from now, if they go on like this. For eyes and throws. */
    public double leadX(long now, long ahead) {
        return x + headingX * lead(now, ahead);
    }

    public double leadZ(long now, long ahead) {
        return z + headingZ * lead(now, ahead);
    }

    private long lead(long now, long ahead) {
        return visible() ? Math.min(MAX_LEAD, foresight(now) + Math.max(0L, ahead)) : 0L;
    }

    private long foresight(long now) {
        return visible() ? Math.max(0L, Math.min(FORESIGHT, now - seenAt)) : 0L;
    }

    public void forget() {
        most = 0L;
        least = 0L;
        sight = Sight.HIDDEN;
        knownAt = -1L;
        seenAt = -1L;
    }

    public boolean known() {
        return knownAt >= 0L;
    }

    public boolean knownWithin(long now, long ticks) {
        return known() && now - knownAt <= ticks;
    }

    /** In sight, confirmed by a raycast at most this many ticks ago. */
    public boolean seenWithin(long now, long ticks) {
        return visible() && now - seenAt <= ticks;
    }

    public boolean visible() {
        return sight == Sight.VISIBLE;
    }

    public boolean is(long most, long least) {
        return this.most == most && this.least == least && (most != 0L || least != 0L);
    }

    private void identify(long most, long least) {
        if (this.most != most || this.least != least) {
            forget();
            this.most = most;
            this.least = least;
        }
    }
}
