package com.fluctlight.mc.core.realm;

/** What can happen between a village and a power, and how much of a burden or a kindness it is. */
public enum IncidentKind {
    /** Someone who was asked for help came, or stood between the village and its enemies. */
    AID(1, "aid", 0.0f, 0.50f),
    FOOD(2, "food", 0.0f, 0.30f),
    /** A call for help was heard. Whoever hears it has given a promise. */
    HEARD(3, "heard", 0.0f, 0.15f),
    /** An old banner was brought home, folded. */
    BANNER_RETURNED(4, "banner_returned", 0.0f, 0.15f),
    /** Help was promised and nobody came. */
    NEGLECT(5, "neglect", 0.60f, 0.0f),
    REQUISITION(6, "requisition", 0.30f, 0.0f),
    /** Its soldiers have hurt people of the village. */
    HARM(7, "harm", 0.45f, 0.0f);

    private final byte id;
    private final String key;
    private final float burden;
    private final float grace;

    IncidentKind(int id, String key, float burden, float grace) {
        this.id = (byte) id;
        this.key = key;
        this.burden = burden;
        this.grace = grace;
    }

    public byte id() {
        return id;
    }

    public String key() {
        return key;
    }

    public float burden() {
        return burden;
    }

    public float grace() {
        return grace;
    }

    public boolean isKind() {
        return grace > 0.0f;
    }

    /** @return null for one this version does not know */
    public static IncidentKind fromId(int id) {
        for (IncidentKind k : values()) {
            if (k.id == id) {
                return k;
            }
        }
        return null;
    }
}
