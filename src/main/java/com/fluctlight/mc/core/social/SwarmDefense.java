package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.ReactionDelay;
import com.fluctlight.mc.core.mind.TacticalMind;

/**
 * Those who defend what is theirs together: a hive, whose anger runs from one to the next; a monument, whose guardians
 * take an intruder between them; and the one below, whom nobody wants to be near.
 */
public final class SwarmDefense {
    /** As far as the anger of one bee reaches. */
    public static final double HIVE = 14.0;
    public static final int FIRST_RISE = 3;
    public static final int LAST_RISE = 6;

    /** How far from an intruder guardians take their places: well within reach of their eyes, out of reach of a sword. */
    public static final double CROSSFIRE = 7.5;
    /** What a guardian feels for its elder before anything has happened between them. */
    public static final float FEALTY = 0.45f;
    private static final double ABOVE = 1.6;
    private static final long VOLLEY = 14L;
    private static final float STEADFAST = 0.62f;

    /** As far as the dread of a warden reaches. */
    public static final double DREAD = 20.0;
    private static final float DAUNTLESS = 0.80f;

    private SwarmDefense() {
    }

    // ---- The hive -------------------------------------------------------------------------------------

    /** How long until the anger of one that was hurt over there reaches this one. */
    public static int riseDelay(long seed, long occasion, double distance) {
        double far = Math.max(0.0, Math.min(1.0, distance / HIVE));
        int own = ReactionDelay.ticks(seed, occasion, 1.0f) > SchoolTactics.SLOW ? 1 : 0;
        return FIRST_RISE + (int) Math.round(far * (LAST_RISE - FIRST_RISE - 1)) + own;
    }

    /**
     * Whether it goes for the one who hurt a sister. Nobody else is ever a reason, and one it holds dear is not either.
     *
     * @param lambda what the one who did it means to it
     * @param spent  has no sting any more
     */
    public static boolean rises(float lambda, boolean spent) {
        return !spent && lambda <= TacticalMind.SPARED_LAMBDA;
    }

    // ---- The garrison ---------------------------------------------------------------------------------

    /**
     * The place of one of the garrison around an intruder: on its own side, every other one from above.
     *
     * @param bearing its side, as seen from the intruder
     * @param reach   how much of the distance there is room for, 1 all of it
     */
    public static SchoolTactics.Vec crossfire(double x, double y, double z, double bearing, int place, double reach, SchoolTactics.Vec out) {
        double r = CROSSFIRE * reach;
        return out.set(x + Math.cos(bearing) * r, y + ((place & 1) == 1 ? ABOVE : 0.0), z + Math.sin(bearing) * r);
    }

    /** They do not all open their eyes at once: how long the one with this place waits. */
    public static long volley(int place) {
        return place * VOLLEY;
    }

    /**
     * What becomes of one that saw its commander die. The strong-willed will not let that stand; the others lose their
     * heads for a while.
     */
    public static MoraleStance onCommanderLost(FluctlightState s) {
        float backbone = 0.70f * s.willTrait + 0.20f * s.boldness + 0.15f * Math.max(0.0f, s.allegiance.lostLambda) - 0.15f * s.x;
        return backbone >= STEADFAST ? MoraleStance.AVENGING : MoraleStance.ROUTED;
    }

    // ---- The one below --------------------------------------------------------------------------------

    /**
     * How much it frightens to be this close to a warden, as a level of threat and not as something that adds up.
     * The timid feel it to the edge, and nobody feels nothing.
     */
    public static float dread(double distance, float boldness) {
        if (distance >= DREAD) {
            return 0.0f;
        }
        float near = (float) (1.0 - distance / DREAD);
        return FluctlightMath.clamp((0.35f + 0.65f * near) * (1.25f - boldness), 0.0f, 1.0f);
    }

    /**
     * Whether it makes room.
     *
     * @param fighting has someone to fight, which only the timid leave for this
     */
    public static boolean makesRoom(float dread, float boldness, boolean fighting) {
        return dread > 0.0f && boldness < (fighting ? 0.35f : DAUNTLESS);
    }
}
