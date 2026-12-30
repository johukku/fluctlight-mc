package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.mind.ReactionDelay;
import com.fluctlight.mc.core.mind.TacticalMind;

/**
 * How many who swim or fly move as one: each looks at its neighbors a moment later than the next one does, so that a
 * turn runs through a school like a wave, and so does a fright. In three dimensions, and only directions: what the
 * body makes of them is its own business.
 */
public final class SchoolTactics {
    /** The quickest and the slowest start of a fright, in ticks. */
    public static final int FIRST_START = 3;
    public static final int LAST_START = 8;
    /** Two of a school do not come closer than this. */
    public static final double ELBOW_ROOM = 1.1;
    /** Up to here it is good company; from here on it wants to get back. */
    public static final double STRAYED = 5.0;
    /** Whoever takes longer than this many ticks to react is one behind. */
    static final int SLOW = 4;
    private static final double SEPARATION = 1.4;
    private static final double ALIGNMENT = 1.0;
    private static final double COHESION = 0.6;
    /** How far to the side of straight away someone may dart. */
    private static final double FAN = Math.toRadians(55.0);
    private static final double STEEPEST = 0.45;
    private static final double GOLDEN = 0.6180339887498949;
    private static final double AHEAD = Math.toRadians(50.0);
    private static final double CUTS = 0.45;
    private static final double[] ASIDE = {0.0, 0.7, -0.7, 1.4, -1.4, 2.2, -2.2, Math.PI};

    /** A direction, or a place. */
    public static final class Vec {
        public double x;
        public double y;
        public double z;

        public Vec set(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        public double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        /** To length 1; one without a direction stays where it is. */
        Vec normalize() {
            double len = length();
            return len < 1e-6 ? set(0.0, 0.0, 0.0) : set(x / len, y / len, z / len);
        }
    }

    /** What one of a school sees of its neighbors in one look. */
    public static final class Flock {
        private double x;
        private double y;
        private double z;
        private double sumX;
        private double sumY;
        private double sumZ;
        private double wayX;
        private double wayY;
        private double wayZ;
        private double offX;
        private double offY;
        private double offZ;
        private int count;

        public void begin(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            sumX = sumY = sumZ = 0.0;
            wayX = wayY = wayZ = 0.0;
            offX = offY = offZ = 0.0;
            count = 0;
        }

        /** One neighbor: where it is and where it is going. */
        public void add(double ox, double oy, double oz, double vx, double vy, double vz) {
            count++;
            sumX += ox;
            sumY += oy;
            sumZ += oz;
            wayX += vx;
            wayY += vy;
            wayZ += vz;
            double dx = x - ox;
            double dy = y - oy;
            double dz = z - oz;
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d < ELBOW_ROOM && d > 1e-6) {
                double push = (ELBOW_ROOM - d) / ELBOW_ROOM / d;
                offX += dx * push;
                offY += dy * push;
                offZ += dz * push;
            }
        }

        public int count() {
            return count;
        }

        /**
         * Where it turns: along with the others, not too close to any of them, and back to them if it has strayed.
         *
         * @param huddle how much more than usual it wants to be among them, 1 as usual
         * @return length 0 if it has no reason to turn, 1 at most
         */
        public Vec steer(double huddle, Vec out) {
            if (count == 0) {
                return out.set(0.0, 0.0, 0.0);
            }
            double toX = sumX / count - x;
            double toY = sumY / count - y;
            double toZ = sumZ / count - z;
            double far = Math.sqrt(toX * toX + toY * toY + toZ * toZ);
            double pull = far < ELBOW_ROOM ? 0.0 : COHESION * huddle * Math.min(1.0, far / STRAYED) / far;
            double pace = Math.sqrt(wayX * wayX + wayY * wayY + wayZ * wayZ);
            double along = pace < 0.01 * count ? 0.0 : ALIGNMENT / pace;
            out.set(toX * pull + wayX * along + offX * SEPARATION,
                    toY * pull + wayY * along + offY * SEPARATION,
                    toZ * pull + wayZ * along + offZ * SEPARATION);
            double len = out.length();
            return len > 1.0 ? out.normalize() : out;
        }
    }

