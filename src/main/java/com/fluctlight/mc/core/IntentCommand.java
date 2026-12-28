package com.fluctlight.mc.core;

/**
 * Shared abstract intent command produced by the Fluctlight math core
 * and consumed by both GoalSelector and Brain AI adapters.
 */
public enum IntentCommand {
    VANILLA_DEFAULT(0),
    FLEE(1),
    PROTECT_ALLY(2),
    STALK_AND_BETRAY(3),
    SHARE_OR_APPROACH(4),
    INVESTIGATE_CURIOSITY(5);

    private final byte id;

    IntentCommand(int id) {
        this.id = (byte) id;
    }

    public byte id() {
        return id;
    }

    public static IntentCommand fromId(byte id) {
        return switch (id) {
            case 1 -> FLEE;
            case 2 -> PROTECT_ALLY;
            case 3 -> STALK_AND_BETRAY;
            case 4 -> SHARE_OR_APPROACH;
            case 5 -> INVESTIGATE_CURIOSITY;
            default -> VANILLA_DEFAULT;
        };
    }
}
