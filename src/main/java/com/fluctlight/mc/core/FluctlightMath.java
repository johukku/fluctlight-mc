package com.fluctlight.mc.core;

import java.util.Random;

/**
 * Pure-Java real-time mathematical core for Project: Fluctlight.
 * Implements homeostasis, curiosity, empathy coupling λ, one-step-fixed reward,
 * separated help/harm three-factor learning, time-normalized leaky crisis self-rewriting,
 * atomic intent mapping, deterministic dawn reflection, and archetype classification.
 */
public final class FluctlightMath {
    // Deficit weights
    public static final float W_HP = 0.50f;
    public static final float W_THREAT = 0.30f;
    public static final float W_FATIGUE = 0.20f;
    public static final float W_BEACON = 1.00f;

    // Decay time constants (seconds)
    public static final float TAU_CURIOSITY = 5.0f;
    public static final float TAU_ELIGIBILITY = 6.0f;
    public static final float THREAT_HALF_LIFE = 3.0f;

    // Drive & Reward
    public static final float GAMMA_P = 1.20f;
    public static final float U_X = 0.65f;
    public static final float U_LAMBDA = 0.55f;
    public static final float U_C = 0.20f;
    public static final float V_X = 1.40f;
    public static final float V_LAMBDA = 0.80f;
    public static final float V_C = 0.15f;

    /** Weight of the group's relief in the reward, and of grief in the own deficit. */
    public static final float V_GROUP = 0.30f;
    public static final float W_GRIEF = 0.20f;

    // Three-factor learning
    public static final float ALPHA_R_AVG = 0.15f;
    public static final float ETA = 0.22f;
    public static final float ETA_DIRECT = 0.50f;
    public static final float GAMMA_LAMBDA = 0.002f;

    // Self-rewrite parameters
    public static final float THETA_X = 0.60f;
    public static final float THETA_P = 0.45f;
    public static final float U_BASE = 0.55f;
    public static final float RHO_ACC = 0.92f;
    public static final float K_W = 4.50f;
    public static final float BETA_X = 0.45f;
    public static final float BETA_P = 0.35f;
    public static final float BETA_S = 0.12f;
    public static final float BETA_F = 0.10f;
    public static final float KAPPA_FLIP = 0.65f;
    public static final float EPS_SPITE = 0.15f;

    public static final short FRACTURE_COOLDOWN_TICKS = 200;
    public static final short CRYSTALLIZE_COOLDOWN_TICKS = 300;
    public static final byte REWARD_FREEZE_TICKS = 20;

    // Intent hysteresis & dwell
    public static final float INTENT_HYSTERESIS = 0.12f;
    public static final short MIN_CMD_DWELL_TICKS = 20;

    // Intent scores
    /** Hatred this deep needs no weakness of the victim to act, and is not talked out of it by small things. */
    public static final float DEEP_HATRED = -0.60f;
    private static final float BETRAY_BASE = 0.65f;
    private static final float BETRAY_WEAKNESS = 0.35f;
    /** What the scream of a friend is worth: as if it were in this much pain, plus an urge to go there. */
    private static final float ALARM_PAIN = 0.90f;
    private static final float ALARM_URGE = 0.35f;
    /** Company and novelty count this much while someone deeply hated or a screaming friend is around. */
    private static final float DISTRACTION = 0.60f;
    /** An alarm rings for 3 s and then fades over 2 s, unless it is raised again. */
    public static final float ALARM_SECONDS = 5.0f;
    private static final float ALARM_FADE_SECONDS = 2.0f;

    private FluctlightMath() {
    }

    public static float clamp(float v, float lo, float hi) {
        if (!Float.isFinite(v)) {
            return lo;
        }
        return v < lo ? lo : Math.min(v, hi);
    }

    public static float clamp01(float v) {
        return clamp(v, 0.0f, 1.0f);
    }

    public static float safeClamp(float v, float lo, float hi, float fallback) {
        if (!Float.isFinite(v)) {
            return fallback;
        }
        return v < lo ? lo : Math.min(v, hi);
    }

