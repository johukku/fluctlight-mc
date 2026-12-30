package com.fluctlight.mc.core.legion;

/** Which nations are at war. Every change gives the ledger a new revision, and whatever was ordered under an old one is asked again. */
public final class TreatyLedger {
    public enum Stance { ALLIED, PEACE, WAR }

    private final Stance[][] stances = new Stance[NationId.values().length][NationId.values().length];
    private int revision = 1;

    public TreatyLedger() {
        reset();
    }

    /** White and black are at war, everyone else is not. */
    public void reset() {
        for (Stance[] row : stances) {
            java.util.Arrays.fill(row, Stance.PEACE);
        }
        put(NationId.CANDELIS, NationId.ORDVARG, Stance.WAR);
        revision++;
    }

    public int revision() {
        return revision;
    }

    public Stance between(NationId a, NationId b) {
        return a == b && a != NationId.NONE ? Stance.ALLIED : stances[a.ordinal()][b.ordinal()];
    }

    public void set(NationId a, NationId b, Stance stance) {
        if (a == b || a == NationId.NONE || b == NationId.NONE || stances[a.ordinal()][b.ordinal()] == stance) {
            return;
        }
        put(a, b, stance);
        revision++;
    }

    private void put(NationId a, NationId b, Stance stance) {
        stances[a.ordinal()][b.ordinal()] = stance;
        stances[b.ordinal()][a.ordinal()] = stance;
    }
}
