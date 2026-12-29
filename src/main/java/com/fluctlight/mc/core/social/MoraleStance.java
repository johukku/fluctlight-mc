package com.fluctlight.mc.core.social;

/** How a member stands to its group in danger. Follows from {@link Morale}, never set by a script. */
public enum MoraleStance {
    HOLDING(0),
    /** Fear has won for now: falls back to the rallying place, and may well return. */
    ROUTED(1),
    /** The loss hardened into a resolve: stays, and goes for whoever caused it. */
    AVENGING(2),
    /** The bond to the group itself broke. */
    DESERTED(3);

    private final byte id;

    MoraleStance(int id) {
        this.id = (byte) id;
    }

    public byte id() {
        return id;
    }

    public static MoraleStance fromId(byte id) {
        for (MoraleStance s : values()) {
            if (s.id == id) {
                return s;
            }
        }
        return HOLDING;
    }
}
