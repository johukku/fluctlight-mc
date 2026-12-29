package com.fluctlight.mc.core.mind;

import java.util.Arrays;

/**
 * Fair allocator for the server-wide "N pathfinds per tick" budget.
 *
 * A refused request is remembered with the time it was first made. At the next tick the longest-waiting
 * requests (weighted by lane) get a reserved token, so the mobs that happen to tick first cannot starve the
 * others. Tokens held back for a reservation count as spent for everybody else. AMBIENT requests may never use
 * the whole budget.
 */
public final class PathBudgetQueue {
    private static final int INITIAL_WAITING = 64;
    private static final int FORGET_AFTER_TICKS = 20;
    /** A reservation not claimed this often in a row belongs to someone who no longer needs it. */
    private static final int MAX_MISSED = 3;

    private int capacity;
    /** Takes effect with the next tick: the tokens of the running one are already spoken for. */
    private int nextCapacity;
    // Grows with the number of mobs that wait at the same time: a full list would starve the newcomers
    private int[] ids = new int[INITIAL_WAITING];
    private PathLane[] lanes = new PathLane[INITIAL_WAITING];
    private long[] since = new long[INITIAL_WAITING];
    private long[] lastAsked = new long[INITIAL_WAITING];
    private int[] missed = new int[INITIAL_WAITING];
    private boolean[] reserved = new boolean[INITIAL_WAITING];
    private int waiting;
    private int used;
    private int ambientUsed;
    /** Reservations of this tick that were not claimed yet. */
    private int outstanding;
    private int ambientOutstanding;
    private long tick;

    public PathBudgetQueue(int capacity) {
        this.capacity = Math.max(1, capacity);
        this.nextCapacity = this.capacity;
    }

    /** How many paths per tick there are from the next tick on. Whoever waits keeps its place. */
    public void setCapacity(int capacity) {
        nextCapacity = Math.max(1, capacity);
    }

    public void beginTick(long now) {
        tick = now;
        capacity = nextCapacity;
        used = 0;
        ambientUsed = 0;
        outstanding = 0;
        ambientOutstanding = 0;
        for (int i = waiting - 1; i >= 0; i--) {
            if (reserved[i]) {
                // Not claimed, perhaps only because the mob was in mid-air: it keeps its place for a while
                reserved[i] = false;
                missed[i]++;
            }
            if (missed[i] >= MAX_MISSED || now - lastAsked[i] > FORGET_AFTER_TICKS) {
                removeAt(i);
            }
        }
        while (outstanding < capacity) {
            int best = -1;
            long bestScore = Long.MAX_VALUE;
            for (int i = 0; i < waiting; i++) {
                if (reserved[i] || (lanes[i] == PathLane.AMBIENT && ambientOutstanding >= ambientCap())) {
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
                ambientOutstanding++;
            }
        }
    }

    /**
     * @return true if the caller may compute one path now; false means "wait", never "unreachable"
     */
    public boolean request(int id, PathLane lane) {
        int slot = find(id);
        if (slot >= 0 && reserved[slot]) {
            // Its own token goes back to the pool first; the check below then hands it out again
            reserved[slot] = false;
            outstanding--;
            if (lanes[slot] == PathLane.AMBIENT) {
                ambientOutstanding--;
            }
        }
        boolean ambient = lane == PathLane.AMBIENT;
        if (used + outstanding < capacity && (!ambient || ambientUsed + ambientOutstanding < ambientCap())) {
            if (slot >= 0) {
                removeAt(slot);
            }
            used++;
            if (ambient) {
                ambientUsed++;
            }
            return true;
        }
        if (slot < 0) {
            slot = append(id);
        }
        lanes[slot] = lane;
        lastAsked[slot] = tick;
        missed[slot] = 0;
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
        ambientOutstanding = 0;
    }

    private int ambientCap() {
        return Math.max(1, capacity - 1);
    }

    private int find(int id) {
        for (int i = 0; i < waiting; i++) {
            if (ids[i] == id) {
                return i;
            }
        }
        return -1;
    }

    private int append(int id) {
        if (waiting == ids.length) {
            int size = waiting * 2;
            ids = Arrays.copyOf(ids, size);
            lanes = Arrays.copyOf(lanes, size);
            since = Arrays.copyOf(since, size);
            lastAsked = Arrays.copyOf(lastAsked, size);
            missed = Arrays.copyOf(missed, size);
            reserved = Arrays.copyOf(reserved, size);
        }
        ids[waiting] = id;
        since[waiting] = tick;
        reserved[waiting] = false;
        return waiting++;
    }

    private void removeAt(int i) {
        int last = --waiting;
        ids[i] = ids[last];
        lanes[i] = lanes[last];
        since[i] = since[last];
        lastAsked[i] = lastAsked[last];
        missed[i] = missed[last];
        reserved[i] = reserved[last];
        reserved[last] = false;
    }
}
