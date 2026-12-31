package com.fluctlight.mc.core.social;

/**
 * A duty within a {@link Collective}. A role is something a member took on and may refuse or lay down; it never
 * changes what the body can do.
 */
public enum CollectiveRole {
    /** Goes first; its voice counts. */
    LEADER(0),
    /** Keeps its head up while the others eat. The eyes of the group. */
    SENTINEL(1),
    /** Faces the opponent or drives the prey. */
    VANGUARD(2),
    /** Fights from afar and keeps the lane clear. */
    SKIRMISHER(3),
    /** Goes around to the other side. */
    FLANKER(4),
    /** Stays with someone who needs it. */
    GUARDIAN(5),
    FOLLOWER(6),
    /** Goes for the fallen banner, and carries it from then on. */
    BEARER(7);

    private final byte id;

    CollectiveRole(int id) {
        this.id = (byte) id;
    }

    public byte id() {
        return id;
    }

    public static CollectiveRole fromId(byte id) {
        for (CollectiveRole r : values()) {
            if (r.id == id) {
                return r;
            }
        }
        return FOLLOWER;
    }
}
