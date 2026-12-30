package com.fluctlight.mc.core;

import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.CivicBond;
import com.fluctlight.mc.core.social.EscapeMemory;

import java.util.Arrays;
import java.util.Random;

/**
 * Per-mob Fluctlight state using fixed-size primitive parallel arrays (Top-K = 8, Archive = 16)
 * to keep memory and simulation cost O(1) with zero boxing.
 */
public final class FluctlightState {
    public static final int MAX_LINKS = 8;
    public static final float EVICT_AGE_SECONDS = 60.0f;
    public static final int MAX_ARCHIVE = 16;
    public static final int MAX_FACTS = 3;
    public static final int MAX_LIFE_RECORDS = 16;
    public static final float PROTECTED_LAMBDA_THRESHOLD = 0.30f;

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
    public float trialDeficit;

    public byte activeCmd = IntentCommand.VANILLA_DEFAULT.id();
    public short cmdDwell;
    public long cmdExpiryTick;
    public long targetUuidMost;
    public long targetUuidLeast;

    public int helpedCount;
    public int harmedCount;
    public byte archetype = SoulArchetype.QUINELLA.id();
    public boolean initialized;

    // 4-axis temperament genome (Baldwinian inheritance)
    public boolean temperamentInitialized;
    public float boldness = 0.50f;
    public float warmth = 0.50f;
    public float curiosityTrait = 0.50f;
    public float willTrait = 0.55f;

    // Tier-1 companion state
    public boolean isCastMember;
    public byte gestureState;
    public int syncRevision;
    public int lastSentRevision = -1;

    // Runtime-only scheduling / delta-sync bookkeeping (never serialized)
    public long lastStepTick;
    public long nextStepTick;
    public long nextHeartbeatTick;
    public int lastSentDigest;

    public long partnerUuidMost;
    public long partnerUuidLeast;
    public float todayBurden;
    public float todayGrace;
    public float rollingBurden;
    public float rollingGrace;
    public float unhealedRescueDamage;
    public float partnerAbuseAcc;
    public byte nightOutcome;
    public short avertNights;
    public short temptedKeptNights;
    public short totalCompanionDays;
    public long lastEvaluatedDay = -1L;
    public boolean bondReleased;
    public boolean pendingFarewell;
    public boolean mementoDelivered;
    /** Runtime-only: the keepsake is being spawned right now (re-entry guard, never serialized). */
    public boolean mementoInFlight;

    // Territory of an animal that let its bond go
    public boolean hasHome;
    public double homeX;
    public double homeY;
    public double homeZ;

    // Three Facts (oldest-first: 0..factCount-1)
    public int factCount;
    public final byte[] factTypes = new byte[MAX_FACTS];
    public final int[] factDays = new int[MAX_FACTS];
    public final String[] factSubjects = new String[]{"", "", ""};

    // Life Records (oldest-first: 0..lifeRecordCount-1)
    public int lifeRecordCount;
    public final byte[] lifeTypes = new byte[MAX_LIFE_RECORDS];
    public final int[] lifeDays = new int[MAX_LIFE_RECORDS];
    public final String[] lifeSubjects = new String[MAX_LIFE_RECORDS];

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
    public final float[] harmTrace = new float[MAX_LINKS];
    public final float[] directCredit = new float[MAX_LINKS];
    public final float[] lastSeenAge = new float[MAX_LINKS];
    public final int[] seenCount = new int[MAX_LINKS];
    /** Runtime-only: seconds for which this one's last scream still rings. Feeds the intent, never the reward. */
    public final float[] alarmLeft = new float[MAX_LINKS];

    // Long-term relationship archive (16 slots outside active observation Top-K)
    public int archiveCount;
    public final long[] archiveUuidMost = new long[MAX_ARCHIVE];
    public final long[] archiveUuidLeast = new long[MAX_ARCHIVE];
    public final float[] archiveLambda = new float[MAX_ARCHIVE];
    public final float[] archiveBaselineLambda = new float[MAX_ARCHIVE];
    public final int[] archiveSeenCount = new int[MAX_ARCHIVE];

