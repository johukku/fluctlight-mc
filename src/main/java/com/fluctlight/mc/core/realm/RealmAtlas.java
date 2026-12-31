package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;

/**
 * Who a piece of land belongs to before anybody has done anything there. A pure function of the seed of the world:
 * nothing is stored, nothing is loaded, and whoever asks twice gets the same answer. Only what happens later is
 * written down, elsewhere.
 *
 * <p>The land is cut into shires of some 512 blocks around centers that stand a little off their grid, so that their
 * edges run the way old parish boundaries do. 144 of them make a march. Whose a shire is follows from how far the
 * seats of the realms are; where none of them reaches, or two of them pull alike, the land is free.
 */
public final class RealmAtlas {
    /** Blocks from one center to the next, on average. */
    public static final int SHIRE = 512;
    /** Shires along the side of a march. */
    public static final int MARCH_SHIRES = 12;
    public static final int MARCH = SHIRE * MARCH_SHIRES;
    public static final int SHIRES_IN_MARCH = MARCH_SHIRES * MARCH_SHIRES;
    /**
     * How far a center may stand from the middle of its cell, as a share of it. No more than this: the center of the
     * own cell is then never further away than 1.06 cells, and one two cells off never closer than 1.25, so that the
     * nearest center is always among the nine around.
     */
    public static final double JITTER = 0.25;

    /** The place where the two realms first meet is this far from where a new world begins. */
    public static final double CONTACT_FROM = 450.0;
    public static final double CONTACT_TO = 700.0;
    /** The two seats that meet near the beginning stand this far behind that place. */
    private static final double SEAT_BEHIND = 2300.0;
    /** How far a seat is heeded where nobody contests it. */
    private static final double REACH = 3400.0;
    /** Further seats: one in each cell of this size, and none too close to the first two. */
    private static final double SEAT_CELL = 9000.0;
    private static final double SEAT_CLEAR = 5200.0;
    /** The land between two realms, as a difference in pull, once the border is a day's march from the first contact. */
    private static final double FREE_BETWEEN = 0.09;
    private static final double WARP = 420.0;
    private static final double WARP_SCALE = 1700.0;
    private static final double CALM = 1600.0;

    /** Dyes that can be told apart on a white cloak and on a black one. */
    private static final int[] STITCHES = {
            0xE4572E, 0xF2A65A, 0xF6D743, 0x9BC53D, 0x3FA34D, 0x2FB7A3, 0x3CA7E0, 0x3F62D9,
            0x7D5BD0, 0xB54FC4, 0xE85D9E, 0xC9304C, 0x9C5F33, 0x7FD1F0, 0xB6E36A, 0xF08A8A};
    public static final int HEADS = 12;
    public static final int TAILS = 6;

    private final long seed;
    // The first contact: the middle between the centers of two neighbouring shires, and the way from white to black
    private final double contactX;
    private final double contactZ;
    private final double towardX;
    private final double towardZ;
    private final long whiteContact;
    private final long blackContact;

    public RealmAtlas(long seed) {
        this.seed = seed;
        double bestScore = Double.NEGATIVE_INFINITY;
        double cx = 0.0;
        double cz = 0.0;
        double tx = 1.0;
        double tz = 0.0;
        long white = 0L;
        long black = 0L;
        for (int sx = -3; sx <= 2; sx++) {
            for (int sz = -3; sz <= 2; sz++) {
                for (int way = 0; way < 2; way++) {
                    int ox = sx + (way == 0 ? 1 : 0);
                    int oz = sz + (way == 0 ? 0 : 1);
                    double mx = (centerX(sx, sz) + centerX(ox, oz)) / 2.0;
                    double mz = (centerZ(sx, sz) + centerZ(ox, oz)) / 2.0;
                    double far = Math.hypot(mx, mz);
                    // A little inside, so that the border itself and not just this point is where it should be
                    if (far < CONTACT_FROM + 20.0 || far > CONTACT_TO - 20.0 || !isEdge(mx, mz, sx, sz, ox, oz)) {
                        continue;
                    }
                    double score = unit(mix(seed, sx * 31L + way, sz, 71));
                    if (score > bestScore) {
                        bestScore = score;
                        boolean swap = (mix(seed, sx, sz, 72) & 1L) == 0L;
                        long a = pack(sx, sz);
                        long b = pack(ox, oz);
                        white = swap ? b : a;
                        black = swap ? a : b;
                        cx = mx;
                        cz = mz;
                    }
                }
            }
        }
        if (bestScore > Double.NEGATIVE_INFINITY) {
            double dx = centerX(shireX(black), shireZ(black)) - centerX(shireX(white), shireZ(white));
            double dz = centerZ(shireX(black), shireZ(black)) - centerZ(shireX(white), shireZ(white));
            double length = Math.hypot(dx, dz);
            tx = dx / length;
            tz = dz / length;
        }
        contactX = cx;
        contactZ = cz;
        towardX = tx;
        towardZ = tz;
        whiteContact = white;
        blackContact = black;
    }

