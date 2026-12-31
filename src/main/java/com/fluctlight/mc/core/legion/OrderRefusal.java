package com.fluctlight.mc.core.legion;

import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.social.OrderGate;

import java.util.Arrays;

/**
 * An order that someone would not carry out, and against whom. The same order is not weighed a second time: whoever
 * has lowered the lance before a friend does not raise it again because a moment has passed.
 */
public final class OrderRefusal {
    /** So long it takes no part in the fight after that, unless the fight comes to it. */
    public static final long STANDS_DOWN = 80L;
    /** After this it is a new day even for the same order. */
    public static final long REMEMBERED = 1200L;
    /** Hatred ends every truce. */
    public static final float TURNED = -0.30f;

    private static final int SIZE = 4;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private final long[] most = new long[SIZE];
    private final long[] least = new long[SIZE];
    private final int[] order = new int[SIZE];
    private final long[] at = new long[SIZE];
    private int cursor;
    private long standsDownUntil = NEVER;

    public OrderRefusal() {
        Arrays.fill(at, NEVER);
    }

    /**
     * Whether it says no to an order to go for this one. Someone it trusts it will not ride down for anyone's sake;
     * short of that the order is weighed like every other.
     *
     * @param targetLambda what the one in front of the lance means to it
     */
    public static boolean refuses(FluctlightState self, float callerLambda, float targetLambda) {
        return targetLambda >= VisorPolicy.TRUST || !OrderGate.obeys(self, callerLambda, targetLambda);
    }

    /** @param revision number of the order */
    public void refuse(long targetMost, long targetLeast, int revision, long now) {
        int i = indexOf(targetMost, targetLeast);
        if (i < 0) {
            i = cursor;
            cursor = (cursor + 1) % SIZE;
        }
        most[i] = targetMost;
        least[i] = targetLeast;
        order[i] = revision;
        at[i] = now;
        standsDownUntil = now + STANDS_DOWN;
    }

    /**
     * Whether that no still stands. For the same order it does, even if a stray blow has cooled the friendship
     * meanwhile; a new one is weighed anew once they are no longer dear to it.
     */
    public boolean holds(long targetMost, long targetLeast, int revision, float lambda, long now) {
        int i = indexOf(targetMost, targetLeast);
        return i >= 0 && now - at[i] < REMEMBERED && lambda > TURNED
                && (order[i] == revision || lambda > RelationPolicy.SPARED);
    }

    public boolean standsDown(long now) {
        return now < standsDownUntil;
    }

    /** The fight has come to it. */
    public void rouse() {
        standsDownUntil = NEVER;
    }

    private int indexOf(long targetMost, long targetLeast) {
        for (int i = 0; i < SIZE; i++) {
            if (at[i] != NEVER && most[i] == targetMost && least[i] == targetLeast) {
                return i;
            }
        }
        return -1;
    }
}