    // The ninth link: the group this one belongs to, and what it lived through with it
    public final Allegiance allegiance = new Allegiance();
    /** Home, patron and commission. No group it joins or leaves touches them. */
    public final CivicBond civic = new CivicBond();
    /** Ways out that saved it. Personal: never inherited. */
    public final EscapeMemory escapes = new EscapeMemory();
    /** 0 = full. Only grows in hunters. */
    public float hunger = 0.30f;
    /** How little anyone else can do to this heart: 0 like everyone, 1 not at all. Belongs to the species, not saved. */
    public float unmoved;
    /** Runtime-only: how strongly its own heart wants what it is doing. A call of the group must outweigh this. */
    public float intentScore = 0.38f;

    public FluctlightState() {
        Arrays.fill(lifeSubjects, "");
    }

    public int findSlot(long most, long least) {
        for (int i = 0; i < count; i++) {
            if (uuidMost[i] == most && uuidLeast[i] == least) {
                return i;
            }
        }
        return -1;
    }

    public int findArchiveSlot(long most, long least) {
        for (int i = 0; i < archiveCount; i++) {
            if (archiveUuidMost[i] == most && archiveUuidLeast[i] == least) {
                return i;
            }
        }
        return -1;
    }

    public boolean isPartnerUuid(long most, long least) {
        return (partnerUuidMost != 0L || partnerUuidLeast != 0L)
                && most == partnerUuidMost
                && least == partnerUuidLeast;
    }

    private boolean isProtectedSlot(int slot) {
        if (Math.abs(lambda[slot]) >= PROTECTED_LAMBDA_THRESHOLD) {
            return true;
        }
        return isPartnerUuid(uuidMost[slot], uuidLeast[slot]);
    }

    public float getLambda(long most, long least) {
        int slot = findSlot(most, least);
        if (slot >= 0) {
            return lambda[slot];
        }
        int arch = findArchiveSlot(most, least);
        return arch >= 0 ? archiveLambda[arch] : 0.0f;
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
            archiveSlotIfWorthy(slot);
        }

        uuidMost[slot] = most;
        uuidLeast[slot] = least;
        entityIdHint[slot] = -1;

        int archIdx = findArchiveSlot(most, least);
        if (archIdx >= 0) {
            float restoredL = FluctlightMath.clamp(archiveLambda[archIdx], -1.0f, 1.0f);
            float restoredBase = FluctlightMath.clamp(archiveBaselineLambda[archIdx], -1.0f, 1.0f);
            lambda[slot] = restoredL;
            lambdaEval[slot] = restoredL;
            baselineLambda[slot] = restoredBase;
            seenCount[slot] = archiveSeenCount[archIdx];
            removeArchiveSlot(archIdx);
        } else {
            float base = FluctlightMath.clamp(baseline, -1.0f, 1.0f);
            lambda[slot] = base;
            lambdaEval[slot] = base;
            baselineLambda[slot] = base;
            seenCount[slot] = 0;
        }

        xOtherPrev[slot] = 0.0f;
        xOtherCurr[slot] = 0.0f;
        eTrace[slot] = 0.0f;
        harmTrace[slot] = 0.0f;
        directCredit[slot] = 0.0f;
        lastSeenAge[slot] = 0.0f;
        alarmLeft[slot] = 0.0f;

