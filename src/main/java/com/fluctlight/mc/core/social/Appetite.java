package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;

/** The hunger of a hunter. Nothing else makes a wild animal kill. */
public final class Appetite {
    public static final float HUNTS_ABOVE = 0.45f;
    /** From a full stomach to hungry in about half a day. */
    public static final float PER_SECOND = 0.00075f;
    /** Hunger weighs on the mind like tiredness, but never more than this. */
    private static final float STRAIN = 0.30f;

    private Appetite() {
    }

    public static void pass(FluctlightState s, float dtSec) {
        s.hunger = FluctlightMath.clamp01(s.hunger + PER_SECOND * Math.max(0.0f, dtSec));
    }

    public static boolean isHungry(FluctlightState s) {
        return s.hunger > HUNTS_ABOVE;
    }

    public static void eat(FluctlightState s) {
        s.hunger = 0.0f;
    }

    public static float strain(FluctlightState s) {
        return STRAIN * Math.max(0.0f, s.hunger - HUNTS_ABOVE) / (1.0f - HUNTS_ABOVE);
    }
}
