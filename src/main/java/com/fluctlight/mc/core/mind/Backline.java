package com.fluctlight.mc.core.mind;

/** Where someone stands who fights with spells: out of reach of the enemy, but not out of its own. */
public final class Backline {
    /** Closer than this it steps back. */
    public static final double NEAR = 6.0;
    /** Farther than this its spells do not carry. */
    public static final double FAR = 16.0;
    /** How close it comes when it has to come closer: well inside, so that one step does not undo it. */
    public static final double POST = 12.0;
    /** One step back. */
    public static final double STEP = 3.0;

    public enum Move { STEP_BACK, HOLD, CLOSE_UP }

    private Backline() {
    }

    /** @param sees whether it has the enemy in view; without that no spell finds its way */
    public static Move decide(double distance, boolean sees) {
        if (!sees || distance > FAR) {
            return Move.CLOSE_UP;
        }
        return distance < NEAR ? Move.STEP_BACK : Move.HOLD;
    }
}
