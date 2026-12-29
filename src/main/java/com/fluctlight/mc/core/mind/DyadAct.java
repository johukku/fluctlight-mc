package com.fluctlight.mc.core.mind;

/** What a riding pair does with its one pair of legs and one weapon. */
public enum DyadAct {
    /** Nothing to settle between the two: vanilla, or the rider's own peaceful intent. */
    LEAVE,
    /** Together against the rider's foe. */
    FIGHT_FOR_RIDER,
    /** Together against the mount's foe. */
    FIGHT_FOR_MOUNT,
    /** One of them will not have it: no step, no shot. */
    REFUSE,
    /** The last warning before the rider is thrown off. */
    WARN,
    /** Now, if there is safe ground to land on. */
    BUCK_OFF;

    public boolean fights() {
        return this == FIGHT_FOR_RIDER || this == FIGHT_FOR_MOUNT;
    }
}
