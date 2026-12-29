package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;

import java.util.Random;

/**
 * What a witnessed death does to someone, and whether they stand or run.
 *
 * Fear passes, a broken bond does not, so the two are kept apart. {@link Allegiance#resolve} goes up and down with
 * the moment; {@link Allegiance#groupCrisis} rewrites the bond itself once it overflows. No branch asks what kind
 * of commander died: that follows from the relationship each witness had with them.
 */
public final class Morale {
    /** Everything a member can tell about the moment by itself. */
    public static final class Scene {
        /** 0 the group looks fine, 1 it is lost. */
        public float groupDeficit;
        /** Share of the company in sight that is running. */
        public float fleeingShare;
        /** The living commander is near enough to be heard. */
        public boolean commanderNear;
        public float commanderLambda;
        /** At the rallying place: out of the reach of others' panic. */
        public boolean atRally;

        public void clear() {
            groupDeficit = 0.0f;
            fleeingShare = 0.0f;
            commanderNear = false;
            commanderLambda = 0.0f;
            atRally = false;
        }
    }

    public enum Change { NONE, ROUTED, RALLIED, SWORE, DESERTED, SETTLED }

    public static final float ROUT_BELOW = 0.0f;
    public static final float RETURN_ABOVE = 0.12f;
    /** What it is worth to stand among one's own again, away from the fight. */
    private static final float RALLY = 0.20f;
    private static final float STEADY = 0.05f;
    private static final float PANIC = 0.30f;
    private static final float GRIEF_FLOOR = 0.40f;
    /** Losing someone who does not lead weighs less. */
    private static final float COMRADE_SHARE = 0.40f;
    private static final float CRISIS_LEAK = 0.25f;

    private Morale() {
    }

    /**
     * Someone died before the eyes of this one. Only call this for a death it really saw.
     */
    public static void witnessDeath(FluctlightState s, long most, long least) {
        Allegiance a = s.allegiance;
        boolean commander = a.isCommander(most, least) && !a.commanderLost;
        float lambda = s.getLambda(most, least);
        float weight = commander ? 1.0f : COMRADE_SHARE;
        float sorrow = FluctlightMath.clamp01(GRIEF_FLOOR + lambda) * weight;
        a.grief = FluctlightMath.clamp01(a.grief + sorrow);
        // Death frightens whether or not the dead was dear
        s.threatRaw = FluctlightMath.clamp(s.threatRaw + 0.35f * weight, 0.0f, 2.0f);
        a.losses += 1.0f;
        if (commander) {
            a.commanderLost = true;
            a.lostLambda = lambda;
            a.groupCrisis += 1.2f * Math.max(0.0f, lambda) * sorrow;
        }
    }

    /** How badly off the group looks, from the state of the company and from those it saw fall. */
    public static float groupDeficit(float meanDeficit, float losses, int company) {
        float share = losses / (losses + company + 1.0f);
        return FluctlightMath.clamp01(meanDeficit + 0.60f * share);
    }

    public static float resolve(FluctlightState s, Scene scene) {
        Allegiance a = s.allegiance;
        float r = 0.30f * s.boldness + 0.25f * s.willTrait + 0.35f * Math.max(0.0f, a.groupLambda)
                - 0.45f * s.x - 0.35f * scene.groupDeficit - 0.65f * a.grief;
        if (scene.commanderNear) {
            r += 0.25f * Math.max(0.0f, scene.commanderLambda);
        }
        return scene.atRally ? r + RALLY : r - PANIC * FluctlightMath.clamp01(scene.fleeingShare);
    }

    /** What the group's fate does to the bond, per second. Held together by fear alone, it wears out sooner. */
    static float pressure(FluctlightState s, Scene scene) {
        Allegiance a = s.allegiance;
        float devotion = a.commanderLost ? Math.max(0.0f, a.lostLambda) * a.grief : 0.0f;
        // Someone new in front does not undo at once what the last one left behind
        float leader = a.commanderLost ? a.lostLambda : Math.min(a.lostLambda, scene.commanderLambda);
        float dread = Math.max(0.0f, -leader) * scene.groupDeficit;
        return Math.max(0.0f, devotion + dread
                + 0.60f * Math.max(0.0f, scene.groupDeficit - 0.40f)
                + 0.50f * Math.max(0.0f, s.x - 0.50f) - 0.25f);
    }