    public static float computeDeficit(float hpDeficit, float threat, float fatigue, float beacon) {
        return clamp01(W_HP * clamp01(hpDeficit)
                + W_THREAT * clamp01(threat)
                + W_FATIGUE * clamp01(fatigue)
                + W_BEACON * clamp01(beacon));
    }

    /**
     * Computes zero-sum pain resonance for Dilemma Tether trials:
     * max(selfBeaconDeficit, 0.75 * partnerDeficit), safely clamped to [0, 1].
     */
    public static float computeZeroSumResonance(float selfBeaconDeficit, float partnerDeficit) {
        float self = safeClamp(selfBeaconDeficit, 0.0f, 1.0f, 0.0f);
        float partner = safeClamp(partnerDeficit, 0.0f, 1.0f, 0.0f);
        return clamp01(Math.max(self, 0.75f * partner));
    }

    /**
     * Executes one Fluctlight update step following the strict update ordering
     * that prevents reward hacking on lambda self-rewrites.
     */
    public static RewriteEvent step(
            FluctlightState s,
            float hpDeficit,
            float fatigue,
            float dtSec,
            int lod,
            Random rng
    ) {
        if (lod >= 3 || dtSec <= 0.0f) {
            return null;
        }

        s.sanitize();
        int dtTicks = Math.max(1, Math.round(dtSec * 20.0f));
        boolean frozen = s.rewardFreeze > 0;
        if (s.rewriteCooldown > 0) {
            s.rewriteCooldown = (short) Math.max(0, s.rewriteCooldown - dtTicks);
        }
        if (s.rewardFreeze > 0) {
            s.rewardFreeze = (byte) Math.max(0, s.rewardFreeze - dtTicks);
        }
        s.cmdDwell = (short) Math.min(Short.MAX_VALUE, s.cmdDwell + dtTicks);

        // Age unseen links
        for (int k = 0; k < s.count; k++) {
            if ((s.seenFlags & (1 << k)) == 0) {
                s.lastSeenAge[k] = Math.min(10000.0f, s.lastSeenAge[k] + dtSec);
            }
            s.alarmLeft[k] = Math.max(0.0f, s.alarmLeft[k] - dtSec);
        }

        // 1. Update homeostasis deficit x_i and curiosity c_i
        float threatDecay = (float) Math.pow(0.5, dtSec / THREAT_HALF_LIFE);
        s.threatRaw = clamp(s.threatRaw * threatDecay, 0.0f, 2.0f);
        float dThreat = clamp01(s.threatRaw);
        float effectiveBeacon = Math.max(s.beaconDeficit, s.trialDeficit);
        s.allegiance.fade(dtSec);
        s.x = clamp01(computeDeficit(hpDeficit, dThreat, fatigue, effectiveBeacon) + W_GRIEF * s.allegiance.grief);
        s.c = clamp01(s.c * (float) Math.exp(-dtSec / TAU_CURIOSITY) + s.pendingCuriosity);
        s.pendingCuriosity = 0.0f;

        if (lod >= 2) {
            // LOD2: decay eligibility traces only, skip learning & rewrite
            float decayE = (float) Math.exp(-dtSec / TAU_ELIGIBILITY);
            for (int k = 0; k < s.count; k++) {
                s.eTrace[k] *= decayE;
                s.harmTrace[k] *= decayE;
                s.directCredit[k] = 0.0f;
            }
            s.allegiance.learn(true, 0.0f, dtSec);
            s.syncSnapshots();
            return null;
        }

        // 2. Drive & one-step-fixed reward using lambdaEval and commonMask
        int commonMask = s.seenFlags & s.prevSeenFlags;
        float posPainSum = 0.0f;
        float signedPainSum = 0.0f;
        for (int k = 0; k < s.count; k++) {
            if ((s.seenFlags & (1 << k)) != 0) {
                float xj = s.xOtherCurr[k];
                float l = s.lambdaEval[k];
                if (l > 0.0f) {
                    posPainSum += l * xj;
                }
                signedPainSum += l * xj;
            }
        }
        s.lastEmpathyPain = (float) Math.tanh(GAMMA_P * posPainSum);
        s.lastDrive = clamp(U_X * s.x + U_LAMBDA * (float) Math.tanh(GAMMA_P * signedPainSum) + U_C * s.c, 0.0f, 1.5f);

        // 3. Reward & RPE modulation signal delta_i
        // During rewardFreeze: force r = 0, delta = 0, skip rAvg update and trace learning.
        float r;
        float delta;
        if (frozen) {
            r = 0.0f;
            delta = 0.0f;
            s.lastReward = 0.0f;
            s.lastDelta = 0.0f;
        } else {
            float rX = V_X * (s.xPrev - s.x);
            float rL = 0.0f;
            for (int k = 0; k < s.count; k++) {
                if ((commonMask & (1 << k)) != 0) {
                    rL += V_LAMBDA * s.lambdaEval[k] * (s.xOtherPrev[k] - s.xOtherCurr[k]);
                }
            }
            float rC = V_C * Math.max(0.0f, s.cPrev - s.c);
            float rG = V_GROUP * s.allegiance.relief();
            r = clamp(rX + rL + rC + rG, -1.0f, 1.0f);
            s.lastReward = r;
            delta = clamp(r - s.rAvg, -1.0f, 1.0f);
            s.lastDelta = delta;
            s.rAvg = clamp((1.0f - ALPHA_R_AVG) * s.rAvg + ALPHA_R_AVG * r, -1.0f, 1.0f);
        }

        // 4. Three-factor learning update for lambda
        // Separated eligibility traces:
        //   eTrace learns ONLY from positive RPE (delta > 0)
        //   harmTrace learns ONLY from negative RPE (delta < 0)
        float decayE = (float) Math.exp(-dtSec / TAU_ELIGIBILITY);
        float posDelta = Math.max(0.0f, delta);
        float negDelta = Math.min(0.0f, delta);
        for (int k = 0; k < s.count; k++) {
            s.eTrace[k] = clamp01(s.eTrace[k] * decayE);
            s.harmTrace[k] = clamp01(s.harmTrace[k] * decayE);
            float traceDelta = frozen
                    ? 0.0f
                    : (ETA * posDelta * s.eTrace[k] + ETA * negDelta * s.harmTrace[k]);
            float dL = (traceDelta + ETA_DIRECT * s.directCredit[k]) * (1.0f - s.unmoved)
                    - GAMMA_LAMBDA * dtSec * (s.lambda[k] - s.baselineLambda[k]);
            s.lambda[k] = clamp(s.lambda[k] + dL, -1.0f, 1.0f);
            s.directCredit[k] = 0.0f;
        }
        s.allegiance.learn(frozen, delta, dtSec);

        // 5. Self-rewrite check
        RewriteEvent rewriteEvent = null;
        if (s.rewriteCooldown <= 0) {
            rewriteEvent = trySelfRewrite(s, dtSec, rng);
        }

        // 6. Snapshot synchronization (strictly after step 5)
        s.syncSnapshots();

        // 7. Abstract intent command selection & archetype classification
        boolean forceSwitch = rewriteEvent != null && !rewriteEvent.crystallized();
        selectIntentCommand(s, hpDeficit, dThreat, forceSwitch);
        s.archetype = classifyArchetype(s).id();

        return rewriteEvent;
    }

