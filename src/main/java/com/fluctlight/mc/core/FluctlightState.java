package com.fluctlight.mc.core;

/**
 * Per-mob Fluctlight state using fixed-size primitive parallel arrays (Top-K = 8)
 * to keep memory and simulation cost O(1) with zero boxing.
 */
public final class FluctlightState {
    public static final int MAX_LINKS = 8;
    public static final float EVICT_AGE_SECONDS = 60.0f;

    public float x;
    public float c;
    public float xPrev;
    public float cPrev;
    public float rAvg;
    public float lastReward;
    public float lastDelta;
    public float lastDrive;
    public float lastEmpathyPain;

    public float integrity = 0.55f;
    public float rewriteThreshold = 1.10f;
    public float crisisAcc;
    public short fractureCount;
    public byte stigmaLevel;
    public short rewriteCooldown;
    public byte rewardFreeze;

    public float threatRaw;
    public float pendingCuriosity;
    public float beaconDeficit;

    public byte activeCmd = IntentCommand.VANILLA_DEFAULT.id();
    public short cmdDwell;
    public long targetUuidMost;
    public long targetUuidLeast;

    public int helpedCount;
    public int harmedCount;
    public byte archetype = SoulArchetype.QUINELLA.id();
    public boolean initialized;

    // Sparse Top-K empathy links
    public int count;
    public int seenFlags;
    public int prevSeenFlags;
    public final long[] uuidMost = new long[MAX_LINKS];
    public final long[] uuidLeast = new long[MAX_LINKS];
    public final int[] entityIdHint = new int[MAX_LINKS];
    public final float[] lambda = new float[MAX_LINKS];
    public final float[] lambdaEval = new float[MAX_LINKS];
    public final float[] baselineLambda = new float[MAX_LINKS];
    public final float[] xOtherPrev = new float[MAX_LINKS];
    public final float[] xOtherCurr = new float[MAX_LINKS];
    public final float[] eTrace = new float[MAX_LINKS];
    public final float[] directCredit = new float[MAX_LINKS];
    public final float[] lastSeenAge = new float[MAX_LINKS];
    public final int[] seenCount = new int[MAX_LINKS];

    public int findSlot(long most, long least) {
        for (int i = 0; i < count; i++) {
            if (uuidMost[i] == most && uuidLeast[i] == least) {
                return i;
            }
        }
        return -1;
    }

    public float getLambda(long most, long least) {
        int slot = findSlot(most, least);
        return slot >= 0 ? lambda[slot] : 0.0f;
    }

    public float getOtherDeficit(long most, long least) {
        int slot = findSlot(most, least);
        return slot >= 0 ? xOtherCurr[slot] : 0.0f;
    }

    public int findOrInsertSlot(long most, long least, float baseline) {
        if (most == 0L && least == 0L) {
            return -1;
        }
        int existing = findSlot(most, least);
        if (existing >= 0) {
            return existing;
        }

        int slot;
        if (count < MAX_LINKS) {
            slot = count++;
        } else {
            slot = selectEvictionSlot();
        }

        uuidMost[slot] = most;
        uuidLeast[slot] = least;
        entityIdHint[slot] = -1;
        float base = FluctlightMath.clamp(baseline, -1.0f, 1.0f);
        lambda[slot] = base;
        lambdaEval[slot] = base;
        baselineLambda[slot] = base;
        xOtherPrev[slot] = 0.0f;
        xOtherCurr[slot] = 0.0f;
        eTrace[slot] = 0.0f;
        directCredit[slot] = 0.0f;
        lastSeenAge[slot] = 0.0f;
        seenCount[slot] = 0;

        int bit = 1 << slot;
        seenFlags &= ~bit;
        prevSeenFlags &= ~bit;
        return slot;
    }

