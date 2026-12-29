package com.fluctlight.mc.core.mind;

/**
 * Learning from a single failure: which way around did not work, where, and against whom. The next approach
 * under the same circumstances starts on the other side. Four memories, one minute each, never saved.
 *
 * Only what really stopped the body counts. Waiting for the server, a target that died or a changed mind teach
 * nothing, and nothing here ever touches affection or reward.
 */
public final class FlankMemory {
    public static final int CAPACITY = 4;
    public static final long LASTS = 1200L;
    private static final double SAME_PLACE_SQ = 6.0 * 6.0;
    /** cos 60: left and right only mean the same thing when coming from about the same direction. */
    private static final double SAME_APPROACH = 0.5;

    public enum Cause {
        /** A wall, a fence, a drop. Bound to the place and the direction of the approach. */
        WAY,
        /** A raised shield. Bound to the one who holds it, wherever they are. */
        GUARD
    }

    private final Cause[] cause = new Cause[CAPACITY];
    private final int[] side = new int[CAPACITY];
    private final long[] most = new long[CAPACITY];
    private final long[] least = new long[CAPACITY];
    private final double[] x = new double[CAPACITY];
    private final double[] z = new double[CAPACITY];
    private final double[] bearing = new double[CAPACITY];
    private final long[] at = new long[CAPACITY];

    /**
     * @param side    the side that failed, or 0 for the straight way
     * @param foeX    where the opponent was
     * @param bearing direction from the opponent to the own body when the attempt began
     */
    public void failed(Cause why, int side, long foeMost, long foeLeast, double foeX, double foeZ, double bearing, long now) {
        int slot = 0;
        for (int i = 0; i < CAPACITY; i++) {
            if (cause[i] == why && this.side[i] == side && matches(i, foeMost, foeLeast, foeX, foeZ, bearing, now)) {
                slot = i;
                break;
            }
            if (cause[slot] != null && (cause[i] == null || at[i] < at[slot])) {
                slot = i;
            }
        }
        cause[slot] = why;
        this.side[slot] = side;
        most[slot] = foeMost;
        least[slot] = foeLeast;
        x[slot] = foeX;
        z[slot] = foeZ;
        this.bearing[slot] = bearing;
        at[slot] = now;
    }

    /** When this side last failed under these circumstances, or -1. */
    public long failedAt(int side, long foeMost, long foeLeast, double foeX, double foeZ, double bearing, long now) {
        long latest = -1L;
        for (int i = 0; i < CAPACITY; i++) {
            if (cause[i] != null && this.side[i] == side && matches(i, foeMost, foeLeast, foeX, foeZ, bearing, now)) {
                latest = Math.max(latest, at[i]);
            }
        }
        return latest;
    }

    /** Whether this opponent stopped an attack from any side with a shield lately. */
    public boolean isGuarded(long foeMost, long foeLeast, long now) {
        for (int i = 0; i < CAPACITY; i++) {
            if (cause[i] == Cause.GUARD && now - at[i] < LASTS && most[i] == foeMost && least[i] == foeLeast) {
                return true;
            }
        }
        return false;
    }

    /**
     * The side to try now: the preferred one unless it failed here. If both did, the one whose failure is
     * longer ago, so the body never insists on one wall.
     */
    public int choose(int preferred, long foeMost, long foeLeast, double foeX, double foeZ, double bearing, long now) {
        int first = preferred >= 0 ? 1 : -1;
        long here = failedAt(first, foeMost, foeLeast, foeX, foeZ, bearing, now);
        long there = failedAt(-first, foeMost, foeLeast, foeX, foeZ, bearing, now);
        return here > there ? -first : first;
    }

    private boolean matches(int i, long foeMost, long foeLeast, double foeX, double foeZ, double approach, long now) {
        if (now - at[i] >= LASTS) {
            return false;
        }
        if (cause[i] == Cause.GUARD) {
            return most[i] == foeMost && least[i] == foeLeast;
        }
        double dx = foeX - x[i];
        double dz = foeZ - z[i];
        return dx * dx + dz * dz <= SAME_PLACE_SQ && Math.cos(approach - bearing[i]) >= SAME_APPROACH;
    }
}