    public static float computeCrystallizeProbability(FluctlightState s) {
        float integrity = safeClamp(s.integrity, 0.05f, 1.0f, 0.55f);
        float x = safeClamp(s.x, 0.0f, 1.0f, 0.0f);
        float pain = safeClamp(s.lastEmpathyPain, 0.0f, 1.0f, 0.0f);
        float stigma = safeClamp(s.stigmaLevel, 0.0f, 3.0f, 0.0f);
        float fractures = safeClamp(s.fractureCount, 0.0f, Short.MAX_VALUE, 0.0f);
        float z = K_W * (integrity
                - BETA_X * x
                - BETA_P * pain
                + BETA_S * stigma
                - BETA_F * fractures);
        if (!Float.isFinite(z)) {
            return 0.5f;
        }
        return (float) (1.0 / (1.0 + Math.exp(-z)));
    }

    private static RewriteEvent trySelfRewrite(FluctlightState s, float dtSec, Random rng) {
        float rho = (float) Math.pow(RHO_ACC, dtSec / 0.5f);
        float effectiveDt = 0.5f * (1.0f - rho) / (1.0f - RHO_ACC);

        int worstSlot = -1;
        float maxPain = 0.0f;
        for (int k = 0; k < s.count; k++) {
            if ((s.seenFlags & (1 << k)) != 0 && s.lambda[k] > 0.0f) {
                float p = s.lambda[k] * s.xOtherCurr[k];
                if (p > maxPain) {
                    maxPain = p;
                    worstSlot = k;
                }
            }
        }

        if (worstSlot < 0) {
            s.crisisAcc = clamp(s.crisisAcc * rho, 0.0f, 2.0f * s.rewriteThreshold);
            return null;
        }

        if (s.stigmaLevel > 0) {
            maxPain *= Math.max(0.4f, 1.0f - 0.15f * s.stigmaLevel);
        }

        float pressure = (s.x >= THETA_X && maxPain >= THETA_P)
                ? maxPain * (0.5f + 0.5f * s.x) + 0.35f * s.x
                : 0.0f;

        pressure *= 1.0f - s.unmoved;
        s.crisisAcc = clamp(s.crisisAcc * rho + Math.max(0.0f, pressure - U_BASE) * effectiveDt,
                0.0f, 2.0f * s.rewriteThreshold);

        if (s.crisisAcc < s.rewriteThreshold) {
            return null;
        }

        float oldLambda = s.lambda[worstSlot];
        float pCrystallize = computeCrystallizeProbability(s);
        boolean crystallized = rng.nextFloat() < pCrystallize;
        float newLambda;

        if (crystallized) {
            newLambda = clamp(oldLambda + 0.25f, -1.0f, 1.0f);
            s.lambda[worstSlot] = newLambda;
            s.stigmaLevel = (byte) Math.min(3, s.stigmaLevel + 1);
            s.integrity = clamp(s.integrity + 0.12f, 0.05f, 1.0f);
            s.rewriteThreshold = clamp(s.rewriteThreshold * 1.20f, 0.55f, 2.5f);
            s.rewriteCooldown = CRYSTALLIZE_COOLDOWN_TICKS;
        } else {
            newLambda = clamp(-KAPPA_FLIP * oldLambda - EPS_SPITE, -1.0f, 0.0f);
            s.lambda[worstSlot] = newLambda;
            s.fractureCount = (short) Math.min(Short.MAX_VALUE, s.fractureCount + 1);
            s.integrity = clamp(s.integrity - 0.18f, 0.05f, 1.0f);
            s.rewriteThreshold = clamp(s.rewriteThreshold * 0.90f, 0.55f, 2.5f);
            s.rewriteCooldown = FRACTURE_COOLDOWN_TICKS;
        }

        s.crisisAcc = 0.0f;
        s.rewardFreeze = REWARD_FREEZE_TICKS;
        return new RewriteEvent(
                s.uuidMost[worstSlot],
                s.uuidLeast[worstSlot],
                crystallized,
                oldLambda,
                newLambda,
                s.fractureCount,
                s.stigmaLevel
        );
    }

