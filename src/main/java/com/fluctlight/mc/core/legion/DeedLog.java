package com.fluctlight.mc.core.legion;

/** The last few deeds of one soldier. Old ones make room for new ones. */
public final class DeedLog {
    /**
     * @param about who it was about, empty if nobody in particular
     * @param score how the order weighed, NaN if there was none
     */
    public record Entry(Deed deed, String about, float score, long at) {
    }

    private static final int SIZE = 6;

    private final Entry[] entries = new Entry[SIZE];
    private int next;

    public void add(Deed deed, String about, float score, long now) {
        entries[next] = new Entry(deed, about, score, now);
        next = (next + 1) % SIZE;
    }

    public void add(Deed deed, long now) {
        add(deed, "", Float.NaN, now);
    }

    /** The latest one, or null. */
    public Entry last() {
        return entries[(next + SIZE - 1) % SIZE];
    }

    /** The latest one of this sort, or null. */
    public Entry last(Deed deed) {
        for (int i = 1; i <= SIZE; i++) {
            Entry e = entries[(next + SIZE - i) % SIZE];
            if (e != null && e.deed == deed) {
                return e;
            }
        }
        return null;
    }
}
