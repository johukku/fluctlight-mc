package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightMath;

/**
 * Whether one of a village's people, once it is safe itself, throws something to help. Character and bonds decide
 * whether it does; what the throw can do is the same for everyone.
 */
public final class AidPolicy {
    public enum Verdict {
        KEEP_RUNNING,
        /** Takes something in hand, looks, and puts it away again. */
        THINK_BETTER_OF_IT,
        LEND_A_HAND
    }

    public static final float LEND_AT = 0.55f;
    public static final float THINK_AT = 0.45f;

    public static final long PEEK = 7L;
    public static final long PERSONAL_COOLDOWN = 120L;
    /** Whoever was just hit is left alone for so long: help must not become a prison. */
    public static final long TARGET_IMMUNITY = 60L;
    public static final long SAFE_SINCE_HURT = 80L;
    public static final long DAZE = 8L;
    public static final long CARE_COOLDOWN = 100L;
    /** A gift counts as help only if it is really eaten, and soon. */
    public static final long CREDIT_WITHIN = 600L;
    public static final long POCKET_REFILL = 600L;

    /** What a villager needs to have children: that much it keeps for itself. */
    public static final int RESERVE_POINTS = 12;
    public static final int MAX_IN_VILLAGE = 2;
    public static final int MAX_IN_DIMENSION = 6;
    public static final int CARES_PER_DAY = 2;
    public static final int POCKET = 3;

    public static final double PUSH = 0.14;
    public static final double NEAR = 6.0;
    /** Behind a golem or a wall it dares to do it from closer by. */
    public static final double NEAR_IN_COVER = 4.0;
    public static final double FAR = 10.0;
    public static final double CARE_NEAR = 2.0;
    public static final double CARE_FAR = 6.0;

    private static final float HEALTHY = 0.60f;
    private static final int MAX_COUNTED = 3;
    private static final double UNMOVED = 0.5;
    private static final int HUNGRY = 14;
    private static final float PLAYER_HURT = 0.60f;
    private static final float PLAYER_LAMBDA = 0.20f;
    private static final float VILLAGER_HURT = 0.70f;
    private static final float VILLAGER_LAMBDA = 0.15f;
    /** Soldiers are tended like neighbours, once somebody knows them or they serve under the banner of the village. */
    public static final float SOLDIER_HURT = VILLAGER_HURT;
    public static final float SOLDIER_LAMBDA = VILLAGER_LAMBDA;

    private AidPolicy() {
    }

    /**
     * How much it has it in it right now.
     *
     * @param lambdaWard   what the one in need means to it
     * @param recentAllies how many others have just done the same; courage is catching, but only so much
     * @param hp           share of its own health
     */
    public static float pluck(float boldness, float warmth, float lambdaWard, boolean inCover, int recentAllies, float hp) {
        return boldness + 0.35f * Math.max(0.0f, lambdaWard) + 0.20f * warmth + (inCover ? 0.20f : 0.0f)
                + 0.05f * Math.max(0, Math.min(MAX_COUNTED, recentAllies)) - 0.50f * (1.0f - FluctlightMath.clamp01(hp));
    }

    /** With a friend or a wall in the way even the bold put it away again. */
    public static Verdict decide(float pluck, boolean laneClear) {
        if (pluck < THINK_AT) {
            return Verdict.KEEP_RUNNING;
        }
        return pluck >= LEND_AT && laneClear ? Verdict.LEND_A_HAND : Verdict.THINK_BETTER_OF_IT;
    }

    /**
     * Whether it is out of danger enough to stop running at all.
     *
     * @param busy           asleep or trading
     * @param targeted       the enemy is after this very one
     * @param wayBack        there is ground behind it to withdraw to
     * @param foeFightsFriend the enemy is attacking someone it would help; one that attacks nobody is left alone
     */
    public static boolean isSafeToPeek(boolean adult, boolean busy, float hp, long sinceHurt, boolean targeted,
                                       double distance, boolean inCover, boolean wayBack, boolean foeFightsFriend) {
        return adult && !busy && hp >= HEALTHY && sinceHurt >= SAFE_SINCE_HURT && !targeted && wayBack && foeFightsFriend
                && distance >= (inCover ? NEAR_IN_COVER : NEAR) && distance <= FAR;
    }

    /** How hard a thrown thing pushes. Nothing at all against those who stand like a rock. */
    public static double push(double knockbackResistance) {
        return knockbackResistance >= UNMOVED ? 0.0 : PUSH * (1.0 - Math.max(0.0, knockbackResistance));
    }

    // ---- Food for a friend ----------------------------------------------------------------------------

    /** Whether it can give this away and still keep what it needs itself. */
    public static boolean sparesFood(int pointsInTotal, int pointsGiven) {
        return pointsGiven > 0 && pointsInTotal - pointsGiven >= RESERVE_POINTS;
    }

    public static boolean playerNeedsCare(int foodLevel, float hp, float lambda) {
        return lambda >= PLAYER_LAMBDA && (foodLevel <= HUNGRY || hp < PLAYER_HURT);
    }

    public static boolean villagerNeedsCare(float hp, float lambda) {
        return lambda >= VILLAGER_LAMBDA && hp < VILLAGER_HURT;
    }

    public static boolean inCareRange(double distance) {
        return distance >= CARE_NEAR && distance <= CARE_FAR;
    }
}
