package com.fluctlight.mc.core;

/**
 * Qualitative episode facts recorded for Three-Facts goggle inspection
 * and the Life Record chronicle.
 */
public enum FactType {
    NONE(0, "fact.flickermark.none"),
    HEALED_WOUND(1, "fact.flickermark.healed_wound"),
    RETURNED_TO_RESCUE(2, "fact.flickermark.returned_rescue"),
    LEFT_UNHEALED(3, "fact.flickermark.left_unhealed"),
    RESCUED_BY_PARTNER(4, "fact.flickermark.rescued_by_partner"),
    STRUCK_BY_PARTNER(5, "fact.flickermark.struck_by_partner"),
    WAITED_FOR_LAGGARD(6, "fact.flickermark.waited_laggard"),
    AVERTED_GAZE(7, "fact.flickermark.averted_gaze"),
    HESITATED_AT_NIGHT(8, "fact.flickermark.hesitated_night"),
    ENDURED_TEMPTATION(9, "fact.flickermark.endured_temptation"),
    RELEASED_BOND(10, "fact.flickermark.released_bond"),
    SAW_COMRADE_FALL(11, "fact.flickermark.saw_comrade_fall"),
    FOUND_WAY_OUT(12, "fact.flickermark.found_way_out"),
    SHIELDED_YOUNG(13, "fact.flickermark.shielded_young"),
    SWORE_VENGEANCE(14, "fact.flickermark.swore_vengeance"),
    LEFT_THE_GROUP(15, "fact.flickermark.left_the_group"),
    RALLIED(16, "fact.flickermark.rallied"),
    LENT_A_HAND(17, "fact.flickermark.lent_a_hand"),
    FOUGHT_SIDE_BY_SIDE(18, "fact.flickermark.fought_side_by_side");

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
            case 11 -> SAW_COMRADE_FALL;
            case 12 -> FOUND_WAY_OUT;
            case 13 -> SHIELDED_YOUNG;
            case 14 -> SWORE_VENGEANCE;
            case 15 -> LEFT_THE_GROUP;
            case 16 -> RALLIED;
            case 17 -> LENT_A_HAND;
            case 18 -> FOUGHT_SIDE_BY_SIDE;
            default -> NONE;
        };
    }
}
