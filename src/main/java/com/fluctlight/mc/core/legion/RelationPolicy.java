package com.fluctlight.mc.core.legion;

/** The one rule for whom a soldier fights, spares or shields. Everyone who aims, strikes or shoots asks here. */
public final class RelationPolicy {
    public enum Relation { FRIEND, PROTECTED, NEUTRAL, HOSTILE }

    /** What else is known about the other one. */
    public enum Kind { SOLDIER, CIVILIAN, PLAYER, MONSTER, BEAST }

    /** Above this it does not raise a weapon against them, whatever the nations say. */
    public static final float SPARED = 0.15f;

    private RelationPolicy() {
    }

    /**
     * @param other    the nation of the other one; NONE for all who serve nobody
     * @param lambda   what the other one means to this soldier
     * @param provoked whether the other one has attacked this soldier or its squad just now
     */
    public static Relation of(TreatyLedger treaties, NationId own, NationId other, Kind kind, float lambda, boolean provoked) {
        TreatyLedger.Stance stance = treaties.between(own, other);
        if (own != NationId.NONE && stance == TreatyLedger.Stance.ALLIED) {
            return Relation.FRIEND;
        }
        if (kind == Kind.CIVILIAN) {
            return Relation.PROTECTED;
        }
        if (lambda > SPARED) {
            return lambda >= VisorPolicy.TRUST ? Relation.PROTECTED : Relation.NEUTRAL;
        }
        if (kind == Kind.MONSTER || provoked || stance == TreatyLedger.Stance.WAR) {
            return Relation.HOSTILE;
        }
        return Relation.NEUTRAL;
    }

    /**
     * Whether something ordered or shot under an older treaty may still do harm.
     *
     * @param ordered revision at that time
     * @param now     what the two are to each other now
     */
    public static boolean mayHarm(int ordered, int current, Relation now) {
        return ordered == current ? now != Relation.FRIEND && now != Relation.PROTECTED : now == Relation.HOSTILE;
    }
}
