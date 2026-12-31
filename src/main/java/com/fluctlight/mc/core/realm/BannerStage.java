package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.NightChoiceOutcome;

/** How high the banner of a village hangs. Everybody can see it, and nobody has to be told. */
public enum BannerStage {
    /** At the top of the mast. */
    HOLD(0, "hold"),
    /** The mast leans, and the banner has come down a little. */
    HESITATE(1, "hesitate"),
    /** Half-mast. It stays there for two dawns at least before anything is final. */
    AVERT(2, "avert"),
    /** A bare mast. */
    RELEASE(3, "release");

    private final byte id;
    private final String key;

    BannerStage(int id, String key) {
        this.id = (byte) id;
        this.key = key;
    }

    public byte id() {
        return id;
    }

    public String key() {
        return key;
    }

    public static BannerStage fromId(int id) {
        for (BannerStage s : values()) {
            if (s.id == id) {
                return s;
            }
        }
        return HOLD;
    }

    static BannerStage of(NightChoiceOutcome outcome) {
        return switch (outcome) {
            case HOLD -> HOLD;
            case HESITATE -> HESITATE;
            case AVERT -> AVERT;
            case RELEASE -> RELEASE;
        };
    }

    /** How high the banner hangs, as a share of the mast. */
    public float height() {
        return switch (this) {
            case HOLD -> 1.0f;
            case HESITATE -> 0.86f;
            case AVERT -> 0.5f;
            case RELEASE -> 0.0f;
        };
    }

    /** How far the mast leans, 0 to 1. */
    public float lean() {
        return this == HESITATE ? 1.0f : this == AVERT ? 0.45f : 0.0f;
    }
}
