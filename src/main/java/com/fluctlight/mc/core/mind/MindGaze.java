package com.fluctlight.mc.core.mind;

/** Where the head goes while an intent is carried out. */
public enum MindGaze {
    /** Idle glances. */
    FREE,
    PARTNER,
    FOCUS,
    THREAT,
    PERSON,
    DESTINATION,
    /** At the place given with the decision. */
    POINT,
    /** Across the line to the partner. */
    AVERT,
    /** Away from the startling player and down. */
    LOWERED,
    /** Alternating left and right of the point of interest. */
    SCAN
}
