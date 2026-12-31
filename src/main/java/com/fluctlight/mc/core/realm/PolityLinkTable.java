package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.legion.NationId;

import java.util.Arrays;

/**
 * What a village thinks of the powers around it. Six places, and never more: the one whose banner it flies, up to four
 * others, and one person who has stood up for it. This has nothing to do with the eight bonds of a living being, and no
 * nation ever takes the place of a friend there.
 */
public final class PolityLinkTable {
    public static final int SOVEREIGN = 0;
    public static final int FIRST_NEIGHBOUR = 1;
    public static final int NEIGHBOURS = 4;
    public static final int PROTECTOR = 5;
    public static final int SIZE = 6;
    /** Nations have no UUID. Where one is asked for, this is the first half of it, and the id of the nation the second. */
    private static final long NATION_MOST = 0x464C49434B454C4DL;

    private final NationId[] nations = new NationId[SIZE];
    private final float[] lambda = new float[SIZE];
    private long protectorMost;
    private long protectorLeast;

    public PolityLinkTable() {
        Arrays.fill(nations, NationId.NONE);
    }

    public PolityLinkTable copy() {
        PolityLinkTable out = new PolityLinkTable();
        System.arraycopy(nations, 0, out.nations, 0, SIZE);
        System.arraycopy(lambda, 0, out.lambda, 0, SIZE);
        out.protectorMost = protectorMost;
        out.protectorLeast = protectorLeast;
        return out;
    }

    /** The first half of what stands for the UUID of any nation. */
    public static long nationMost() {
        return NATION_MOST;
    }

    /** The second half. Never 0 for a nation that exists. */
    public static long nationLeast(NationId nation) {
        return nation.id();
    }

    // ---- Nations --------------------------------------------------------------------------------------

    /** NONE for a free village. */
    public NationId sovereign() {
        return nations[SOVEREIGN];
    }

    /** @return -1 if this village has never heard of it */
    public int slotOf(NationId nation) {
        if (nation != NationId.NONE) {
            for (int i = SOVEREIGN; i < PROTECTOR; i++) {
                if (nations[i] == nation) {
                    return i;
                }
            }
        }
        return -1;
    }

    public NationId nationAt(int slot) {
        return nations[slot];
    }

    public float lambdaAt(int slot) {
        return lambda[slot];
    }

    /** 0 for a stranger. */
    public float lambda(NationId nation) {
        int slot = slotOf(nation);
        return slot < 0 ? 0.0f : lambda[slot];
    }

    void set(NationId nation, float value) {
        int slot = know(nation);
        if (slot >= 0) {
            lambda[slot] = FluctlightMath.clamp(value, -1.0f, 1.0f);
        }
    }

    void add(NationId nation, float amount) {
        set(nation, lambda(nation) + amount);
    }

    /** The place of this nation. With no place left, the one that matters least is forgotten. */
    private int know(NationId nation) {
        if (nation == NationId.NONE) {
            return -1;
        }
        int slot = slotOf(nation);
        if (slot >= 0) {
            return slot;
        }
        int least = FIRST_NEIGHBOUR;
        for (int i = FIRST_NEIGHBOUR; i < FIRST_NEIGHBOUR + NEIGHBOURS; i++) {
            if (nations[i] == NationId.NONE) {
                least = i;
                break;
            }
            if (Math.abs(lambda[i]) < Math.abs(lambda[least])) {
                least = i;
            }
        }
        nations[least] = nation;
        lambda[least] = 0.0f;
        return least;
    }

    /** Another banner, or none. Whoever had that place becomes a neighbour like the others, and is not forgotten. */
    void enthrone(NationId nation) {
        if (nation == sovereign()) {
            return;
        }
        NationId old = nations[SOVEREIGN];
        float oldLambda = lambda[SOVEREIGN];
        float value = lambda(nation);
        int from = slotOf(nation);
        if (from >= 0) {
            nations[from] = NationId.NONE;
            lambda[from] = 0.0f;
        }
        nations[SOVEREIGN] = nation;
        lambda[SOVEREIGN] = value;
        if (old != NationId.NONE) {
            set(old, oldLambda);
        }
    }

    // ---- Someone who stands up for it -----------------------------------------------------------------

    public boolean hasProtector() {
        return protectorMost != 0L || protectorLeast != 0L;
    }

    public long protectorMost() {
        return protectorMost;
    }

    public long protectorLeast() {
        return protectorLeast;
    }

    public float protectorLambda() {
        return lambda[PROTECTOR];
    }

    /** Someone else has to do more for it than the one it already looks to. */
    void thank(long most, long least, float amount) {
        if (most == 0L && least == 0L) {
            return;
        }
        if (hasProtector() && (most != protectorMost || least != protectorLeast)) {
            lambda[PROTECTOR] -= amount;
            if (lambda[PROTECTOR] > 0.0f) {
                return;
            }
            lambda[PROTECTOR] = 0.0f;
        }
        protectorMost = most;
        protectorLeast = least;
        lambda[PROTECTOR] = FluctlightMath.clamp(lambda[PROTECTOR] + amount, -1.0f, 1.0f);
    }

    // ---- For whoever writes it down -------------------------------------------------------------------

    /** Puts back what was written down. Whatever makes no sense is left out. */
    public void restore(int slot, NationId nation, float value) {
        if (slot >= SOVEREIGN && slot < PROTECTOR && nation != NationId.NONE && slotOf(nation) < 0) {
            nations[slot] = nation;
            lambda[slot] = Float.isFinite(value) ? FluctlightMath.clamp(value, -1.0f, 1.0f) : 0.0f;
        }
    }

    public void restoreProtector(long most, long least, float value) {
        protectorMost = most;
        protectorLeast = least;
        lambda[PROTECTOR] = hasProtector() && Float.isFinite(value) ? FluctlightMath.clamp(value, -1.0f, 1.0f) : 0.0f;
    }

    @Override
    public String toString() {
        return Arrays.toString(nations) + Arrays.toString(lambda) + Long.toHexString(protectorMost) + Long.toHexString(protectorLeast);
    }
}
