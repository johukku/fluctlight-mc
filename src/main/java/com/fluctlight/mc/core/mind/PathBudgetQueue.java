package com.fluctlight.mc.core.mind;

import java.util.Arrays;

/**
 * Fair allocator for the server-wide "N pathfinds per tick" budget.
 *
 * A refused request is remembered. At the next tick the longest-waiting requests (weighted by lane) get a
 * reserved token, so the mobs that happen to tick first cannot starve the others. AMBIENT requests may
 * never use the whole budget. A reservation nobody claims lapses after its tick.
 */
public final class PathBudgetQueue {
    private static final int MAX_WAITING = 64;
    private static final int FORGET_AFTER_TICKS = 20;

    private final int capacity;
    private final int[] ids = new int[MAX_WAITING];
    private final PathLane[] lanes = new PathLane[MAX_WAITING];
    private final long[] since = new long[MAX_WAITING];
    private final long[] lastAsked = new long[MAX_WAITING];
    private final boolean[] reserved = new boolean[MAX_WAITING];
    private int waiting;
    private int used;
    private int ambientUsed;
    private int outstanding;
    private long tick;

    public PathBudgetQueue(int capacity) {
        this.capacity = capacity;
    }

    public void beginTick(long now) {
        tick = now;
        used = 0;
        ambientUsed = 0;
        outstanding = 0;
        for (int i = waiting - 1; i >= 0; i--) {
            // An unclaimed reservation, or a mob that stopped asking, gives up its place
            if (reserved[i] || now - lastAsked[i] > FORGET_AFTER_TICKS) {
                removeAt(i);
            }
        }
        int ambientReserved = 0;
        while (outstanding < capacity) {
            int best = -1;
            long bestScore = Long.MAX_VALUE;
            for (int i = 0; i < waiting; i++) {
                if (reserved[i] || (lanes[i] == PathLane.AMBIENT && ambientReserved >= ambientCap())) {
                    continue;
                }
                long score = lanes[i].handicapTicks() + since[i];
                if (score < bestScore) {
                    bestScore = score;
                    best = i;
                }
            }
            if (best < 0) {
                break;
            }
            reserved[best] = true;
            outstanding++;
            if (lanes[best] == PathLane.AMBIENT) {
                ambientReserved++;
            }
        }
    }

    /**
     * @return true if the caller may compute one path now; false means "wait", never "unreachable"
     */
    public boolean request(int id, PathLane lane) {
        int slot = find(id);
        if (slot >= 0 && reserved[slot]) {
            boolean ambient = lane == PathLane.AMBIENT;
            if (!ambient || ambientUsed < ambientCap()) {
                outstanding--;
                removeAt(slot);
                grant(ambient);
                return true;
            }
        }
        boolean ambient = lane == PathLane.AMBIENT;
        if (used + outstanding < capacity && (!ambient || ambientUsed < ambientCap())) {
            if (slot >= 0) {
                removeAt(slot);
            }
            grant(ambient);
            return true;
        }
        if (slot >= 0) {
            lanes[slot] = lane;
            lastAsked[slot] = tick;
        } else if (waiting < MAX_WAITING) {
            ids[waiting] = id;
            lanes[waiting] = lane;
            since[waiting] = tick;
            lastAsked[waiting] = tick;
            reserved[waiting] = false;
            waiting++;
        }
        return false;
    }

    public int usedThisTick() {
        return used;
    }

    public void clear() {
        Arrays.fill(reserved, false);
        waiting = 0;
        used = 0;
        ambientUsed = 0;
        outstanding = 0;
    }

    private int ambientCap() {
        return Math.max(1, capacity - 1);
    }

    private void grant(boolean ambient) {
        used++;
        if (ambient) {
            ambientUsed++;
        }
    }

    private int find(int id) {
        for (int i = 0; i < waiting; i++) {
            if (ids[i] == id) {
                return i;
            }
        }
        return -1;
    }

    private void removeAt(int i) {
        int last = --waiting;
        ids[i] = ids[last];
        lanes[i] = lanes[last];
        since[i] = since[last];
        lastAsked[i] = lastAsked[last];
        reserved[i] = reserved[last];
        reserved[last] = false;
    }
}
