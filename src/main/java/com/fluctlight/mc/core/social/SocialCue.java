package com.fluctlight.mc.core.social;

/**
 * What the social side of an animal tells its mind, refilled in place. Every coordinate in here is something this
 * animal saw, heard, was told or remembers itself.
 */
public final class SocialCue {
    public SocialAct act = SocialAct.NONE;
    public boolean hasPlace;
    public double x;
    public double y;
    public double z;
    public double arrive;
    public boolean hasLook;
    public double lookX;
    public double lookY;
    public double lookZ;
    /** Whom it goes for: only ever someone it sees itself. */
    public long quarryMost;
    public long quarryLeast;
    /** Drives that one off without hurting it. */
    public boolean gentle;
    /** Shows its teeth before it comes to that. */
    public boolean warns;
    /** How far from straight away it flees, in radians, and how much faster than others. */
    public double fan;
    public float haste = 1.0f;
    /** The place is a way out it remembers. */
    public boolean remembered;
    /** The place, or the way out, is behind someone strong. */
    public boolean sheltered;
    /** One of the village's people during an alarm: runs, whomever it would rather protect. */
    public boolean civilian;

    /** It tried to get away from the hunter it sees, could not, and nothing happened: a fence, most likely. */
    public boolean tolerates;

    /** A way out it remembers from the danger it knows of, for a flight of its own. */
    public boolean hasExit;
    public double exitX;
    public double exitY;
    public double exitZ;

    public void clear() {
        act = SocialAct.NONE;
        hasPlace = false;
        hasLook = false;
        arrive = 0.0;
        quarryMost = 0L;
        quarryLeast = 0L;
        gentle = false;
        warns = false;
        fan = 0.0;
        haste = 1.0f;
        remembered = false;
        sheltered = false;
        civilian = false;
        hasExit = false;
        tolerates = false;
    }

    public SocialCue suggest(SocialAct act) {
        this.act = act;
        return this;
    }

    public SocialCue goTo(double x, double y, double z, double arrive) {
        hasPlace = true;
        this.x = x;
        this.y = y;
        this.z = z;
        this.arrive = arrive;
        return this;
    }

    public SocialCue lookAt(double x, double y, double z) {
        hasLook = true;
        lookX = x;
        lookY = y;
        lookZ = z;
        return this;
    }

    public SocialCue about(long most, long least) {
        quarryMost = most;
        quarryLeast = least;
        return this;
    }

    public void exit(double x, double y, double z) {
        hasExit = true;
        exitX = x;
        exitY = y;
        exitZ = z;
    }
}
