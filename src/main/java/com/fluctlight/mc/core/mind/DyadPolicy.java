package com.fluctlight.mc.core.mind;

/**
 * Two hearts on one pair of legs. Settles what a mount and its rider do together; holds the little memory this
 * needs (how long the hatred lasts, when the next attempt to throw the rider off is due). One per rider.
 */
public final class DyadPolicy {
    /** Hatred between the two that ends the ride if it lasts. */
    public static final float BREAKING = -0.60f;
    private static final float RECONCILED = -0.50f;
    /** One of them holds this one dear: the other may not touch them. */
    public static final float GUARDED = 0.50f;
    /** Trust from which they move as one: the mount circles while the rider shoots. */
    public static final float UNISON = 0.35f;
    /** Below this neither fights for the other. */
    private static final float UNWILLING = -0.15f;

    public static final long HATRED_LASTS = 40L;
    public static final long WARNING = 20L;
    public static final long RETRY = 200L;
    /** No riding again for this long. */
    public static final long PARTED = 200L;
    /** The one thrown off gets a moment to stand up. */
    public static final long TRUCE = 40L;

    private long hatedSince = -1L;
    private long retryAt;
    private long partedUntil;

    public DyadAct decide(DyadPercept in, long now) {
        // Both hatreds count, each on its own: a rider that hates its mount leaves it the same way
        float worst = Math.min(in.mountToRider, in.riderToMount);
        if (worst > RECONCILED) {
            hatedSince = -1L;
        } else if (worst <= BREAKING && hatedSince < 0L) {
            hatedSince = now;
        }
        if (in.outOfControl) {
            hatedSince = hatedSince < 0L ? -1L : now; // no quarrel in a fire: it starts over afterwards
            return DyadAct.LEAVE;
        }
        if (hatedSince >= 0L) {
            long lasted = now - hatedSince;
            if (lasted < HATRED_LASTS || now < retryAt) {
                return DyadAct.REFUSE;
            }
            return lasted < HATRED_LASTS + WARNING ? DyadAct.WARN : DyadAct.BUCK_OFF;
        }
        if (in.riderHasFoe) {
            // Nobody shoots the back they sit on, and nobody carries a weapon against someone they love
            if (in.riderTargetsMount || (in.mountToRiderFoe >= GUARDED && !in.riderFoeHurtMount)) {
                return DyadAct.REFUSE;
            }
            if (!in.riderFoeIsVanilla || (in.mountHasFoe && in.sameFoe)) {
                return DyadAct.FIGHT_FOR_RIDER;
            }
        }
        if (in.mountHasFoe) {
            if (in.mountTargetsRider) {
                return DyadAct.REFUSE;
            }
            if (in.riderToMount > UNWILLING && in.riderToMountFoe < GUARDED) {
                return DyadAct.FIGHT_FOR_MOUNT;
            }
        }
        return DyadAct.LEAVE;
    }

    public static boolean inUnison(DyadPercept in) {
        return in.mountToRider >= UNISON && in.riderToMount >= UNISON;
    }

    /** What came of {@link DyadAct#BUCK_OFF}. Without safe ground, or if someone forbade it, they try later. */
    public void reportBuckOff(boolean parted, long now) {
        if (parted) {
            hatedSince = -1L;
            partedUntil = now + PARTED;
        } else {
            retryAt = now + RETRY;
        }
    }

    public boolean mayRide(long now) {
        return now >= partedUntil;
    }
}
