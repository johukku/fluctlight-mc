package com.fluctlight.mc.core.legion;

/**
 * The time table of every blow, shared by the server that deals it and the client that shows it: both count from the
 * same game time, so what is seen is what hits.
 */
public enum WeaponBeat {
    NONE(0, 0, 0.0),
    /** The lance has run upon a halberd that stands, and breaks: this is the jolt that goes through the rider. */
    LANCE_IMPACT(1, 10, 10.0, 0),
    /** The hand leaves the broken shaft and draws the sword. Hurts nobody. */
    SWORD_DRAW(2, 6, 0.0),
    LONGSWORD_SLASH(3, 20, 75.0, 6),
    GLADIUS_STAB(4, 20, 35.0, 6),
    HALBERD_THRUST(5, 26, 22.0, 8),
    /** Plants the butt and lowers the point; stands from tick 8 on until it is let go. */
    HALBERD_BRACE(6, 8, 25.0),
    /** Twelve ticks over the shoulder, one blow for everyone in front, and then a long time to regret it. */
    CLEAVE(7, 37, 70.0, 12),
    /** Two knocks of the shield's foot on the ground: the wall is about to open. */
    SHIELD_TAP(8, 14, 0.0, 4, 10),
    CROSSBOW_SHOT(9, 16, 0.0, 4),
    BOW_SHOT(10, 26, 0.0, 20),
    /** From the couched lance at whoever comes up straight ahead, at a gallop. Short: the horse is there at once. */
    LANCE_THRUST(11, 7, 30.0, 2),
    /**
     * From high over the left shoulder down through everyone on the right of the horse, and out behind it. Three ticks
     * long, because the horse carries it past one after the other.
     */
    LANCE_SWEEP_RIGHT(12, 12, 140.0, 3, 4, 5),
    /** The same crosswise: from high over the right shoulder down through everyone on the left. */
    LANCE_SWEEP_LEFT(13, 12, 140.0, 3, 4, 5);

    private final byte id;
    private final int duration;
    private final double halfArc;
    private final int[] hitTicks;

    WeaponBeat(int id, int duration, double halfArc, int... hitTicks) {
        this.id = (byte) id;
        this.duration = duration;
        this.halfArc = halfArc;
        this.hitTicks = hitTicks;
    }

    public byte id() {
        return id;
    }

    /** Ticks from the first movement until the body is free again. */
    public int duration() {
        return duration;
    }

    /** Whom the blow reaches: this many degrees to either side of where it is aimed. */
    public double halfArc() {
        return halfArc;
    }

    /** A copy. */
    public int[] hitTicks() {
        return hitTicks.clone();
    }

    public int firstHit() {
        return hitTicks.length == 0 ? -1 : hitTicks[0];
    }

    public boolean isHitTick(long age) {
        for (int t : hitTicks) {
            if (t == age) {
                return true;
            }
        }
        return false;
    }

    public boolean isOver(long age) {
        return age < 0L || age >= duration;
    }

    /** Ticks after the last blow in which it can neither strike nor guard. */
    public int recovery() {
        return hitTicks.length == 0 ? 0 : duration - hitTicks[hitTicks.length - 1] - 1;
    }

    /** Struck from a galloping horse: the rider sees to it that it lands, not the drill of those on foot. */
    public boolean isPassing() {
        return this == LANCE_THRUST || isSweep();
    }

    public boolean isSweep() {
        return side() != 0;
    }

    /** The side of the horse a sweep goes to: 1 right, -1 left, 0 for everything else. */
    public int side() {
        return this == LANCE_SWEEP_RIGHT ? 1 : this == LANCE_SWEEP_LEFT ? -1 : 0;
    }

    /** @param side 0 and more is the right */
    public static WeaponBeat sweepTo(int side) {
        return side >= 0 ? LANCE_SWEEP_RIGHT : LANCE_SWEEP_LEFT;
    }

    public static WeaponBeat fromId(int id) {
        for (WeaponBeat b : values()) {
            if (b.id == id) {
                return b;
            }
        }
        return NONE;
    }
}