    /** Urge to turn against someone. A victim at its weakest (x = 1) is worth the full hatred. */
    static float betrayScore(float lambda, float otherDeficit, boolean fractured) {
        return Math.abs(lambda) * (BETRAY_BASE + BETRAY_WEAKNESS * otherDeficit) + (fractured ? 0.15f : 0.0f);
    }

    /** Urge to protect someone, from their lasting pain and from a scream heard moments ago (alarm 0..1). */
    static float protectScore(float lambda, float otherDeficit, float alarm, float integrity) {
        return lambda * Math.max(otherDeficit, ALARM_PAIN * alarm) * (0.6f + 0.6f * integrity) + ALARM_URGE * alarm;
    }

    private static void selectIntentCommand(FluctlightState s, float hpDeficit, float dThreat, boolean forceSwitch) {
        IntentCommand current = s.command();

        boolean hasStrongAlly = false;
        int protectSlot = -1;
        float protectScore = 0.0f;
        int betraySlot = -1;
        float betrayScore = 0.0f;
        int approachSlot = -1;
        float approachScore = 0.0f;
        boolean stirred = false;

        for (int k = 0; k < s.count; k++) {
            if ((s.seenFlags & (1 << k)) == 0) {
                continue;
            }
            float l = s.lambda[k];
            float xj = s.xOtherCurr[k];
            if (l > 0.50f && xj < 0.50f) {
                hasStrongAlly = true;
            }
            float alarm = clamp01(s.alarmLeft[k] / ALARM_FADE_SECONDS);
            if (l > 0.35f && (xj > 0.35f || alarm > 0.0f)) {
                stirred |= alarm > 0.0f;
                float sc = protectScore(l, xj, alarm, s.integrity);
                if (sc > protectScore) {
                    protectScore = sc;
                    protectSlot = k;
                }
            }
            if (l < -0.30f) {
                stirred |= l <= DEEP_HATRED;
                float sc = betrayScore(l, xj, s.fractureCount > 0);
                if (sc > betrayScore) {
                    betrayScore = sc;
                    betraySlot = k;
                }
            }
            if (l > 0.25f) {
                float sc = 0.7f * l * (1.0f - 0.5f * s.x);
                if (sc > approachScore) {
                    approachScore = sc;
                    approachSlot = k;
                }
            }
        }

        boolean emergencyFlee = hpDeficit > 0.80f;
        float fleeScore = ((s.x >= 0.72f && s.stigmaLevel == 0 && !hasStrongAlly) || emergencyFlee)
                ? (1.15f * s.x + 0.35f * dThreat)
                : 0.0f;
        float curiosityScore = (s.c > 0.35f) ? (0.85f * s.c * (1.0f - 0.6f * s.x)) : 0.0f;
        if (stirred) {
            curiosityScore *= DISTRACTION;
            approachScore *= DISTRACTION;
        }
        float vanillaScore = 0.38f;

        IntentCommand best = IntentCommand.VANILLA_DEFAULT;
        float bestScore = vanillaScore + (current == IntentCommand.VANILLA_DEFAULT ? INTENT_HYSTERESIS : 0.0f);
        int bestSlot = -1;

        float fAdj = fleeScore + (current == IntentCommand.FLEE ? INTENT_HYSTERESIS : 0.0f);
        if (fleeScore > 0.0f && fAdj > bestScore) {
            best = IntentCommand.FLEE;
            bestScore = fAdj;
            bestSlot = -1;
        }
        float pAdj = protectScore + (current == IntentCommand.PROTECT_ALLY ? INTENT_HYSTERESIS : 0.0f);
        if (protectSlot >= 0 && pAdj > bestScore) {
            best = IntentCommand.PROTECT_ALLY;
            bestScore = pAdj;
            bestSlot = protectSlot;
        }
        float bAdj = betrayScore + (current == IntentCommand.STALK_AND_BETRAY ? INTENT_HYSTERESIS : 0.0f);
        if (betraySlot >= 0 && bAdj > bestScore) {
            best = IntentCommand.STALK_AND_BETRAY;
            bestScore = bAdj;
            bestSlot = betraySlot;
        }
        float aAdj = approachScore + (current == IntentCommand.SHARE_OR_APPROACH ? INTENT_HYSTERESIS : 0.0f);
        if (approachSlot >= 0 && aAdj > bestScore) {
            best = IntentCommand.SHARE_OR_APPROACH;
            bestScore = aAdj;
            bestSlot = approachSlot;
        }
        float cAdj = curiosityScore + (current == IntentCommand.INVESTIGATE_CURIOSITY ? INTENT_HYSTERESIS : 0.0f);
        if (curiosityScore > 0.0f && cAdj > bestScore) {
            best = IntentCommand.INVESTIGATE_CURIOSITY;
            bestScore = cAdj;
            bestSlot = -1;
        }

        s.intentScore = bestScore;

        // Atomic commit: only update (activeCmd, targetUuidMost, targetUuidLeast, cmdExpiryTick)
        // when a switch is allowed, or when refreshing target within the same active command.
        boolean switched = best != current && (forceSwitch || emergencyFlee || s.cmdDwell >= MIN_CMD_DWELL_TICKS);
        if (switched) {
            s.activeCmd = best.id();
            s.cmdDwell = 0;
            s.cmdExpiryTick = 0L;
            if (bestSlot >= 0) {
                s.targetUuidMost = s.uuidMost[bestSlot];
                s.targetUuidLeast = s.uuidLeast[bestSlot];
            } else {
                s.targetUuidMost = 0L;
                s.targetUuidLeast = 0L;
            }
        } else if (best == current) {
            if (bestSlot >= 0) {
                s.targetUuidMost = s.uuidMost[bestSlot];
                s.targetUuidLeast = s.uuidLeast[bestSlot];
            } else if (current == IntentCommand.VANILLA_DEFAULT
                    || current == IntentCommand.FLEE
                    || current == IntentCommand.INVESTIGATE_CURIOSITY) {
                s.targetUuidMost = 0L;
                s.targetUuidLeast = 0L;
            }
        }
    }

