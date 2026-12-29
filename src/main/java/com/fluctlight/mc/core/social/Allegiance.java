package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightMath;

/**
 * The ninth link of a Fluctlight: not to someone, but to the group it belongs to. It has a slot of its own, so a
 * herd of twenty does not push out the eight personal relationships.
 *
 * Only what the member lives through moves {@link #groupLambda}: wounds taken on duty, relief of the group,
 * a danger overcome together. Hearing an order or a rumor never does. Interventions from outside go through
 * {@link com.fluctlight.mc.core.FluctlightState#forceSetGroupLambda}.
 */
public final class Allegiance {
    /** Bond of one that joined as an adult, and of one that was born into the group. */
    public static final float NEWCOMER = 0.25f;
    public static final float BORN_INTO = 0.45f;
    /** What having come through one danger together is worth, once per danger. */
    public static final float SHARED_ORDEAL = 0.20f;
    /** Below this a member no longer listens. */
    public static final float ESTRANGED = -0.15f;
    private static final float GRIEF_HALF_LIFE = 10.0f;
    private static final float LOSS_HALF_LIFE = 30.0f;
    private static final float MEMORY_HALF_LIFE = 120.0f;

    public long groupMost;
    public long groupLeast;
    public CollectiveKind kind = CollectiveKind.HERD;
    public CollectiveRole role = CollectiveRole.FOLLOWER;

    public float groupLambda;
    /** Value used for reward, like lambdaEval of the personal links. */
    public float groupLambdaEval;
    public float baseline;
    public float eTrace;
    public float harmTrace;
    public float directCredit;
    /** How badly off the group looks to this member, from the company it perceives itself. */
    public float groupXPrev;
    public float groupXCurr;
    private boolean groupSeen;
    private boolean groupSeenBefore;

    public float grief;
    public float groupCrisis;
    public float resolve = 0.5f;
    public MoraleStance stance = MoraleStance.HOLDING;
    /** Comrades it saw fall, fading over time. */
    public float losses;

    /** The one this member believes to lead. */
    public long commanderMost;
    public long commanderLeast;
    /** It knows that this commander is dead. What they meant to it stays in {@link #lostLambda}, and fades once someone else leads. */
    public boolean commanderLost;
    public float lostLambda;

    private long lastOrdeal;

    public boolean belongs() {
        return groupMost != 0L || groupLeast != 0L;
    }

    public boolean isIn(long most, long least) {
        return belongs() && groupMost == most && groupLeast == least;
    }

    public boolean sharesGroupWith(Allegiance other) {
        return other.isIn(groupMost, groupLeast);
    }

    /** Joining the group one is already in changes nothing. */
    public void join(long most, long least, CollectiveKind kind, float bond) {
        if (isIn(most, least)) {
            return;
        }
        leave();
        groupMost = most;
        groupLeast = least;
        this.kind = kind;
        baseline = FluctlightMath.clamp(bond, -1.0f, 1.0f);
        groupLambda = baseline;
        groupLambdaEval = baseline;
    }

    /** Out of the group. Grief is personal and stays. */
    public void leave() {
        groupMost = 0L;
        groupLeast = 0L;
        role = CollectiveRole.FOLLOWER;
        groupLambda = 0.0f;
        groupLambdaEval = 0.0f;
        baseline = 0.0f;
        eTrace = 0.0f;
        harmTrace = 0.0f;
        directCredit = 0.0f;
        groupXPrev = 0.0f;
        groupXCurr = 0.0f;
        groupSeen = false;
        groupSeenBefore = false;
        groupCrisis = 0.0f;
        losses = 0.0f;
        stance = MoraleStance.HOLDING;
        forgetCommander();
    }

    public void follow(long most, long least) {
        commanderMost = most;
        commanderLeast = least;
        commanderLost = false;
    }

    public boolean hasCommander() {
        return commanderMost != 0L || commanderLeast != 0L;
    }

    public boolean isCommander(long most, long least) {
        return hasCommander() && commanderMost == most && commanderLeast == least;
    }

    /** Nobody knows where they went. No grief: only nobody to follow. */
    public void forgetCommander() {
        commanderMost = 0L;
        commanderLeast = 0L;
        commanderLost = false;
        lostLambda = 0.0f;
    }

    // ---- Experience -----------------------------------------------------------------------------------

    public void beginObservation() {
        groupSeenBefore = groupSeen;
        groupSeen = false;
    }

