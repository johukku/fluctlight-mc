package com.fluctlight.mc.core.legion;

/** How the riders of a squad go about it, as the numbers are. */
public enum CavalryPosture {
    /** All of them at one place of the line, at the same moment. */
    SPEARHEAD_FOCUS,
    /** All around the enemy, everyone from another side: in, through, out, and on around. */
    DISPERSED_ENCIRCLE,
    /** Close together and out of reach, on the side where the bows are, until someone over there makes a mistake. */
    CLUSTER_SKIRMISH;

    public static CavalryPosture of(ForceBalance balance) {
        return switch (balance) {
            case EVEN -> SPEARHEAD_FOCUS;
            case ADVANTAGE -> DISPERSED_ENCIRCLE;
            case DISADVANTAGE -> CLUSTER_SKIRMISH;
        };
    }

    /** Whether they ride around the enemy between two charges, and do not draw up in front of it. */
    public boolean circles() {
        return this != SPEARHEAD_FOCUS;
    }
}
