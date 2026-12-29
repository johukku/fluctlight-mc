package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightState;

/**
 * Who leads a squad of mixed kinds, and what the others are to it. Someone who carries the banner always goes first;
 * an officer without one only steps up where nobody carries it.
 */
public final class SquadRank {
    /** What an officer's word is worth beyond its character when a new leader is chosen. Slight: a great heart wins. */
    public static final float OFFICER_BONUS = 0.12f;

    private SquadRank() {
    }

    /**
     * Whether this one gathers others around itself now.
     *
     * @param banner        carries the banner of a patrol
     * @param officer       of a kind that others listen to
     * @param bannerNearby  someone else around carries the banner
     * @param squadNearby   there is a squad with a leader it could join
     * @param companionNear someone around belongs to nobody yet
     */
    public static boolean founds(boolean banner, boolean officer, boolean bannerNearby, boolean squadNearby, boolean companionNear) {
        return banner || (officer && !bannerNearby && !squadNearby && companionNear);
    }

    /** How strongly this one offers itself after the leader fell. */
    public static float bid(FluctlightState s, boolean officer) {
        return 0.5f * s.willTrait + 0.3f * s.boldness + 0.2f * s.warmth
                + 0.3f * Math.max(0.0f, s.allegiance.groupLambda) - 0.3f * s.x + (officer ? OFFICER_BONUS : 0.0f);
    }

    /** The place of a member in the line. */
    public static CollectiveRole roleOf(boolean leads, boolean vanguard) {
        return leads ? CollectiveRole.LEADER : (vanguard ? CollectiveRole.VANGUARD : CollectiveRole.SKIRMISHER);
    }
}