    public void observeGroup(float deficit) {
        float x = FluctlightMath.clamp01(deficit);
        if (!groupSeenBefore) {
            groupXPrev = x;
        }
        groupXCurr = x;
        groupSeen = true;
    }

    /** A wound taken while on duty for the group. */
    public void woundedOnDuty(float amount) {
        harmTrace = FluctlightMath.clamp01(harmTrace + amount);
    }

    /** In good company: relief that comes now will be put down to the group. */
    public void inCompany(float amount) {
        eTrace = FluctlightMath.clamp01(eTrace + amount);
    }

    /**
     * Came through a danger with the others.
     *
     * @param ordeal identifies the danger; the same one counts once, however often it is told
     */
    public boolean overcame(long ordeal) {
        if (!belongs() || ordeal == 0L || ordeal == lastOrdeal) {
            return false;
        }
        lastOrdeal = ordeal;
        directCredit = FluctlightMath.clamp(directCredit + SHARED_ORDEAL, -1.0f, 1.0f);
        return true;
    }

    // ---- Called by FluctlightMath.step ----------------------------------------------------------------

    /** Share of the group in this step's reward, from the value frozen at the last step. */
    public float relief() {
        return groupSeen && groupSeenBefore ? groupLambdaEval * (groupXPrev - groupXCurr) : 0.0f;
    }

    /**
     * The same three factors as the personal links. While rewards are frozen nothing at all is learned, and a
     * pending credit waits.
     */
    public void learn(boolean frozen, float delta, float dtSec) {
        float decay = (float) Math.exp(-dtSec / FluctlightMath.TAU_ELIGIBILITY);
        eTrace = FluctlightMath.clamp01(eTrace * decay);
        harmTrace = FluctlightMath.clamp01(harmTrace * decay);
        if (!belongs() || frozen) {
            return;
        }
        float learned = FluctlightMath.ETA * Math.max(0.0f, delta) * eTrace
                + FluctlightMath.ETA * Math.min(0.0f, delta) * harmTrace
                + FluctlightMath.ETA_DIRECT * directCredit
                - FluctlightMath.GAMMA_LAMBDA * dtSec * (groupLambda - baseline);
        groupLambda = FluctlightMath.clamp(groupLambda + learned, -1.0f, 1.0f);
        directCredit = 0.0f;
    }

    /** Time heals, at every level of detail. */
    public void fade(float dtSec) {
        grief = settle(grief, GRIEF_HALF_LIFE, dtSec);
        losses = settle(losses, LOSS_HALF_LIFE, dtSec);
        if (!commanderLost) {
            lostLambda = Math.signum(lostLambda) * settle(Math.abs(lostLambda), MEMORY_HALF_LIFE, dtSec);
        }
    }

    private static float settle(float v, float halfLife, float dtSec) {
        float next = v * (float) Math.pow(0.5, dtSec / halfLife);
        return next < 0.005f ? 0.0f : next;
    }

    public void syncSnapshot() {
        groupLambdaEval = groupLambda;
        groupXPrev = groupXCurr;
    }

    public void sanitize() {
        groupLambda = FluctlightMath.safeClamp(groupLambda, -1.0f, 1.0f, 0.0f);
        groupLambdaEval = FluctlightMath.safeClamp(groupLambdaEval, -1.0f, 1.0f, groupLambda);
        baseline = FluctlightMath.safeClamp(baseline, -1.0f, 1.0f, 0.0f);
        eTrace = FluctlightMath.safeClamp(eTrace, 0.0f, 1.0f, 0.0f);
        harmTrace = FluctlightMath.safeClamp(harmTrace, 0.0f, 1.0f, 0.0f);
        directCredit = FluctlightMath.safeClamp(directCredit, -1.0f, 1.0f, 0.0f);
        groupXPrev = FluctlightMath.safeClamp(groupXPrev, 0.0f, 1.0f, 0.0f);
        groupXCurr = FluctlightMath.safeClamp(groupXCurr, 0.0f, 1.0f, 0.0f);
        grief = FluctlightMath.safeClamp(grief, 0.0f, 1.0f, 0.0f);
        groupCrisis = FluctlightMath.safeClamp(groupCrisis, 0.0f, 3.0f, 0.0f);
        resolve = FluctlightMath.safeClamp(resolve, -2.0f, 2.0f, 0.5f);
        losses = FluctlightMath.safeClamp(losses, 0.0f, 32.0f, 0.0f);
        lostLambda = FluctlightMath.safeClamp(lostLambda, -1.0f, 1.0f, 0.0f);
    }
}
