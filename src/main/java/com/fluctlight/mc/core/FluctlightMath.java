package com.fluctlight.mc.core;

import java.util.Random;

/**
 * Pure-Java real-time mathematical core for Project: Fluctlight.
 * Implements homeostasis, curiosity, empathy coupling λ, one-step-fixed reward,
 * three-factor learning, leaky crisis self-rewriting, intent mapping, and archetype classification.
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
        }

        // 1. Update homeostasis deficit x_i and curiosity c_i
        float threatDecay = (float) Math.pow(0.5, dtSec / THREAT_HALF_LIFE);
        s.threatRaw = clamp(s.threatRaw * threatDecay, 0.0f, 2.0f);
        float dThreat = clamp01(s.threatRaw);
        s.x = computeDeficit(hpDeficit, dThreat, fatigue, s.beaconDeficit);
        s.c = clamp01(s.c * (float) Math.exp(-dtSec / TAU_CURIOSITY) + s.pendingCuriosity);
        s.pendingCuriosity = 0.0f;

        if (lod >= 2) {
            // LOD2: decay eligibility traces only, skip learning & rewrite
            float decayE = (float) Math.exp(-dtSec / TAU_ELIGIBILITY);
            for (int k = 0; k < s.count; k++) {
                s.eTrace[k] *= decayE;
                s.directCredit[k] = 0.0f;
            }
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

        float r;
        if (s.rewardFreeze > 0) {
            r = 0.0f;
        } else {
            float rX = V_X * (s.xPrev - s.x);
            float rL = 0.0f;
            for (int k = 0; k < s.count; k++) {
                if ((commonMask & (1 << k)) != 0) {
                    rL += V_LAMBDA * s.lambdaEval[k] * (s.xOtherPrev[k] - s.xOtherCurr[k]);
                }
            }
            float rC = V_C * Math.max(0.0f, s.cPrev - s.c);
            r = clamp(rX + rL + rC, -1.0f, 1.0f);
        }
        s.lastReward = r;

        // 3. RPE modulation signal delta_i
        float delta = clamp(r - s.rAvg, -1.0f, 1.0f);
        s.lastDelta = delta;
        s.rAvg = clamp((1.0f - ALPHA_R_AVG) * s.rAvg + ALPHA_R_AVG * r, -1.0f, 1.0f);

        // 4. Three-factor learning update for lambda
        float decayE = (float) Math.exp(-dtSec / TAU_ELIGIBILITY);
        for (int k = 0; k < s.count; k++) {
            s.eTrace[k] = clamp01(s.eTrace[k] * decayE);
            float dL = ETA * delta * s.eTrace[k]
                    + ETA_DIRECT * s.directCredit[k]
                    - GAMMA_LAMBDA * dtSec * (s.lambda[k] - s.baselineLambda[k]);
            s.lambda[k] = clamp(s.lambda[k] + dL, -1.0f, 1.0f);
            s.directCredit[k] = 0.0f;
        }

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
            s.crisisAcc = clamp(s.crisisAcc * RHO_ACC, 0.0f, 2.0f * s.rewriteThreshold);
            return null;
        }

        if (s.stigmaLevel > 0) {
            maxPain *= Math.max(0.4f, 1.0f - 0.15f * s.stigmaLevel);
        }

        float pressure = (s.x >= THETA_X && maxPain >= THETA_P)
                ? maxPain * (0.5f + 0.5f * s.x) + 0.35f * s.x
                : 0.0f;

        s.crisisAcc = clamp(s.crisisAcc * RHO_ACC + Math.max(0.0f, pressure - U_BASE) * dtSec,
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

    private static void selectIntentCommand(FluctlightState s, float hpDeficit, float dThreat, boolean forceSwitch) {
        IntentCommand current = s.command();

        boolean hasStrongAlly = false;
        int protectSlot = -1;
        float protectScore = 0.0f;
        int betraySlot = -1;
        float betrayScore = 0.0f;
        int approachSlot = -1;
        float approachScore = 0.0f;

        for (int k = 0; k < s.count; k++) {
            if ((s.seenFlags & (1 << k)) == 0) {
                continue;
            }
            float l = s.lambda[k];
            float xj = s.xOtherCurr[k];
            if (l > 0.50f && xj < 0.50f) {
                hasStrongAlly = true;
            }
            if (l > 0.35f && xj > 0.35f) {
                float sc = (l * xj) * (0.6f + 0.6f * s.integrity);
                if (sc > protectScore) {
                    protectScore = sc;
                    protectSlot = k;
                }
            }
            if (l < -0.30f) {
                float sc = Math.abs(l) * (0.5f + 0.5f * xj) + (s.fractureCount > 0 ? 0.15f : 0.0f);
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

        if (best != current && (forceSwitch || emergencyFlee || s.cmdDwell >= MIN_CMD_DWELL_TICKS)) {
            s.activeCmd = best.id();
            s.cmdDwell = 0;
        }
        if (bestSlot >= 0) {
            s.targetUuidMost = s.uuidMost[bestSlot];
            s.targetUuidLeast = s.uuidLeast[bestSlot];
        } else if (s.command() == IntentCommand.VANILLA_DEFAULT || s.command() == IntentCommand.FLEE) {
            s.targetUuidMost = 0L;
            s.targetUuidLeast = 0L;
        }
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
