package com.fluctlight.mc.core.mind;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;

/**
 * Where to stand in a fight. Pure geometry on the ground plane; deterministic, without allocations.
 *
 * Sides are named as seen from above around the opponent: +1 is the direction in which atan2(z, x) grows,
 * -1 the other one. The same side keeps its name while the body walks around, so "that way was blocked" stays
 * meaningful.
 */
public final class TacticalMind {
    /** Affection from which someone is not to be hit by a stray arrow. */
    public static final float SPARED_LAMBDA = 0.25f;
    /** Affection from which someone counts as a comrade in the same fight. */
    public static final float COMRADE_LAMBDA = 0.15f;
    /** Trust from which a frightened animal runs to someone. */
    public static final float PROTECTOR_LAMBDA = 0.35f;
    private static final float TIMID_BOLDNESS = 0.50f;

    private static final int DIRECTIONS = 12;
    /** Being this far around from the comrades is as good as it gets. */
    private static final double WIDE_ENOUGH = Math.toRadians(150.0);
    private static final double WALK_COST = 0.25;
    /** The way around someone is walked in legs of at most this angle, so it does not cut through them. */
    private static final double MAX_LEG = Math.toRadians(75.0);
    private static final double ON_STATION = Math.toRadians(35.0);

    private TacticalMind() {
    }

    public static double angleTo(double fromX, double fromZ, double x, double z) {
        return Math.atan2(z - fromZ, x - fromX);
    }

    public static double wrap(double angle) {
        double a = angle % (Math.PI * 2.0);
        return a > Math.PI ? a - Math.PI * 2.0 : (a <= -Math.PI ? a + Math.PI * 2.0 : a);
    }

    /**
     * The direction from which to join a fight: as far around from every comrade already in it as possible, but
     * not further to walk than needed.
     *
     * @param comrades directions (seen from the foe) from which others already attack
     * @return the direction, seen from the foe; the own one if there is no comrade
     */
    public static double pincerAngle(double own, double[] comrades, int count) {
        if (count <= 0) {
            return own;
        }
        double best = own;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < DIRECTIONS; i++) {
            double candidate = wrap(own + i * Math.PI * 2.0 / DIRECTIONS);
            double nearest = Math.PI;
            for (int k = 0; k < count; k++) {
                nearest = Math.min(nearest, Math.abs(wrap(candidate - comrades[k])));
            }
            double score = Math.min(nearest, WIDE_ENOUGH) - WALK_COST * Math.abs(wrap(candidate - own));
            if (score > bestScore + 1e-9) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    public static boolean onStation(double own, double wanted) {
        return Math.abs(wrap(wanted - own)) <= ON_STATION;
    }

    /** The natural way around: the shorter one. Someone exactly opposite is reached by {@code undecided}. */
    public static int shorterSide(double own, double wanted, int undecided) {
        double turn = wrap(wanted - own);
        return Math.abs(turn) > Math.PI - 0.05 || Math.abs(turn) < 1e-6 ? undecided : (turn > 0.0 ? 1 : -1);
    }

    /** The next leg on the way around (foeX, foeZ) to the wanted direction by the given side. */
    public static Waypoint around(double foeX, double foeZ, double own, double wanted, int side, double radius, Waypoint out) {
        double turn = wrap(wanted - own);
        if (side > 0 && turn < 0.0) {
            turn += Math.PI * 2.0;
        } else if (side < 0 && turn > 0.0) {
            turn -= Math.PI * 2.0;
        }
        double leg = own + Math.max(-MAX_LEG, Math.min(MAX_LEG, turn));
        return out.set(foeX + Math.cos(leg) * radius, foeZ + Math.sin(leg) * radius, side);
    }

    /** A step across the line to the foe. */
    public static Waypoint sidestep(double x, double z, double foeX, double foeZ, int side, double length, Waypoint out) {
        double ux = x - foeX;
        double uz = z - foeZ;
        double len = Math.sqrt(ux * ux + uz * uz);
        if (len < 1e-3) {
            ux = 1.0;
            uz = 0.0;
            len = 1.0;
        }
        return out.set(x - uz / len * side * length, z + ux / len * side * length, side);
    }

    /** How long a grudge only watches from a distance before it comes over. Deep hatred does not wait. */
    public static int stalkPatienceTicks(float boldness, float lambda) {
        return lambda <= FluctlightMath.DEEP_HATRED ? 0 : 60 + Math.round(80.0f * (1.0f - FluctlightMath.clamp01(boldness)));
    }

    // ---- Running to someone strong --------------------------------------------------------------------

    public static boolean seeksProtection(FluctlightState self) {
        return self.boldness < TIMID_BOLDNESS && !self.bondReleased;
    }

    /**
     * How much someone is worth running to; 0 if not at all. Between equally strong ones the nearer and more
     * trusted one wins.
     *
     * @param strength 0 (a hen) to 1 (an iron golem)
     */
    public static float protectorScore(float lambda, float strength, float hp, double distance) {
        if (lambda <= PROTECTOR_LAMBDA || strength <= 0.0f || hp <= 0.25f) {
            return 0.0f;
        }
        return lambda * (0.25f + 0.75f * FluctlightMath.clamp01(strength)) * hp * (float) (1.0 / (1.0 + distance / 16.0));
    }

    /** Whether the way to a protector does not lead into the arms of the threat. */
    public static boolean isWayOpen(double x, double z, double protectorX, double protectorZ, double threatX, double threatZ) {
        double px = protectorX - x;
        double pz = protectorZ - z;
        double tx = threatX - x;
        double tz = threatZ - z;
        double p = Math.sqrt(px * px + pz * pz);
        double t = Math.sqrt(tx * tx + tz * tz);
        if (p < 1e-3 || t < 1e-3 || t >= p) {
            return true;
        }
        return (px * tx + pz * tz) / (p * t) < 0.7;
    }

    /** The place behind someone, seen from the threat. */
    public static Waypoint behind(double ofX, double ofZ, double threatX, double threatZ, double distance, Waypoint out) {
        double dx = ofX - threatX;
        double dz = ofZ - threatZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        double ux = len > 1e-3 ? dx / len : 1.0;
        double uz = len > 1e-3 ? dz / len : 0.0;
        return out.set(ofX + ux * distance, ofZ + uz * distance, 0);
    }
}
