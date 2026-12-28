package com.fluctlight.mc.core;

/**
 * Qualitative episode facts recorded for Three-Facts goggle inspection
 * and the Life Record chronicle.
 */
public enum FactType {
    NONE(0, "fact.fluctlight.none"),
    HEALED_WOUND(1, "fact.fluctlight.healed_wound"),
    RETURNED_TO_RESCUE(2, "fact.fluctlight.returned_rescue"),
    LEFT_UNHEALED(3, "fact.fluctlight.left_unhealed"),
    RESCUED_BY_PARTNER(4, "fact.fluctlight.rescued_by_partner"),
    STRUCK_BY_PARTNER(5, "fact.fluctlight.struck_by_partner"),
    WAITED_FOR_LAGGARD(6, "fact.fluctlight.waited_laggard"),
    AVERTED_GAZE(7, "fact.fluctlight.averted_gaze"),
    HESITATED_AT_NIGHT(8, "fact.fluctlight.hesitated_night"),
    ENDURED_TEMPTATION(9, "fact.fluctlight.endured_temptation"),
    RELEASED_BOND(10, "fact.fluctlight.released_bond");

    private final byte id;
    private final String translationKey;

    FactType(int id, String translationKey) {
        this.id = (byte) id;
        this.translationKey = translationKey;
    }

    public byte id() {
        return id;
    }

    public String translationKey() {
        return translationKey;
    }

    public static FactType fromId(byte id) {
        return switch (id) {
            case 1 -> HEALED_WOUND;
            case 2 -> RETURNED_TO_RESCUE;
            case 3 -> LEFT_UNHEALED;
            case 4 -> RESCUED_BY_PARTNER;
            case 5 -> STRUCK_BY_PARTNER;
            case 6 -> WAITED_FOR_LAGGARD;
            case 7 -> AVERTED_GAZE;
            case 8 -> HESITATED_AT_NIGHT;
            case 9 -> ENDURED_TEMPTATION;
            case 10 -> RELEASED_BOND;
            default -> NONE;
        };
    }
}