    /** Whether the middle between these two centers lies on the edge that their shires share. */
    private boolean isEdge(double x, double z, int ax, int az, int bx, int bz) {
        double own = distanceSq(x, z, ax, az) - 1.0e-6;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int sx = ax + dx;
                int sz = az + dz;
                if ((sx != ax || sz != az) && (sx != bx || sz != bz) && distanceSq(x, z, sx, sz) <= own) {
                    return false;
                }
            }
        }
        return true;
    }

    public long seed() {
        return seed;
    }

    // ---- Shires and marches ---------------------------------------------------------------------------

    public double centerX(int sx, int sz) {
        return (sx + 0.5 + JITTER * (2.0 * unit(mix(seed, sx, sz, 1)) - 1.0)) * SHIRE;
    }

    public double centerZ(int sx, int sz) {
        return (sz + 0.5 + JITTER * (2.0 * unit(mix(seed, sx, sz, 2)) - 1.0)) * SHIRE;
    }

    private double distanceSq(double x, double z, int sx, int sz) {
        double dx = centerX(sx, sz) - x;
        double dz = centerZ(sx, sz) - z;
        return dx * dx + dz * dz;
    }

    /** The shire this block lies in, see {@link #pack}. */
    public long shireAt(int x, int z) {
        int cx = Math.floorDiv(x, SHIRE);
        int cz = Math.floorDiv(z, SHIRE);
        double px = x + 0.5;
        double pz = z + 0.5;
        long best = 0L;
        double nearest = Double.POSITIVE_INFINITY;
        for (int sx = cx - 1; sx <= cx + 1; sx++) {
            for (int sz = cz - 1; sz <= cz + 1; sz++) {
                double d = distanceSq(px, pz, sx, sz);
                if (d < nearest) {
                    nearest = d;
                    best = pack(sx, sz);
                }
            }
        }
        return best;
    }

    public static long pack(int sx, int sz) {
        return (long) sx << 32 | sz & 0xFFFFFFFFL;
    }

    public static int shireX(long shire) {
        return (int) (shire >> 32);
    }

    public static int shireZ(long shire) {
        return (int) shire;
    }

    public static long marchOf(long shire) {
        return pack(Math.floorDiv(shireX(shire), MARCH_SHIRES), Math.floorDiv(shireZ(shire), MARCH_SHIRES));
    }

    /** Which of the 144 of its march this shire is. */
    public static int indexInMarch(long shire) {
        return Math.floorMod(shireX(shire), MARCH_SHIRES) * MARCH_SHIRES + Math.floorMod(shireZ(shire), MARCH_SHIRES);
    }

    public static long shireOfMarch(long march, int index) {
        return pack(shireX(march) * MARCH_SHIRES + index / MARCH_SHIRES, shireZ(march) * MARCH_SHIRES + index % MARCH_SHIRES);
    }

    // ---- Whose it is ----------------------------------------------------------------------------------

    /** Whose land this shire has always been, or NONE for a free one. What the sea covers is not known here. */
    public NationId homelandOf(long shire) {
        // Where the first two shires meet there is no doubt
        if (shire == whiteContact) {
            return NationId.CANDELIS;
        }
        if (shire == blackContact) {
            return NationId.ORDVARG;
        }
        return pull(centerX(shireX(shire), shireZ(shire)), centerZ(shireX(shire), shireZ(shire)));
    }

    /** Where the land of Candelis first touches that of Ordvarg. */
    public double contactX() {
        return contactX;
    }

    public double contactZ() {
        return contactZ;
    }

    public long contactShire(NationId nation) {
        return nation == NationId.ORDVARG ? blackContact : whiteContact;
    }

    private NationId pull(double x, double z) {
        double fromContact = Math.hypot(x - contactX, z - contactZ);
        // Borders wind the more the further one is from the place that has to be where it is
        double wind = WARP * Math.min(1.0, fromContact / CALM);
        double wx = x + wind * (2.0 * noise(x / WARP_SCALE, z / WARP_SCALE, 11) - 1.0);
        double wz = z + wind * (2.0 * noise(x / WARP_SCALE, z / WARP_SCALE, 12) - 1.0);
        double white = pullOf(wx, wz, contactX - towardX * SEAT_BEHIND, contactZ - towardZ * SEAT_BEHIND);
        double black = pullOf(wx, wz, contactX + towardX * SEAT_BEHIND, contactZ + towardZ * SEAT_BEHIND);
        int cx = (int) Math.floor(wx / SEAT_CELL);
        int cz = (int) Math.floor(wz / SEAT_CELL);
        for (int sx = cx - 1; sx <= cx + 1; sx++) {
            for (int sz = cz - 1; sz <= cz + 1; sz++) {
                double seatX = (sx + 0.5 + 0.35 * (2.0 * unit(mix(seed, sx, sz, 21)) - 1.0)) * SEAT_CELL;
                double seatZ = (sz + 0.5 + 0.35 * (2.0 * unit(mix(seed, sx, sz, 22)) - 1.0)) * SEAT_CELL;
                if (Math.hypot(seatX - contactX, seatZ - contactZ) < SEAT_CLEAR) {
                    continue;
                }
                double p = pullOf(wx, wz, seatX, seatZ);
                if ((mix(seed, sx, sz, 23) & 1L) == 0L) {
                    white = Math.max(white, p);
                } else {
                    black = Math.max(black, p);
                }
            }
        }
        double strongest = Math.max(white, black);
        if (strongest <= 0.0) {
            return NationId.NONE;
        }
        double free = FREE_BETWEEN * Math.min(1.0, fromContact / CALM) * noise(x / 900.0, z / 900.0, 13) * 2.0;
        if (Math.min(white, black) > 0.0 && Math.abs(white - black) < free) {
            return NationId.NONE;
        }
        return white >= black ? NationId.CANDELIS : NationId.ORDVARG;
    }

    private static double pullOf(double x, double z, double seatX, double seatZ) {
        return 1.0 - Math.hypot(x - seatX, z - seatZ) / REACH;
    }

    // ---- Villages -------------------------------------------------------------------------------------

    /** The name a village goes by in every book, whatever flag it flies. Never 0. */
    public static long settlementId(long seed, int x, int y, int z) {
        long id = mix(seed, (long) x << 32 | z & 0xFFFFFFFFL, y, 41);
        return id == 0L ? 1L : id;
    }

    /** The color of the yarn this village mends with, as RGB. It has it forever, and it is never 0. */
    public static int villageStitchColor(long settlementId) {
        return STITCHES[(int) Math.floorMod(mix(settlementId, 0L, 0L, 51), (long) STITCHES.length)];
    }

    /** What people call it: which of the {@link #HEADS} beginnings, and which of the {@link #TAILS} endings. */
    public static int nameHead(long settlementId) {
        return (int) Math.floorMod(mix(settlementId, 0L, 0L, 52), (long) HEADS);
    }

    public static int nameTail(long settlementId) {
        return (int) Math.floorMod(mix(settlementId, 0L, 0L, 53), (long) TAILS);
    }

    // ---- Chance that is none --------------------------------------------------------------------------

    static long mix(long seed, long a, long b, int salt) {
        long h = seed + 0x9E3779B97F4A7C15L * (salt + 1L);
        h = (h ^ a * 0xBF58476D1CE4E5B9L) * 0x94D049BB133111EBL;
        h ^= h >>> 29;
        h = (h ^ b * 0xD6E8FEB86659FD93L) * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        h *= 0x94D049BB133111EBL;
        return h ^ h >>> 29;
    }

    /** From 0 up to, but not including, 1. */
    static double unit(long hash) {
        return (hash >>> 11) * 0x1.0p-53;
    }

    /** Smooth, from 0 to 1. */
    private double noise(double x, double z, int salt) {
        long ix = (long) Math.floor(x);
        long iz = (long) Math.floor(z);
        double fx = x - ix;
        double fz = z - iz;
        fx = fx * fx * (3.0 - 2.0 * fx);
        fz = fz * fz * (3.0 - 2.0 * fz);
        double a = unit(mix(seed, ix, iz, salt));
        double b = unit(mix(seed, ix + 1, iz, salt));
        double c = unit(mix(seed, ix, iz + 1, salt));
        double d = unit(mix(seed, ix + 1, iz + 1, salt));
        return (a + (b - a) * fx) * (1.0 - fz) + (c + (d - c) * fx) * fz;
    }
}
