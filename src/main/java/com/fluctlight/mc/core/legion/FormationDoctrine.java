package com.fluctlight.mc.core.legion;

/**
 * What a squad on foot has been drilled for: how close it stands, how far anyone may leave the line, and when it sets
 * its halberds. Numbers only; {@link FormationLayout} and {@link RingLayout} turn them into places, and who stands there
 * is found out elsewhere.
 */
public enum FormationDoctrine {
    /** Shoulder to shoulder, points between the shields, and nobody runs after a horse. What every squad begins with. */
    ANTI_CAVALRY(new Profile(1.0, 1.2, 2.4, 5.0, 0.8, VolleyDrill.CYCLE, 14.0, 0.0, 0.0), false),
    /**
     * Reserved: against one enemy who is worth a whole squad. Loose, so that no single blow takes three of them, the
     * wings drawn forward around the one in the middle, the shooters far back and giving ground. No squad takes it up
     * by itself, and nothing decides yet who such an enemy is.
     */
    ANTI_CHAMPION(new Profile(2.2, 2.4, 6.0, 7.0, 1.6, 110L, 10.0, 3.5, 9.0), true),
    /** Room for everyone's own weapon, against infantry that is no better ordered. */
    OPEN_LINE(new Profile(1.7, 1.5, 3.0, 6.5, 2.5, VolleyDrill.CYCLE, 12.0, 0.0, 0.0), false),
    /** Many against few who ride around them: a circle that looks everywhere, see {@link RingLayout}. Nobody leaves it for long. */
    RING_FORMATION(new Profile(1.0, 0.8, 2.0, 4.0, 0.6, VolleyDrill.CYCLE, 14.0, 0.0, 0.0), false),
    /**
     * Few against many: the shields stand together and take the blows, and everyone else goes for the one enemy who has
     * strayed, see {@link FocusChoice}. The great blades and the points may go far for that.
     */
    DEFEAT_IN_DETAIL(new Profile(1.0, 1.2, 2.4, 12.0, 0.8, VolleyDrill.CYCLE, 14.0, 0.0, 0.0), false);

    /** What a squad is drilled for unless somebody says otherwise. */
    public static final FormationDoctrine DEFAULT = ANTI_CAVALRY;

    private final Profile profile;
    private final boolean reserved;

    FormationDoctrine(Profile profile, boolean reserved) {
        this.profile = profile;
        this.reserved = reserved;
    }

    /** What the black legions do about these numbers. Too few shields for a ring stay a line. */
    public static FormationDoctrine against(ForceBalance balance, int shields) {
        return switch (balance) {
            case EVEN -> ANTI_CAVALRY;
            case ADVANTAGE -> shields >= RingLayout.LEAST_SHIELDS ? RING_FORMATION : ANTI_CAVALRY;
            case DISADVANTAGE -> DEFEAT_IN_DETAIL;
        };
    }

    public Profile profile() {
        return profile;
    }

    /** Written down for later: nothing in the game chooses it. */
    public boolean isReserved() {
        return reserved;
    }

    /**
     * All distances in blocks, all times in ticks.
     *
     * @param frontSpacing         from shield to shield
     * @param halberdRowOffset     how far behind the shields the halberds stand
     * @param shooterRowOffset     how far behind the shields the shooters stand
     * @param reserveLeashRadius   how far a great blade may step away from its place to strike
     * @param frontPursuitLeash    how far a shield may step away from its place to strike
     * @param volleyCadenceTicks   from the first knock of one volley to the first knock of the next
     * @param braceTriggerDistance how near a charging horse is when the whole hedge goes down
     * @param flankAdvance         how far the ends of the line are drawn forward around the enemy; 0 is a straight line.
     *                             Only the reserved doctrine has any, and no line reads it yet
     * @param kitingDistance       how near an enemy may come before the shooters give ground; 0 if they stand.
     *                             Only the reserved doctrine has any, and no line reads it yet
     */
    public record Profile(double frontSpacing, double halberdRowOffset, double shooterRowOffset, double reserveLeashRadius,
                          double frontPursuitLeash, long volleyCadenceTicks, double braceTriggerDistance,
                          double flankAdvance, double kitingDistance) {
        /** Two men in armor do not fit into less. */
        public static final double NARROWEST = 0.8;

        public Profile {
            require(frontSpacing >= NARROWEST, "frontSpacing", frontSpacing);
            require(halberdRowOffset > 0.0, "halberdRowOffset", halberdRowOffset);
            require(shooterRowOffset > halberdRowOffset, "shooterRowOffset", shooterRowOffset);
            require(frontPursuitLeash >= 0.0, "frontPursuitLeash", frontPursuitLeash);
            require(reserveLeashRadius >= frontPursuitLeash, "reserveLeashRadius", reserveLeashRadius);
            require(volleyCadenceTicks > VolleyDrill.CLOSES_AT, "volleyCadenceTicks", volleyCadenceTicks);
            require(braceTriggerDistance > 0.0, "braceTriggerDistance", braceTriggerDistance);
            require(flankAdvance >= 0.0, "flankAdvance", flankAdvance);
            require(kitingDistance >= 0.0, "kitingDistance", kitingDistance);
        }

        private static void require(boolean holds, String what, double value) {
            if (!holds || Double.isInfinite(value)) {
                throw new IllegalArgumentException(what + " cannot be " + value);
            }
        }

        /** Whether the shields may knock for another volley, so long after the first knock of the last one. */
        public boolean isVolleyDue(long drillAge) {
            return drillAge < 0L || drillAge >= volleyCadenceTicks;
        }

        /** Whether a horse at this distance is reason enough to set the halberds. */
        public boolean bracesAt(double distance) {
            return distance <= braceTriggerDistance;
        }

        /**
         * How far someone steps out of its place toward an enemy.
         *
         * @param distance from its place to the enemy
         * @param reach    how near it has to be to strike
         * @param leash    {@link #frontPursuitLeash} or {@link #reserveLeashRadius}
         * @return 0 if it can stay where it is, NaN if the enemy is out of its reach for as long as it keeps to the leash
         */
        public static double stepOut(double distance, double reach, double leash) {
            double step = Math.max(0.0, distance - reach);
            return step <= leash ? step : Double.NaN;
        }
    }
}