    private SchoolTactics() {
    }

    /** How long this one takes to follow a turn of its neighbors, for life. */
    public static int lag(long seed) {
        return FIRST_START + (int) Math.floorMod(seed ^ seed >>> 17, (long) (LAST_START - FIRST_START + 1));
    }

    /**
     * How long until a fright that began over there reaches this one. Those next to it start first.
     *
     * @param radius how far it reaches at all
     */
    public static int startDelay(long seed, long occasion, double distance, double radius) {
        double far = Math.max(0.0, Math.min(1.0, distance / radius));
        int own = ReactionDelay.ticks(seed, occasion, 1.0f) > SLOW ? 1 : 0; // the distance decides, and this blurs it
        return FIRST_START + (int) Math.round(far * (LAST_START - FIRST_START - 1)) + own;
    }

    /** Off, away from there, and each to a side of its own. Length 1. */
    public static Vec scatter(double x, double y, double z, double fromX, double fromY, double fromZ, long seed, long occasion, Vec out) {
        double dx = x - fromX;
        double dz = z - fromZ;
        double level = Math.sqrt(dx * dx + dz * dz);
        double angle = level < 1e-3 ? spread(seed, occasion) * Math.PI : Math.atan2(dz, dx) + spread(seed, occasion) * FAN;
        double rise = Math.max(-STEEPEST, Math.min(STEEPEST, (y - fromY) / Math.max(1.0, level) * 0.5 + spread(seed, occasion + 1L) * 0.3));
        return out.set(Math.cos(angle), rise, Math.sin(angle)).normalize();
    }

    /** Between -1 and 1, the same for the same one on the same occasion. */
    private static double spread(long seed, long occasion) {
        double v = ((seed ^ seed >>> 32) & 0xFFFFFL) * GOLDEN + (occasion & 0xFFFFL) * 0.7548776662466927;
        return (v - Math.floor(v)) * 2.0 - 1.0;
    }

    /** The n-th way to try when the one before is blocked, as an angle to the side of where it wanted to go. */
    public static double aside(int n) {
        return ASIDE[n];
    }

    public static int waysAside() {
        return ASIDE.length;
    }

    /** The direction, turned around the vertical. */
    public static Vec turned(Vec way, double angle, Vec out) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return out.set(way.x * cos - way.z * sin, way.y, way.x * sin + way.z * cos);
    }

    // ---- The pack in the night sky --------------------------------------------------------------------

    /**
     * Where one that circles above its victim flies next: on around the ring, all of them the same way. One that lags
     * behind its place cuts the corner, and one that is ahead of it swings out, until they come from every side.
     *
     * @param own  its side now, as seen from the victim
     * @param slot the side that is its own
     * @return x and z from the victim; y is not touched
     */
    public static Vec circle(double own, double slot, double radius, Vec out) {
        double behind = Math.max(-1.0, Math.min(1.0, TacticalMind.wrap(slot - own)));
        double angle = own + AHEAD;
        double r = radius * (1.0 - CUTS * behind);
        return out.set(Math.cos(angle) * r, out.y, Math.sin(angle) * r);
    }

    /**
     * When this one may dive so that no two of them come at once: at the time it had in mind, or as soon after it as
     * there is a gap.
     *
     * @param taken  when the others dive or last dived
     * @param count  how many of those there are
     * @param apart  at least this long between two dives
     */
    public static long takeTurn(long planned, long[] taken, int count, long apart) {
        long at = planned;
        boolean clash = true;
        while (clash) {
            clash = false;
            for (int i = 0; i < count; i++) {
                if (Math.abs(at - taken[i]) < apart) {
                    at = taken[i] + apart;
                    clash = true;
                }
            }
        }
        return at;
    }
}