    private int selectEvictionSlot() {
        // Priority 1: evict stalest slot older than 60s
        int staleSlot = -1;
        float maxStaleAge = EVICT_AGE_SECONDS;
        for (int i = 0; i < MAX_LINKS; i++) {
            if (lastSeenAge[i] > maxStaleAge) {
                maxStaleAge = lastSeenAge[i];
                staleSlot = i;
            }
        }
        if (staleSlot >= 0) {
            return staleSlot;
        }

        // Priority 2: lowest importance score |λ| + 0.5*e - 0.02*age
        int bestSlot = 0;
        float bestScore = Float.POSITIVE_INFINITY;
        for (int i = 0; i < MAX_LINKS; i++) {
            float score = Math.abs(lambda[i]) + 0.5f * eTrace[i] - 0.02f * lastSeenAge[i];
            if (score < bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    public void beginObservationWindow() {
        prevSeenFlags = seenFlags;
        seenFlags = 0;
    }

    public void markObserved(long most, long least, int entityId, float baseline, float otherX) {
        int slot = findOrInsertSlot(most, least, baseline);
        if (slot < 0) {
            return;
        }
        boolean wasSeen = (prevSeenFlags & (1 << slot)) != 0;
        if (!wasSeen) {
            int sc = seenCount[slot];
            float novelty = 0.25f / (1.0f + 0.8f * sc);
            pendingCuriosity = FluctlightMath.clamp01(pendingCuriosity + novelty);
            if (sc < 1000) {
                seenCount[slot] = sc + 1;
            }
            xOtherPrev[slot] = FluctlightMath.clamp01(otherX);
        }
        entityIdHint[slot] = entityId;
        xOtherCurr[slot] = FluctlightMath.clamp01(otherX);
        lastSeenAge[slot] = 0.0f;
        seenFlags |= (1 << slot);
    }

    public void addEligibility(long most, long least, float baseline, float amount) {
        int slot = findOrInsertSlot(most, least, baseline);
        if (slot < 0) {
            return;
        }
        eTrace[slot] = FluctlightMath.clamp01(eTrace[slot] + amount);
        lastSeenAge[slot] = 0.0f;
    }

    public void addDirectCredit(long most, long least, float baseline, float amount) {
        int slot = findOrInsertSlot(most, least, baseline);
        if (slot < 0) {
            return;
        }
        directCredit[slot] = FluctlightMath.clamp(directCredit[slot] + amount, -1.0f, 1.0f);
        lastSeenAge[slot] = 0.0f;
    }

    /**
     * Externally intervenes on lambda (e.g. Lambda Injector).
     * Immediately synchronizes lambdaEval and activates rewardFreeze to prevent reward hacking.
     */
    public float forceSetLambda(long most, long least, float baseline, float newLambda) {
        int slot = findOrInsertSlot(most, least, baseline);
        if (slot < 0) {
            return 0.0f;
        }
        float clamped = FluctlightMath.clamp(newLambda, -1.0f, 1.0f);
        lambda[slot] = clamped;
        lambdaEval[slot] = clamped;
        xOtherPrev[slot] = xOtherCurr[slot];
        rewardFreeze = FluctlightMath.REWARD_FREEZE_TICKS;
        lastSeenAge[slot] = 0.0f;
        return clamped;
    }

    public void syncSnapshots() {
        xPrev = x;
        cPrev = c;
        for (int i = 0; i < count; i++) {
            lambdaEval[i] = lambda[i];
            xOtherPrev[i] = xOtherCurr[i];
        }
    }

    public IntentCommand command() {
        return IntentCommand.fromId(activeCmd);
    }

    public SoulArchetype soulArchetype() {
        return SoulArchetype.fromId(archetype);
    }

    public float strongestAbsLambda() {
        float best = 0.0f;
        for (int i = 0; i < count; i++) {
            if (Math.abs(lambda[i]) > Math.abs(best)) {
                best = lambda[i];
            }
        }
        return best;
    }

    public void sanitize() {
        x = FluctlightMath.safeClamp(x, 0.0f, 1.0f, 0.0f);
        c = FluctlightMath.safeClamp(c, 0.0f, 1.0f, 0.0f);
        xPrev = FluctlightMath.safeClamp(xPrev, 0.0f, 1.0f, x);
        cPrev = FluctlightMath.safeClamp(cPrev, 0.0f, 1.0f, c);
        rAvg = FluctlightMath.safeClamp(rAvg, -1.0f, 1.0f, 0.0f);
        lastReward = FluctlightMath.safeClamp(lastReward, -1.0f, 1.0f, 0.0f);
        lastDelta = FluctlightMath.safeClamp(lastDelta, -1.0f, 1.0f, 0.0f);
        lastDrive = FluctlightMath.safeClamp(lastDrive, 0.0f, 1.5f, 0.0f);
        lastEmpathyPain = FluctlightMath.safeClamp(lastEmpathyPain, 0.0f, 1.0f, 0.0f);
        integrity = FluctlightMath.safeClamp(integrity, 0.05f, 1.0f, 0.55f);
        rewriteThreshold = FluctlightMath.safeClamp(rewriteThreshold, 0.55f, 2.5f, 1.10f);
        crisisAcc = FluctlightMath.safeClamp(crisisAcc, 0.0f, 2.0f * rewriteThreshold, 0.0f);
        threatRaw = FluctlightMath.safeClamp(threatRaw, 0.0f, 2.0f, 0.0f);
        pendingCuriosity = FluctlightMath.safeClamp(pendingCuriosity, 0.0f, 1.0f, 0.0f);
        beaconDeficit = FluctlightMath.safeClamp(beaconDeficit, 0.0f, 1.0f, 0.0f);
        if (fractureCount < 0) fractureCount = 0;
        if (stigmaLevel < 0) stigmaLevel = 0;
        if (stigmaLevel > 3) stigmaLevel = 3;
        if (rewriteCooldown < 0) rewriteCooldown = 0;
        if (rewardFreeze < 0) rewardFreeze = 0;
        if (count < 0) count = 0;
        if (count > MAX_LINKS) count = MAX_LINKS;

        for (int i = 0; i < count; i++) {
            lambda[i] = FluctlightMath.safeClamp(lambda[i], -1.0f, 1.0f, 0.0f);
            lambdaEval[i] = FluctlightMath.safeClamp(lambdaEval[i], -1.0f, 1.0f, lambda[i]);
            baselineLambda[i] = FluctlightMath.safeClamp(baselineLambda[i], -1.0f, 1.0f, 0.0f);
            xOtherPrev[i] = FluctlightMath.safeClamp(xOtherPrev[i], 0.0f, 1.0f, 0.0f);
            xOtherCurr[i] = FluctlightMath.safeClamp(xOtherCurr[i], 0.0f, 1.0f, 0.0f);
            eTrace[i] = FluctlightMath.safeClamp(eTrace[i], 0.0f, 1.0f, 0.0f);
            directCredit[i] = FluctlightMath.safeClamp(directCredit[i], -1.0f, 1.0f, 0.0f);
            lastSeenAge[i] = FluctlightMath.safeClamp(lastSeenAge[i], 0.0f, 10000.0f, 0.0f);
        }
    }
}
