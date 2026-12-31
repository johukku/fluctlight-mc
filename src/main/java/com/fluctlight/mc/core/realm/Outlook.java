package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;

/**
 * What a village sees when it looks around, one value per nation. It does not decide anything here; it only knows who
 * is close enough to come, whose banner its neighbours fly, and who is having a hard time itself.
 */
public final class Outlook {
    private static final int SIZE = NationId.values().length;

    private final float[] near = new float[SIZE];
    private final boolean[] kin = new boolean[SIZE];
    private final float[] hardship = new float[SIZE];

    /** 0 far away to 1 close enough to protect it. */
    public Outlook near(NationId nation, float value) {
        near[nation.ordinal()] = Math.max(0.0f, Math.min(1.0f, value));
        return this;
    }

    /** A village it is friends with flies that banner. */
    public Outlook kin(NationId nation, boolean value) {
        kin[nation.ordinal()] = value;
        return this;
    }

    /** 0 to 1. A realm that suffers itself is forgiven much. */
    public Outlook hardship(NationId nation, float value) {
        hardship[nation.ordinal()] = Math.max(0.0f, Math.min(1.0f, value));
        return this;
    }

    public float near(NationId nation) {
        return near[nation.ordinal()];
    }

    public boolean kin(NationId nation) {
        return kin[nation.ordinal()];
    }

    public float hardship(NationId nation) {
        return hardship[nation.ordinal()];
    }

    public Outlook copy() {
        Outlook out = new Outlook();
        System.arraycopy(near, 0, out.near, 0, SIZE);
        System.arraycopy(kin, 0, out.kin, 0, SIZE);
        System.arraycopy(hardship, 0, out.hardship, 0, SIZE);
        return out;
    }

    @Override
    public String toString() {
        return java.util.Arrays.toString(near) + java.util.Arrays.toString(kin) + java.util.Arrays.toString(hardship);
    }
}