    public static float crisisThreshold(FluctlightState s) {
        return 0.55f + 0.90f * s.willTrait;
    }

    /** Chance that an overflowing crisis hardens the bond instead of breaking it. */
    public static float oathProbability(FluctlightState s, Scene scene) {
        Allegiance a = s.allegiance;
        float devotion = Math.max(a.commanderLost ? Math.max(0.0f, a.lostLambda) * a.grief : 0.0f,
                0.5f * Math.max(0.0f, a.groupLambda));
        float z = FluctlightMath.K_W * (s.integrity + 0.45f * devotion - 0.45f * s.x - 0.35f * scene.groupDeficit
                + 0.12f * s.stigmaLevel - 0.10f * s.fractureCount - 0.15f);
        return (float) (1.0 / (1.0 + Math.exp(-z)));
    }

    /**
     * One step of a member's morale, right after its core step.
     */
    public static Change step(FluctlightState s, Scene scene, float dtSec, Random rng) {
        Allegiance a = s.allegiance;
        if (!a.belongs() || dtSec <= 0.0f) {
            return Change.NONE;
        }
        a.resolve = resolve(s, scene);
        float leak = (float) Math.exp(-CRISIS_LEAK * dtSec);
        a.groupCrisis = FluctlightMath.clamp(a.groupCrisis * leak + pressure(s, scene) * dtSec, 0.0f, 3.0f);
        if (a.stance == MoraleStance.AVENGING) {
            if (a.grief > 0.12f) {
                return Change.NONE;
            }
            a.stance = MoraleStance.HOLDING;
            return Change.SETTLED;
        }
        if (a.groupCrisis >= crisisThreshold(s)) {
            return rewrite(s, scene, rng);
        }
        if (a.stance == MoraleStance.HOLDING && a.resolve < ROUT_BELOW) {
            a.stance = MoraleStance.ROUTED;
            return Change.ROUTED;
        }
        // The rallying place itself must not be what holds them up: they are about to leave it, and the panic of
        // the others will reach them again
        float steady = scene.atRally ? RALLY + STEADY + PANIC * FluctlightMath.clamp01(scene.fleeingShare) : RETURN_ABOVE;
        if (a.stance == MoraleStance.ROUTED && a.resolve > steady) {
            a.stance = MoraleStance.HOLDING;
            return Change.RALLIED;
        }
        return Change.NONE;
    }

    private static Change rewrite(FluctlightState s, Scene scene, Random rng) {
        Allegiance a = s.allegiance;
        boolean swore = rng.nextFloat() < oathProbability(s, scene);
        a.groupCrisis = 0.0f;
        if (swore) {
            s.forceSetGroupLambda(a.groupLambda + 0.25f);
            s.stigmaLevel = (byte) Math.min(3, s.stigmaLevel + 1);
            s.integrity = FluctlightMath.clamp(s.integrity + 0.12f, 0.05f, 1.0f);
            boolean mourning = a.commanderLost && a.lostLambda * a.grief > 0.12f;
            a.stance = mourning ? MoraleStance.AVENGING : MoraleStance.HOLDING;
            return Change.SWORE;
        }
        s.forceSetGroupLambda(-FluctlightMath.KAPPA_FLIP * Math.max(0.0f, a.groupLambda) - FluctlightMath.EPS_SPITE);
        s.fractureCount = (short) Math.min(Short.MAX_VALUE, s.fractureCount + 1);
        s.integrity = FluctlightMath.clamp(s.integrity - 0.18f, 0.05f, 1.0f);
        a.stance = MoraleStance.DESERTED;
        return Change.DESERTED;
    }

    /**
     * What followers bring along toward the one who led them before anyone met them: a warm commander is loved, a
     * hard one feared, most are neither.
     */
    public static float regardFor(float commanderWarmth, float commanderBoldness) {
        float regard = 0.20f + 1.20f * (commanderWarmth - 0.30f)
                - 0.80f * Math.max(0.0f, commanderBoldness - 0.70f) * (1.0f - commanderWarmth);
        return FluctlightMath.clamp(regard, -0.45f, 0.75f);
    }
}
