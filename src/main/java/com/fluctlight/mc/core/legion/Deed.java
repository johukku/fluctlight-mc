package com.fluctlight.mc.core.legion;

/** What a soldier last did of note, for whoever asks why. The key ends the words of {@code /fmark trace}. */
public enum Deed {
    /** Rode or went at the enemy on its own account. */
    CHARGED("charged"),
    /** Came because its captain called. */
    HEEDED("heeded"),
    /** Heard the order and would not: someone dear stands on the other side. */
    REFUSED("refused"),
    /** Heard the order and did not care for the one who gave it. */
    UNMOVED("unmoved"),
    ROUTED("routed"),
    RALLIED("rallied"),
    /** Came back because the banner still stood. */
    RALLIED_AT_BANNER("rallied_at_banner"),
    RAN_FOR_BANNER("ran_for_banner"),
    RAISED_BANNER("raised_banner"),
    LOST_BANNER("lost_banner"),
    SWORE("swore"),
    DESERTED("deserted");

    private final String key;

    Deed(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }
}
