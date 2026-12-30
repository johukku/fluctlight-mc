package com.fluctlight.mc.core.mind;

/** What a place is worth to someone who wants something of it. Only the comparison between places means anything. */
public final class GroundScore {
    public enum Taste {
        /** Out of the enemy's sight, rather in the light than in a dark hole. */
        HIDE,
        /** Out of the enemy's sight, and the darker and narrower the better: what lives in the dark creeps back into it. */
        CREEP_AWAY,
        /** Sees the enemy, and from a little above. */
        SHOOT,
        /** Where whoever wants to pass has to pass. */
        BLOCK,
        /** Sees far and is seen. */
        LOOK_OUT
    }

    /** How long a place once looked at is remembered. */
    public static final long CACHE = 100L;
    private static final double MOVED_SQ = 4.0 * 4.0;
    private static final double LOWEST_RISE = 1.0;
    private static final double HIGHEST_RISE = 3.0;
    private static final float WALK_COST = 0.05f;

    private GroundScore() {
    }

    /**
     * @param covered whether the enemy cannot see this place
     * @param gap     whether it is a gap between walls
     * @param rise    how much higher it lies than where the one who asks stands
     * @param light   0 to 15
     * @param walk    how far it is
     */
    public static float score(Taste taste, boolean covered, boolean gap, double rise, int light, double walk) {
        float bright = Math.max(0, Math.min(15, light)) / 15.0f;
        float worth = switch (taste) {
            case HIDE -> (covered ? 1.0f : 0.0f) + 0.25f * bright - (gap ? 0.10f : 0.0f);
            case CREEP_AWAY -> (covered ? 1.0f : 0.0f) + 0.35f * (1.0f - bright) + (gap ? 0.15f : 0.0f);
            case SHOOT -> (covered ? 0.0f : 0.5f) + 0.6f * height(rise);
            case BLOCK -> (gap ? 1.0f : 0.0f) + (covered ? 0.0f : 0.2f);
            case LOOK_OUT -> (covered ? 0.0f : 0.4f) + 0.6f * height(rise) + 0.15f * bright;
        };
        return worth - WALK_COST * (float) Math.max(0.0, walk);
    }

    /** A step up helps, a tower does not: from up there nobody comes down in time. */
    private static float height(double rise) {
        return rise < LOWEST_RISE || rise > HIGHEST_RISE ? 0.0f
                : 0.6f + 0.4f * (float) ((rise - LOWEST_RISE) / (HIGHEST_RISE - LOWEST_RISE));
    }

    /** Whether to look again: too long ago, or the enemy now sees it from elsewhere. */
    public static boolean isStale(long scoredAt, long now, double foeMovedSq) {
        return now - scoredAt >= CACHE || foeMovedSq > MOVED_SQ;
    }
}
