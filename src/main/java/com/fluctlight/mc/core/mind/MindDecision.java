package com.fluctlight.mc.core.mind;

/**
 * The one current decision of an animal, rewritten in place.
 */
public final class MindDecision {
    public MindIntent intent = MindIntent.YIELD;
    public MindReason reason = MindReason.NONE;
    public long targetMost;
    public long targetLeast;
    /** Absolute game time until which whims (not needs) must not replace this decision. */
    public long commitUntil;
    /** Increases with every new decision, so the body can tell a new stroll from the running one. */
    public int serial;

    public boolean hasDestination;
    public double x;
    public double y;
    public double z;
    /** Close enough to count as arrived. */
    public double arrive;
    /** The body picks a point itself, within this radius of (x, y, z). */
    public boolean roam;
    public double roamRadius;

    /** Multiplier on the species' own walking speed. */
    public float pace = 1.0f;
    public PathLane lane = PathLane.AMBIENT;
    public MindGaze gaze = MindGaze.FREE;
    public double lookX;
    public double lookY;
    public double lookZ;
    public boolean lieDown;
    /** Stays exactly where it stands, against whatever else wants the legs. */
    public boolean holds;
    /** Bite this very attacker when it is within reach; fixed when the decision is made. */
    public boolean engage;
    public long engageMost;
    public long engageLeast;
    /** Pushes them away instead. */
    public boolean gentle;
    /** Threatens someone to keep them away. */
    public boolean warns;
    /** Must not be interrupted by any vanilla goal (reflexes are handled by YIELD). */
    public boolean firm;

    MindDecision begin(MindIntent intent, MindReason reason, long commitUntil) {
        this.intent = intent;
        this.reason = reason;
        this.commitUntil = commitUntil;
        serial++;
        targetMost = 0L;
        targetLeast = 0L;
        hasDestination = false;
        arrive = 0.0;
        roam = false;
        roamRadius = 0.0;
        pace = 1.0f;
        lane = PathLane.AMBIENT;
        gaze = MindGaze.FREE;
        lieDown = false;
        holds = false;
        engage = false;
        gentle = false;
        warns = false;
        engageMost = 0L;
        engageLeast = 0L;
        firm = false;
        return this;
    }

    MindDecision about(Sighting who) {
        targetMost = who.most;
        targetLeast = who.least;
        return this;
    }

    MindDecision engaging(Sighting foe) {
        return engaging(foe.most, foe.least);
    }

    MindDecision engaging(long most, long least) {
        engage = true;
        engageMost = most;
        engageLeast = least;
        return this;
    }

    MindDecision goTo(double x, double y, double z, double arrive, PathLane lane, float pace) {
        this.hasDestination = true;
        this.x = x;
        this.y = y;
        this.z = z;
        this.arrive = arrive;
        this.lane = lane;
        this.pace = pace;
        return this;
    }

    MindDecision looking(MindGaze gaze) {
        this.gaze = gaze;
        return this;
    }

    MindDecision lookingAt(double x, double y, double z) {
        gaze = MindGaze.POINT;
        lookX = x;
        lookY = y;
        lookZ = z;
        return this;
    }

    public boolean yields() {
        return intent == MindIntent.YIELD;
    }
}
