package com.fluctlight.mc.core;

/**
 * Visible body-language / gesture state synchronized to clients for non-HUD perception.
 */
public enum GestureState {
    CALM(0),
    WEAPON_FLINCH(1),
    WEAPON_READY(2),
    SHY_PEEK(3),
    WAIT_LOOK_BACK(4),
    RESCUE_HESITATE(5),
    RESCUE_RUSH(6),
    AVERTING(7),
    NIGHT_VIGIL(8),
    FAREWELL_GIFT(9);

    private final byte id;

    GestureState(int id) {
        this.id = (byte) id;
    }

    public byte id() {
        return id;
    }

    public static GestureState fromId(byte id) {
        return switch (id) {
            case 1 -> WEAPON_FLINCH;
            case 2 -> WEAPON_READY;
            case 3 -> SHY_PEEK;
            case 4 -> WAIT_LOOK_BACK;
            case 5 -> RESCUE_HESITATE;
            case 6 -> RESCUE_RUSH;
            case 7 -> AVERTING;
            case 8 -> NIGHT_VIGIL;
            case 9 -> FAREWELL_GIFT;
            default -> CALM;
        };
    }
}
