package com.fluctlight.mc.core.social;

/** What belonging to a group suggests doing right now. A suggestion: danger, orders and the own heart come first. */
public enum SocialAct {
    NONE,
    // Any group
    KEEP_WATCH, LOOK_UP, EVADE, SHIELD_YOUNG, STAND_GROUND, REGROUP,
    /** Throws something from a safe place, or takes it in hand and puts it away again. */
    LEND_A_HAND, THINK_BETTER_OF_IT,
    /** The danger is over: breathes out and looks for the others. */
    RELIEF,
    // A pack on the hunt
    PROWL, TRACK_PREY, DRIVE_PREY, CIRCLE_PREY, SEIZE_PREY, SHARE_KILL;

    /** Worth dropping affection and curiosity for. */
    public boolean isUrgent() {
        return switch (this) {
            case LOOK_UP, EVADE, SHIELD_YOUNG, STAND_GROUND, LEND_A_HAND, THINK_BETTER_OF_IT,
                    TRACK_PREY, DRIVE_PREY, CIRCLE_PREY, SEIZE_PREY -> true;
            default -> false;
        };
    }

    public boolean isHunt() {
        return switch (this) {
            case TRACK_PREY, DRIVE_PREY, CIRCLE_PREY, SEIZE_PREY -> true;
            default -> false;
        };
    }
}
