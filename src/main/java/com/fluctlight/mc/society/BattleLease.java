package com.fluctlight.mc.society;

import java.util.HashMap;
import java.util.Map;

/**
 * Where soldiers have an enemy in front of them. Minds there go on thinking although the nearest player is far away:
 * a battle on the horizon that stands still is none. Each place is good for ten seconds and has to be renewed.
 */
final class BattleLease {
    static final long LASTS = 200L;
    /** So far from a player a battle is still worth it: as far as its soldiers can be seen. */
    static final double SEEN_FROM = 160.0;
    private static final int CELL = 5;

    private final Map<Long, Long> until = new HashMap<>();
    private long sweepAt;

    void renew(double x, double z, long now) {
        until.put(key(cell(x), cell(z)), now + LASTS);
        if (now >= sweepAt) {
            sweepAt = now + LASTS;
            until.values().removeIf(end -> end <= now);
        }
    }

    /** Whether there is fighting here or right beside it. */
    boolean holds(double x, double z, long now) {
        if (until.isEmpty()) {
            return false;
        }
        int cx = cell(x);
        int cz = cell(z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Long end = until.get(key(cx + dx, cz + dz));
                if (end != null && now < end) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int cell(double v) {
        return (int) Math.floor(v) >> CELL;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}