        int bit = 1 << slot;
        seenFlags &= ~bit;
        prevSeenFlags &= ~bit;
        return slot;
    }

    private void archiveSlotIfWorthy(int slot) {
        long most = uuidMost[slot];
        long least = uuidLeast[slot];
        if (most == 0L && least == 0L) {
            return;
        }
        boolean worthy = Math.abs(lambda[slot]) >= 0.15f
                || Math.abs(baselineLambda[slot]) >= PROTECTED_LAMBDA_THRESHOLD
                || isPartnerUuid(most, least);
        if (!worthy) {
            return;
        }

        int existing = findArchiveSlot(most, least);
        int dst;
        if (existing >= 0) {
            dst = existing;
        } else if (archiveCount < MAX_ARCHIVE) {
            dst = archiveCount++;
        } else {
            // Replace weakest non-partner archive entry
            int weakest = -1;
            float weakestAbs = Float.POSITIVE_INFINITY;
            for (int i = 0; i < archiveCount; i++) {
                if (isPartnerUuid(archiveUuidMost[i], archiveUuidLeast[i])) {
                    continue;
                }
                float absL = Math.abs(archiveLambda[i]);
                if (absL < weakestAbs) {
                    weakestAbs = absL;
                    weakest = i;
                }
            }
            if (weakest < 0) {
                return;
            }
            if (!isPartnerUuid(most, least) && Math.abs(lambda[slot]) < weakestAbs) {
                return;
            }
            dst = weakest;
        }

        archiveUuidMost[dst] = most;
        archiveUuidLeast[dst] = least;
        archiveLambda[dst] = FluctlightMath.clamp(lambda[slot], -1.0f, 1.0f);
        archiveBaselineLambda[dst] = FluctlightMath.clamp(baselineLambda[slot], -1.0f, 1.0f);
        archiveSeenCount[dst] = seenCount[slot];
    }

    private void removeArchiveSlot(int index) {
        if (index < 0 || index >= archiveCount) {
            return;
        }
        int last = archiveCount - 1;
        if (index != last) {
            archiveUuidMost[index] = archiveUuidMost[last];
            archiveUuidLeast[index] = archiveUuidLeast[last];
            archiveLambda[index] = archiveLambda[last];
            archiveBaselineLambda[index] = archiveBaselineLambda[last];
            archiveSeenCount[index] = archiveSeenCount[last];
        }
        archiveUuidMost[last] = 0L;
        archiveUuidLeast[last] = 0L;
        archiveLambda[last] = 0.0f;
        archiveBaselineLambda[last] = 0.0f;
        archiveSeenCount[last] = 0;
        archiveCount--;
    }

    private int selectEvictionSlot() {
        // Priority 1: evict stalest UNPROTECTED slot older than 60s
        // Protected slots (|lambda| >= 0.30 or primary partner) are exempt from the 60s rule.
        int staleSlot = -1;
        float maxStaleAge = EVICT_AGE_SECONDS;
        for (int i = 0; i < MAX_LINKS; i++) {
            if (isProtectedSlot(i)) {
                continue;
            }
            if (lastSeenAge[i] > maxStaleAge) {
                maxStaleAge = lastSeenAge[i];
                staleSlot = i;
            }
        }
        if (staleSlot >= 0) {
            return staleSlot;
        }

        // Priority 2: lowest importance score among UNPROTECTED slots
        int bestUnprotected = -1;
        float bestUnprotectedScore = Float.POSITIVE_INFINITY;
        for (int i = 0; i < MAX_LINKS; i++) {
            if (isProtectedSlot(i)) {
                continue;
            }
            float trace = Math.max(eTrace[i], harmTrace[i]);
            float score = Math.abs(lambda[i]) + 0.5f * trace - 0.02f * lastSeenAge[i];
            if (score < bestUnprotectedScore) {
                bestUnprotectedScore = score;
                bestUnprotected = i;
            }
        }
        if (bestUnprotected >= 0) {
            return bestUnprotected;
        }

        // Fallback (all 8 slots are protected): lowest importance among non-partner slots
        // (evicted slot will be saved to the 16-slot archive before overwrite).
        int bestSlot = 0;
        float bestScore = Float.POSITIVE_INFINITY;
        for (int i = 0; i < MAX_LINKS; i++) {
            if (isPartnerUuid(uuidMost[i], uuidLeast[i])) {
                continue;
            }
            float trace = Math.max(eTrace[i], harmTrace[i]);
            float score = Math.abs(lambda[i]) + 0.5f * trace - 0.02f * lastSeenAge[i];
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

    public void addHarmEligibility(long most, long least, float baseline, float amount) {
        int slot = findOrInsertSlot(most, least, baseline);
        if (slot < 0) {
            return;
        }
        harmTrace[slot] = FluctlightMath.clamp01(harmTrace[slot] + amount);
        lastSeenAge[slot] = 0.0f;
    }

    public void addDirectCredit(long most, long least, float baseline, float amount) {
        int slot = findOrInsertSlot(most, least, baseline);
        if (slot < 0) {
            return;
        }
        float effective = (bondReleased && amount > 0.0f) ? amount * 0.5f : amount;
        directCredit[slot] = FluctlightMath.clamp(directCredit[slot] + effective, -1.0f, 1.0f);
        lastSeenAge[slot] = 0.0f;
    }

    /** Someone known was hurt within earshot. Tells that they need help, not who did it. */
    public void raiseAlarm(long most, long least) {
        int slot = findSlot(most, least);
        if (slot >= 0) {
            alarmLeft[slot] = FluctlightMath.ALARM_SECONDS;
        }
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
        float clamped = FluctlightMath.clamp(newLambda, -1.0f, 1.0f) * (1.0f - unmoved);
        lambda[slot] = clamped;
        lambdaEval[slot] = clamped;
        xOtherPrev[slot] = xOtherCurr[slot];
        rewardFreeze = FluctlightMath.REWARD_FREEZE_TICKS;
        lastSeenAge[slot] = 0.0f;
        return clamped;
    }

    /**
     * A bond that is there from the beginning of an acquaintance and is what they return to: the value becomes the
     * baseline as well, so that time does not wear it off. Only what they do to each other changes it.
     */
    public float forceSetLastingLambda(long most, long least, float value) {
        float set = forceSetLambda(most, least, value, value);
        int slot = findSlot(most, least);
        if (slot >= 0) {
            baselineLambda[slot] = set;
        }
        return set;
    }

    /** Where the bond to someone settles if nothing happens; 0 for a stranger. */
    public float baselineTo(long most, long least) {
        int slot = findSlot(most, least);
        if (slot >= 0) {
            return baselineLambda[slot];
        }
        int archived = findArchiveSlot(most, least);
        return archived >= 0 ? archiveBaselineLambda[archived] : 0.0f;
    }

    /**
     * The only way to set the bond to the group from outside or by a rewrite. As with personal links, the value used
     * for reward moves along and learning pauses, so the change itself is never felt as joy or loss.
     */
    public void forceSetGroupLambda(float value) {
        allegiance.groupLambda = FluctlightMath.clamp(value, -1.0f, 1.0f);
        allegiance.groupLambdaEval = allegiance.groupLambda;
        allegiance.groupXPrev = allegiance.groupXCurr;
        rewardFreeze = FluctlightMath.REWARD_FREEZE_TICKS;
    }

    public void initTemperament(float boldness, float warmth, float curiosity, float will) {
        this.boldness = FluctlightMath.clamp01(boldness);
        this.warmth = FluctlightMath.clamp01(warmth);
        this.curiosityTrait = FluctlightMath.clamp01(curiosity);
        this.willTrait = FluctlightMath.clamp01(will);
        this.integrity = FluctlightMath.clamp(this.willTrait, 0.05f, 1.0f);
        this.temperamentInitialized = true;
    }

    public static void inheritTemperament(FluctlightState parentA, FluctlightState parentB, FluctlightState child, Random rng) {
        if (child == null) {
            return;
        }
        float bA = parentA != null ? parentA.boldness : 0.50f;
        float bB = parentB != null ? parentB.boldness : 0.50f;
        float wA = parentA != null ? parentA.warmth : 0.50f;
        float wB = parentB != null ? parentB.warmth : 0.50f;
        float cA = parentA != null ? parentA.curiosityTrait : 0.50f;
        float cB = parentB != null ? parentB.curiosityTrait : 0.50f;
        float wiA = parentA != null ? parentA.willTrait : 0.55f;
        float wiB = parentB != null ? parentB.willTrait : 0.55f;

        float sigma = 0.08f;
        float b = 0.5f * (bA + bB) + (float) (rng.nextGaussian() * sigma);
        float w = 0.5f * (wA + wB) + (float) (rng.nextGaussian() * sigma);
        float c = 0.5f * (cA + cB) + (float) (rng.nextGaussian() * sigma);
        float wi = 0.5f * (wiA + wiB) + (float) (rng.nextGaussian() * sigma);
        child.initTemperament(b, w, c, wi);
    }

    public void setGesture(GestureState gesture) {
        byte id = (gesture != null ? gesture : GestureState.CALM).id();
        if (this.gestureState != id) {
            this.gestureState = id;
            this.syncRevision++;
        }
    }

    public GestureState gesture() {
        return GestureState.fromId(gestureState);
    }

    public NightChoiceOutcome nightChoiceOutcome() {
        return NightChoiceOutcome.fromId(nightOutcome);
    }

    public void bindPrimaryPartner(long most, long least) {
        if (most == 0L && least == 0L) {
            return;
        }
        this.partnerUuidMost = most;
        this.partnerUuidLeast = least;
    }

    public float partnerLambda() {
        if (partnerUuidMost == 0L && partnerUuidLeast == 0L) {
            return 0.0f;
        }
        return getLambda(partnerUuidMost, partnerUuidLeast);
    }

    /**
     * Target resting distance in blocks, clamped strictly to [1.8f, 8.5f]
     * to avoid colliding with vanilla TamableAnimal follow (10m) and teleport (12m).
     */
    public float targetRestingDistance() {
        float lambdaPlus = Math.max(0.0f, partnerLambda());
        NightChoiceOutcome outcome = nightChoiceOutcome();
        boolean avertingOrReleased = bondReleased
                || outcome == NightChoiceOutcome.AVERT
                || outcome == NightChoiceOutcome.RELEASE;
        float d = 1.8f + 4.5f * (1.0f - lambdaPlus) + (avertingOrReleased ? 2.0f : 0.0f);
        return FluctlightMath.clamp(d, 1.8f, 8.5f);
    }

    public void recordEpisode(FactType type, int day, String subject, boolean addToLifeRecord) {
        if (type == null || type == FactType.NONE) {
            return;
        }
        String safeSubject = subject == null ? "" : subject;
        int safeDay = Math.max(0, day);

        // The same thing happening again on the same day is one memory, not several: drop the older
        // copy so a multi-hit fight cannot flush every other memory out of the three facts.
        for (int i = 0; i < factCount; i++) {
            if (factTypes[i] == type.id() && factDays[i] == safeDay && safeSubject.equals(factSubjects[i])) {
                for (int j = i; j < factCount - 1; j++) {
                    factTypes[j] = factTypes[j + 1];
                    factDays[j] = factDays[j + 1];
                    factSubjects[j] = factSubjects[j + 1];
                }
                factCount--;
                break;
            }
        }

        if (factCount < MAX_FACTS) {
            factTypes[factCount] = type.id();
            factDays[factCount] = safeDay;
            factSubjects[factCount] = safeSubject;
            factCount++;
        } else {
            for (int i = 0; i < MAX_FACTS - 1; i++) {
                factTypes[i] = factTypes[i + 1];
                factDays[i] = factDays[i + 1];
                factSubjects[i] = factSubjects[i + 1];
            }
            factTypes[MAX_FACTS - 1] = type.id();
            factDays[MAX_FACTS - 1] = safeDay;
            factSubjects[MAX_FACTS - 1] = safeSubject;
        }

        if (addToLifeRecord && !hasLifeRecord(type.id(), safeDay, safeSubject)) {
            if (lifeRecordCount < MAX_LIFE_RECORDS) {
                lifeTypes[lifeRecordCount] = type.id();
                lifeDays[lifeRecordCount] = safeDay;
                lifeSubjects[lifeRecordCount] = safeSubject;
                lifeRecordCount++;
            } else {
                for (int i = 0; i < MAX_LIFE_RECORDS - 1; i++) {
                    lifeTypes[i] = lifeTypes[i + 1];
                    lifeDays[i] = lifeDays[i + 1];
                    lifeSubjects[i] = lifeSubjects[i + 1];
                }
                lifeTypes[MAX_LIFE_RECORDS - 1] = type.id();
                lifeDays[MAX_LIFE_RECORDS - 1] = safeDay;
                lifeSubjects[MAX_LIFE_RECORDS - 1] = safeSubject;
            }
        }

        syncRevision++;
    }

    private boolean hasLifeRecord(byte typeId, int day, String subject) {
        for (int i = 0; i < lifeRecordCount; i++) {
            if (lifeTypes[i] == typeId && lifeDays[i] == day && subject.equals(lifeSubjects[i])) {
                return true;
            }
        }
        return false;
    }

    public void recordRescueWound(float normalizedDamage, int day, String partnerName) {
        float dmg = FluctlightMath.safeClamp(normalizedDamage, 0.0f, 1.0f, 0.0f);
        if (dmg <= 0.001f) {
            return;
        }
        unhealedRescueDamage = FluctlightMath.clamp(unhealedRescueDamage + dmg, 0.0f, 2.0f);
        recordEpisode(FactType.RETURNED_TO_RESCUE, day, partnerName, true);
    }

    public void recordPartnerCare(float actualRestoredNormalized, int day, String partnerName) {
        float restored = FluctlightMath.safeClamp(actualRestoredNormalized, 0.0f, 1.0f, 0.0f);
        if (restored <= 0.01f) {
            return;
        }
        if (unhealedRescueDamage > 0.0f) {
            float tended = Math.min(unhealedRescueDamage, restored);
            unhealedRescueDamage = Math.max(0.0f, unhealedRescueDamage - tended);
            todayBurden = FluctlightMath.clamp(todayBurden + tended, 0.0f, 2.0f);
        }
        todayGrace = FluctlightMath.clamp(todayGrace + 0.80f * restored, 0.0f, 2.0f);
        if (partnerUuidMost != 0L || partnerUuidLeast != 0L) {
            float credit = 0.25f * (0.5f + warmth) * restored;
            addDirectCredit(partnerUuidMost, partnerUuidLeast, 0.0f, credit);
        }
        helpedCount++;
        recordEpisode(FactType.HEALED_WOUND, day, partnerName, true);
    }

    public void recordMutualRescue(int day, String partnerName) {
        todayGrace = FluctlightMath.clamp(todayGrace + 0.35f, 0.0f, 2.0f);
        if (partnerUuidMost != 0L || partnerUuidLeast != 0L) {
            float credit = 0.20f * (0.5f + warmth);
            addDirectCredit(partnerUuidMost, partnerUuidLeast, 0.0f, credit);
        }
        helpedCount++;
        recordEpisode(FactType.RESCUED_BY_PARTNER, day, partnerName, true);
    }

    public void recordPartnerAbuse(float normalizedDamage, int day, String partnerName) {
        float dmg = FluctlightMath.safeClamp(normalizedDamage, 0.0f, 1.0f, 0.0f);
        if (dmg <= 0.001f) {
            return;
        }
        todayBurden = FluctlightMath.clamp(todayBurden + 0.50f * dmg, 0.0f, 2.0f);
        partnerAbuseAcc = FluctlightMath.clamp(partnerAbuseAcc + dmg, 0.0f, 10.0f);
        if (partnerUuidMost != 0L || partnerUuidLeast != 0L) {
            addDirectCredit(partnerUuidMost, partnerUuidLeast, 0.0f, -0.35f * dmg);
            addHarmEligibility(partnerUuidMost, partnerUuidLeast, 0.0f, Math.min(1.0f, 0.6f + dmg));
        }
        harmedCount++;
        recordEpisode(FactType.STRUCK_BY_PARTNER, day, partnerName, true);
    }

    public void syncSnapshots() {
        xPrev = x;
        cPrev = c;
        for (int i = 0; i < count; i++) {
            lambdaEval[i] = lambda[i];
            xOtherPrev[i] = xOtherCurr[i];
        }
        allegiance.syncSnapshot();
    }

    public IntentCommand command() {
        return IntentCommand.fromId(activeCmd);
    }

    /**
     * True when the current command was not renewed by a core step before its absolute deadline
     * (e.g. the mob dropped to a distant LOD). An expired command must not hold the mob's AI.
     */
    public boolean isCommandExpired(long gameTime) {
        return cmdExpiryTick > 0L && gameTime >= cmdExpiryTick;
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
        trialDeficit = FluctlightMath.safeClamp(trialDeficit, 0.0f, 1.0f, 0.0f);
        boldness = FluctlightMath.safeClamp(boldness, 0.0f, 1.0f, 0.50f);
        warmth = FluctlightMath.safeClamp(warmth, 0.0f, 1.0f, 0.50f);
        curiosityTrait = FluctlightMath.safeClamp(curiosityTrait, 0.0f, 1.0f, 0.50f);
        willTrait = FluctlightMath.safeClamp(willTrait, 0.0f, 1.0f, 0.55f);
        todayBurden = FluctlightMath.safeClamp(todayBurden, 0.0f, 2.0f, 0.0f);
        todayGrace = FluctlightMath.safeClamp(todayGrace, 0.0f, 2.0f, 0.0f);
        rollingBurden = FluctlightMath.safeClamp(rollingBurden, 0.0f, 1.0f, 0.0f);
        rollingGrace = FluctlightMath.safeClamp(rollingGrace, 0.0f, 1.0f, 0.0f);
        unhealedRescueDamage = FluctlightMath.safeClamp(unhealedRescueDamage, 0.0f, 2.0f, 0.0f);
        partnerAbuseAcc = FluctlightMath.safeClamp(partnerAbuseAcc, 0.0f, 10.0f, 0.0f);
        hunger = FluctlightMath.safeClamp(hunger, 0.0f, 1.0f, 0.30f);
        allegiance.sanitize();
        civic.sanitize();

        if (fractureCount < 0) fractureCount = 0;
        if (stigmaLevel < 0) stigmaLevel = 0;
        if (stigmaLevel > 3) stigmaLevel = 3;
        if (rewriteCooldown < 0) rewriteCooldown = 0;
        if (rewardFreeze < 0) rewardFreeze = 0;
        if (avertNights < 0) avertNights = 0;
        if (temptedKeptNights < 0) temptedKeptNights = 0;
        if (totalCompanionDays < 0) totalCompanionDays = 0;
        if (count < 0) count = 0;
        if (count > MAX_LINKS) count = MAX_LINKS;
        if (archiveCount < 0) archiveCount = 0;
        if (archiveCount > MAX_ARCHIVE) archiveCount = MAX_ARCHIVE;
        if (factCount < 0) factCount = 0;
        if (factCount > MAX_FACTS) factCount = MAX_FACTS;
        if (lifeRecordCount < 0) lifeRecordCount = 0;
        if (lifeRecordCount > MAX_LIFE_RECORDS) lifeRecordCount = MAX_LIFE_RECORDS;

        for (int i = 0; i < count; i++) {
            lambda[i] = FluctlightMath.safeClamp(lambda[i], -1.0f, 1.0f, 0.0f);
            lambdaEval[i] = FluctlightMath.safeClamp(lambdaEval[i], -1.0f, 1.0f, lambda[i]);
            baselineLambda[i] = FluctlightMath.safeClamp(baselineLambda[i], -1.0f, 1.0f, 0.0f);
            xOtherPrev[i] = FluctlightMath.safeClamp(xOtherPrev[i], 0.0f, 1.0f, 0.0f);
            xOtherCurr[i] = FluctlightMath.safeClamp(xOtherCurr[i], 0.0f, 1.0f, 0.0f);
            eTrace[i] = FluctlightMath.safeClamp(eTrace[i], 0.0f, 1.0f, 0.0f);
            harmTrace[i] = FluctlightMath.safeClamp(harmTrace[i], 0.0f, 1.0f, 0.0f);
            directCredit[i] = FluctlightMath.safeClamp(directCredit[i], -1.0f, 1.0f, 0.0f);
            lastSeenAge[i] = FluctlightMath.safeClamp(lastSeenAge[i], 0.0f, 10000.0f, 0.0f);
        }
        for (int i = 0; i < archiveCount; i++) {
            archiveLambda[i] = FluctlightMath.safeClamp(archiveLambda[i], -1.0f, 1.0f, 0.0f);
            archiveBaselineLambda[i] = FluctlightMath.safeClamp(archiveBaselineLambda[i], -1.0f, 1.0f, 0.0f);
        }
        for (int i = 0; i < MAX_FACTS; i++) {
            if (factSubjects[i] == null) {
                factSubjects[i] = "";
            }
        }
        for (int i = 0; i < MAX_LIFE_RECORDS; i++) {
            if (lifeSubjects[i] == null) {
                lifeSubjects[i] = "";
            }
        }
    }
}
