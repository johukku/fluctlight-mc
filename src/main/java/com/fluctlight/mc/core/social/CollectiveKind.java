package com.fluctlight.mc.core.social;

/**
 * What sort of body of living things a {@link Collective} is. The kinds differ only in these numbers and in which
 * duties they hand out; the mind behind them is always the same. SETTLEMENT and LEGION are reserved for groups
 * whose members may themselves be groups (a legion of squads, an order of knights, a guild with its houses).
 */
public enum CollectiveKind {
    HERD(0, 12.0, 24.0, 16, 2, 40L),
    PACK(1, 16.0, 40.0, 8, 1, 40L),
    SQUAD(2, 16.0, 36.0, 12, 2, 40L),
    SETTLEMENT(3, 48.0, 96.0, 64, 3, 200L),
    LEGION(4, 64.0, 160.0, 24, 2, 200L);

    private final byte id;
    private final double joinRadius;
    private final double leaveRadius;
    private final int maxMembers;
    private final int minToForm;
    private final long stepTicks;

    CollectiveKind(int id, double joinRadius, double leaveRadius, int maxMembers, int minToForm, long stepTicks) {
        this.id = (byte) id;
        this.joinRadius = joinRadius;
        this.leaveRadius = leaveRadius;
        this.maxMembers = maxMembers;
        this.minToForm = minToForm;
        this.stepTicks = stepTicks;
    }

    public byte id() {
        return id;
    }

    public double joinRadius() {
        return joinRadius;
    }

    /** Wider than {@link #joinRadius}, so that nobody goes in and out at the edge. */
    public double leaveRadius() {
        return leaveRadius;
    }

    public int maxMembers() {
        return maxMembers;
    }

    public int minToForm() {
        return minToForm;
    }

    /** How often the collective mind takes one step. */
    public long stepTicks() {
        return stepTicks;
    }

    public static CollectiveKind fromId(byte id) {
        for (CollectiveKind k : values()) {
            if (k.id == id) {
                return k;
            }
        }
        return HERD;
    }
}
