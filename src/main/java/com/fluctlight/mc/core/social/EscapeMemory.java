package com.fluctlight.mc.core.social;

/**
 * The ways out that really saved this one: through which gap it went and where it was safe afterwards. Learned by
 * getting away, or by watching someone get away; never inherited, never shared by a call.
 */
public final class EscapeMemory {
    public static final int SIZE = 4;
    public static final double REACH = 24.0;
    /** Two days. */
    public static final long FORGOTTEN_AFTER = 48_000L;
    private static final double SAME = 3.0;
    private static final float TRUST_MAX = 3.0f;
    private static final int BLOCKED_LIMIT = 2;

    public static final class Route {
        /** The world it is in, as a hash of its name. */
        public int world;
        public double gateX;
        public double gateY;
        public double gateZ;
        public double safeX;
        public double safeY;
        public double safeZ;
        public long learnedAt;
        /** 1 for each own escape, half for a watched one. */
        public float trust;
        public byte blocked;

        void copyFrom(Route o) {
            world = o.world;
            gateX = o.gateX;
            gateY = o.gateY;
            gateZ = o.gateZ;
            safeX = o.safeX;
            safeY = o.safeY;
            safeZ = o.safeZ;
            learnedAt = o.learnedAt;
            trust = o.trust;
            blocked = o.blocked;
        }

        /** Whether someone here still has the gap ahead of them. */
        public boolean gateAhead(double x, double z) {
            double toGate = sq(gateX - x, gateZ - z);
            return toGate > 2.25 && sq(safeX - x, safeZ - z) > sq(safeX - gateX, safeZ - gateZ);
        }

        boolean isValid() {
            return Double.isFinite(gateX) && Double.isFinite(gateY) && Double.isFinite(gateZ)
                    && Double.isFinite(safeX) && Double.isFinite(safeY) && Double.isFinite(safeZ) && Float.isFinite(trust);
        }
    }

    private final Route[] routes = new Route[SIZE];
    private int count;

    public EscapeMemory() {
        for (int i = 0; i < SIZE; i++) {
            routes[i] = new Route();
        }
    }

    public int count() {
        return count;
    }

    public Route get(int i) {
        return routes[i];
    }

    /** The way that was learned or confirmed last, or null. */
    public Route latest() {
        Route best = null;
        for (int i = 0; i < count; i++) {
            if (best == null || routes[i].learnedAt > best.learnedAt) {
                best = routes[i];
            }
        }
        return best;
    }

    /**
     * @param witnessed it only saw someone else get away there
     */
    public void learn(int world, double gateX, double gateY, double gateZ, double safeX, double safeY, double safeZ,
                      boolean witnessed, long now) {
        float worth = witnessed ? 0.5f : 1.0f;
        for (int i = 0; i < count; i++) {
            Route r = routes[i];
            if (r.world == world && near(r.gateX, r.gateY, r.gateZ, gateX, gateY, gateZ)) {
                r.trust = Math.min(TRUST_MAX, r.trust + worth);
                r.learnedAt = now;
                r.blocked = 0;
                if (!witnessed) {
                    r.safeX = safeX;
                    r.safeY = safeY;
                    r.safeZ = safeZ;
                }
                return;
            }
        }
        Route r = count < SIZE ? routes[count++] : weakest(now);
        r.world = world;
        r.gateX = gateX;
        r.gateY = gateY;
        r.gateZ = gateZ;
        r.safeX = safeX;
        r.safeY = safeY;
        r.safeZ = safeZ;
        r.trust = worth;
        r.learnedAt = now;
        r.blocked = 0;
    }

    /**
     * The best way out from here, or null: near enough, not forgotten, and not past the danger.
     */
    public Route recall(int world, double x, double y, double z, double dangerX, double dangerZ, long now) {
        Route best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++) {
            Route r = routes[i];
            if (r.world != world || now - r.learnedAt > FORGOTTEN_AFTER || Math.abs(r.gateY - y) > 8.0) {
                continue;
            }
            boolean gate = r.gateAhead(x, z);
            double tx = gate ? r.gateX : r.safeX;
            double tz = gate ? r.gateZ : r.safeZ;
            double d = Math.sqrt(sq(tx - x, tz - z));
            if (d > REACH || d < 2.0 || leadsIntoDanger(x, z, tx, tz, dangerX, dangerZ)
                    || sq(r.safeX - dangerX, r.safeZ - dangerZ) < 36.0) {
                continue;
            }
            double score = r.trust - 0.08 * d - 0.5 * r.blocked;
            if (score > bestScore) {
                bestScore = score;
                best = r;
            }
        }
        return best;
    }

    /** The way was closed when it was needed. Twice in a row, and it is no way out any more. */
    public void blocked(Route route) {
        for (int i = 0; i < count; i++) {
            if (routes[i] == route && ++route.blocked >= BLOCKED_LIMIT) {
                count--;
                if (i < count) {
                    route.copyFrom(routes[count]);
                }
                return;
            }
        }
    }

    /** For loading. Ignores what makes no sense. */
    public void restore(Route r) {
        if (count < SIZE && r.isValid()) {
            routes[count++].copyFrom(r);
        }
    }

    private Route weakest(long now) {
        Route worst = routes[0];
        for (int i = 1; i < count; i++) {
            if (value(routes[i], now) < value(worst, now)) {
                worst = routes[i];
            }
        }
        return worst;
    }

    private static double value(Route r, long now) {
        return r.trust - (now - r.learnedAt) / (double) FORGOTTEN_AFTER;
    }

    /** Whether the danger stands between here and there, or close beside that way. */
    private static boolean leadsIntoDanger(double x, double z, double tx, double tz, double dx, double dz) {
        double lx = tx - x;
        double lz = tz - z;
        double len2 = lx * lx + lz * lz;
        double t = Math.max(0.0, Math.min(1.0, ((dx - x) * lx + (dz - z) * lz) / Math.max(1e-6, len2)));
        return t > 0.0 && sq(x + lx * t - dx, z + lz * t - dz) < 9.0;
    }

    private static boolean near(double ax, double ay, double az, double bx, double by, double bz) {
        return sq(ax - bx, az - bz) <= SAME * SAME && Math.abs(ay - by) <= SAME;
    }

    private static double sq(double dx, double dz) {
        return dx * dx + dz * dz;
    }
}
