package com.fluctlight.mc.core.social;

/**
 * One thing someone noticed, and how it reached whoever holds it now. This is the only way in which knowledge
 * passes from one member to another; there is no shared map of the truth.
 *
 * <ul>
 * <li>{@link Channel#SIGHT}: seen with one's own eyes. Knows who and where.</li>
 * <li>{@link Channel#SOUND}: a call. Knows roughly where the caller stands and to which side the danger lies.</li>
 * <li>{@link Channel#CONTACT}: told face to face, or brought by a messenger. Knows the rough place, not who.</li>
 * </ul>
 *
 * The first witness and its running number stay with the report however often it is passed on, and so does the time
 * at which it goes stale.
 */
public final class Observation {
    public enum Kind { DANGER, PREY, DEATH, RALLY, CHARGE, ALL_CLEAR }

    public enum Channel { SIGHT, SOUND, CONTACT }

    /** Calls and tales only give the rough place: positions snap to cells of this size. */
    public static final double CELL = 3.0;
    private static final double SECTOR = Math.PI / 4.0;

    public final Kind kind;
    public final Channel channel;
    /** Whose eyes it comes from. */
    public final long sourceMost;
    public final long sourceLeast;
    public final int seq;
    /** Who it is about. Zero unless seen in person. */
    public final long subjectMost;
    public final long subjectLeast;
    public final double x;
    public final double y;
    public final double z;
    /** Unit vector to where the matter lies, seen from (x, z); zero if unknown. */
    public final double towardX;
    public final double towardZ;
    public final long bornAt;
    public final long expiresAt;
    /** How often it may still be passed on. */
    public final int hopsLeft;

    private Observation(Kind kind, Channel channel, long sourceMost, long sourceLeast, int seq,
                        long subjectMost, long subjectLeast, double x, double y, double z,
                        double towardX, double towardZ, long bornAt, long expiresAt, int hopsLeft) {
        this.kind = kind;
        this.channel = channel;
        this.sourceMost = sourceMost;
        this.sourceLeast = sourceLeast;
        this.seq = seq;
        this.subjectMost = subjectMost;
        this.subjectLeast = subjectLeast;
        this.x = x;
        this.y = y;
        this.z = z;
        this.towardX = towardX;
        this.towardZ = towardZ;
        this.bornAt = bornAt;
        this.expiresAt = expiresAt;
        this.hopsLeft = hopsLeft;
    }

    public static Observation seen(Kind kind, long sourceMost, long sourceLeast, int seq, long subjectMost, long subjectLeast,
                                   double x, double y, double z, long now, long lifetime, int hops) {
        return new Observation(kind, Channel.SIGHT, sourceMost, sourceLeast, seq, subjectMost, subjectLeast,
                x, y, z, 0.0, 0.0, now, now + lifetime, hops);
    }

    /**
     * What the others hear when the holder of this report, standing at the given place, calls out.
     */
    public Observation calledFrom(double callerX, double callerY, double callerZ) {
        double dx = towardX;
        double dz = towardZ;
        if (channel != Channel.SOUND) {
            dx = x - callerX;
            dz = z - callerZ;
        }
        double len = Math.sqrt(dx * dx + dz * dz);
        double angle = Math.round(Math.atan2(dz, dx) / SECTOR) * SECTOR;
        boolean pointless = len < 1e-3;
        return new Observation(kind, Channel.SOUND, sourceMost, sourceLeast, seq, 0L, 0L,
                cell(callerX), Math.floor(callerY), cell(callerZ),
                pointless ? 0.0 : Math.cos(angle), pointless ? 0.0 : Math.sin(angle), bornAt, expiresAt, hopsLeft - 1);
    }

    /** What someone learns from the holder of this report face to face. */
    public Observation told() {
        return new Observation(kind, Channel.CONTACT, sourceMost, sourceLeast, seq, 0L, 0L,
                cell(x), Math.floor(y), cell(z), towardX, towardZ, bornAt, expiresAt, hopsLeft - 1);
    }

    public boolean isFresh(long now) {
        return now >= bornAt && now < expiresAt;
    }

    public boolean mayBePassedOn(long now) {
        return hopsLeft > 0 && isFresh(now);
    }

    public boolean isFrom(long most, long least) {
        return sourceMost == most && sourceLeast == least;
    }

    /** Where the matter itself is thought to be, given how far such things usually are from the caller. */
    public double matterX(double usualDistance) {
        return x + towardX * usualDistance;
    }

    public double matterZ(double usualDistance) {
        return z + towardZ * usualDistance;
    }

    /** How exactly a place is known by ear. */
    public static double roughly(double v) {
        return cell(v);
    }

    private static double cell(double v) {
        return (Math.floor(v / CELL) + 0.5) * CELL;
    }
}