    /**
     * Deterministic, zero-RNG, argmax-consistent dawn reflection for Tier-1 companions.
     * Executes strictly once per day (guarded by currentDay > s.lastEvaluatedDay) and
     * requires at least 2 prior AVERT nights before RELEASE is unlocked.
     */
    public static NightChoiceOutcome evaluateNightChoice(
            FluctlightState s,
            long currentDay,
            float partnerVisibleDeficit,
            String partnerName
    ) {
        if (s == null) {
            return NightChoiceOutcome.HOLD;
        }
        if (currentDay <= s.lastEvaluatedDay) {
            return s.nightChoiceOutcome();
        }

        s.sanitize();
        s.lastEvaluatedDay = currentDay;
        s.totalCompanionDays = (short) Math.min(Short.MAX_VALUE, s.totalCompanionDays + 1);
        int dayInt = (int) Math.max(0L, Math.min(Integer.MAX_VALUE, currentDay));

        // Settle unhealed daytime rescue wounds at dawn
        if (s.unhealedRescueDamage > 0.02f) {
            s.todayBurden = clamp(s.todayBurden + 1.5f * s.unhealedRescueDamage, 0.0f, 2.0f);
            s.recordEpisode(FactType.LEFT_UNHEALED, dayInt, partnerName, true);
        }
        s.unhealedRescueDamage = 0.0f;

        float b = clamp01(s.todayBurden);
        float g = clamp01(s.todayGrace);
        float bNext = clamp01(0.60f * s.rollingBurden + 0.40f * b);
        float gNext = clamp01(0.60f * s.rollingGrace + 0.40f * g);
        s.rollingBurden = bNext;
        s.rollingGrace = gNext;
        s.todayBurden = 0.0f;
        s.todayGrace = 0.0f;

        float h = 0.25f + 0.75f * clamp01(partnerVisibleDeficit);
        float lambdaPlus = Math.max(0.0f, s.partnerLambda());
        float will = clamp01(s.willTrait);

        float scoreHold = -bNext + gNext;
        float scoreAvert = -0.50f * bNext + 0.50f * gNext - 0.375f * lambdaPlus * h - 0.075f - 0.11f * will;
        float scoreRelease = -0.75f * lambdaPlus * h - 0.225f * will;

        boolean canRelease = (!s.bondReleased) && (s.avertNights >= 2);
        NightChoiceOutcome bestAlt;
        float bestAltScore;
        if (canRelease && scoreRelease >= scoreAvert) {
            bestAlt = NightChoiceOutcome.RELEASE;
            bestAltScore = scoreRelease;
        } else {
            bestAlt = NightChoiceOutcome.AVERT;
            bestAltScore = scoreAvert;
        }

        float margin = scoreHold - bestAltScore;
        NightChoiceOutcome outcome;

        if (margin > 0.05f) {
            outcome = NightChoiceOutcome.HOLD;
            s.avertNights = (short) Math.max(0, s.avertNights - 1);
            if ((bNext - gNext) > 0.10f && lambdaPlus >= 0.35f) {
                s.temptedKeptNights = (short) Math.min(Short.MAX_VALUE, s.temptedKeptNights + 1);
                s.willTrait = Math.min(1.0f, s.willTrait + 0.01f);
                s.integrity = clamp(s.willTrait, 0.05f, 1.0f);
                s.recordEpisode(FactType.ENDURED_TEMPTATION, dayInt, partnerName, true);
            }
            int pSlot = s.findSlot(s.partnerUuidMost, s.partnerUuidLeast);
            if (pSlot >= 0) {
                s.baselineLambda[pSlot] = clamp(
                        s.baselineLambda[pSlot] + 0.25f * (s.lambda[pSlot] - s.baselineLambda[pSlot]),
                        -1.0f, 1.0f);
            }
        } else if (margin >= -0.05f) {
            outcome = NightChoiceOutcome.HESITATE;
            s.recordEpisode(FactType.HESITATED_AT_NIGHT, dayInt, partnerName, true);
        } else {
            outcome = bestAlt;
            if (outcome == NightChoiceOutcome.AVERT) {
                s.avertNights = (short) Math.min(Short.MAX_VALUE, s.avertNights + 1);
                s.recordEpisode(FactType.AVERTED_GAZE, dayInt, partnerName, true);
            } else {
                if (s.partnerUuidMost != 0L || s.partnerUuidLeast != 0L) {
                    s.forceSetLambda(s.partnerUuidMost, s.partnerUuidLeast, 0.0f, 0.0f);
                    int pSlot = s.findSlot(s.partnerUuidMost, s.partnerUuidLeast);
                    if (pSlot >= 0) {
                        s.baselineLambda[pSlot] = 0.0f;
                    }
                } else {
                    s.rewardFreeze = REWARD_FREEZE_TICKS;
                }
                s.bondReleased = true;
                if (!s.mementoDelivered) {
                    s.pendingFarewell = true;
                }
                s.recordEpisode(FactType.RELEASED_BOND, dayInt, partnerName, true);
            }
        }

        if (s.nightOutcome != outcome.id()) {
            s.nightOutcome = outcome.id();
            s.syncRevision++;
        }
        return outcome;
    }

