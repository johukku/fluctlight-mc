package com.fluctlight.mc.core;

/**
 * Deterministic dawn reflection outcome for Tier-1 companions.
 */
public enum NightChoiceOutcome {
    HOLD(0),
    HESITATE(1),
    AVERT(2),
    RELEASE(3);

    private final byte id;

    NightChoiceOutcome(int id) {
        this.id = (byte) id;
    }

    public byte id() {
        return id;
    }

    public static NightChoiceOutcome fromId(byte id) {
        return switch (id) {
            case 1 -> HESITATE;
            case 2 -> AVERT;
            case 3 -> RELEASE;
            default -> HOLD;
        };
    }
}
