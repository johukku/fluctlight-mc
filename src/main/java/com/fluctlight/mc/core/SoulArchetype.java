package com.fluctlight.mc.core;

/**
 * Fluctlight soul archetypes adapted from RESEARCH_DIRECTIVE.md.
 */
public enum SoulArchetype {
    ALICE(0, "ALICE", 0xFF3BE8FF),
    DUTY(1, "DUTY", 0xFFDCE6F2),
    LATENT_QUINELLA(2, "LATENT", 0xFFC59BFF),
    QUINELLA(3, "QUINELLA", 0xFF9AA0A6),
    MALICE(4, "MALICE", 0xFFFF2E4C);

    private final byte id;
    private final String tag;
    private final int colorArgb;

    SoulArchetype(int id, String tag, int colorArgb) {
        this.id = (byte) id;
        this.tag = tag;
        this.colorArgb = colorArgb;
    }

    public byte id() {
        return id;
    }

    public String tag() {
        return tag;
    }

    public int colorArgb() {
        return colorArgb;
    }

    public static SoulArchetype fromId(byte id) {
        return switch (id) {
            case 0 -> ALICE;
            case 1 -> DUTY;
            case 2 -> LATENT_QUINELLA;
            case 4 -> MALICE;
            default -> QUINELLA;
        };
    }
}