    /**
     * Determines whether a Tier-1 companion returns to rescue its partner in crisis.
     * Requires partnerLambda >= 0.35f; if currently AVERT, deterministically hesitates out half the time.
     */
    public static boolean shouldReturnOnPartnerCrisis(
            FluctlightState s,
            long currentDay,
            int entityId
    ) {
        if (s == null) {
            return false;
        }
        if (s.partnerLambda() < 0.35f) {
            return false;
        }
        if (s.nightChoiceOutcome() == NightChoiceOutcome.AVERT) {
            return ((currentDay + entityId) & 1L) == 0L;
        }
        return true;
    }

    public static SoulArchetype classifyArchetype(FluctlightState s) {
        float maxPos = 0.0f;
        float minNeg = 0.0f;
        for (int k = 0; k < s.count; k++) {
            float l = s.lambda[k];
            if (l > maxPos) maxPos = l;
            if (l < minNeg) minNeg = l;
        }

        IntentCommand cmd = s.command();
        if (minNeg < -0.30f && (s.harmedCount > 0 || cmd == IntentCommand.STALK_AND_BETRAY || s.fractureCount > 0)) {
            return SoulArchetype.MALICE;
        }
        if (maxPos > 0.35f && (s.helpedCount > 0 || cmd == IntentCommand.PROTECT_ALLY || s.stigmaLevel > 0)) {
            return SoulArchetype.ALICE;
        }
        if (maxPos > 0.30f && s.helpedCount == 0 && s.x >= 0.45f
                && (cmd == IntentCommand.FLEE || cmd == IntentCommand.VANILLA_DEFAULT)) {
            return SoulArchetype.LATENT_QUINELLA;
        }
        if (Math.max(maxPos, Math.abs(minNeg)) <= 0.25f && s.helpedCount > 0) {
            return SoulArchetype.DUTY;
        }
        return SoulArchetype.QUINELLA;
    }
}
