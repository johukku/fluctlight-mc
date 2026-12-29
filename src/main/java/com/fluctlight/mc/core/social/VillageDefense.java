package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.mind.TacticalMind;

/** How the guardians of a village answer a cry, and whether its people run to them. */
public final class VillageDefense {
    /** How far a cry carries, and how far the guardians feel responsible. */
    public static final double EARSHOT = 16.0;
    /** A villager that sees a monster closer than this cries out. */
    public static final double WITNESS = 10.0;
    /** A monster this close to a guardian is met, whether it has done anything yet or not. */
    public static final double CONTACT = 6.0;
    /** How far someone throws. */
    public static final double THROW = 10.0;
    /** A guardian farther away than this is no refuge. */
    public static final double REFUGE = 24.0;
    private static final float STILL_STANDING = 0.25f;

    public enum Answer {
        NONE,
        /** Stands between the monster and the one it is after. */
        INTERPOSE,
        ENGAGE
    }

    private VillageDefense() {
    }

    /**
     * @param harmed  the foe has drawn blood in this village
     * @param throwsIt fights from afar
     * @param toGuard distance of the foe to the guardian
     * @param toWard  distance of the foe to the one it threatens
     */
    public static Answer decide(boolean harmed, boolean throwsIt, double toGuard, double toWard) {
        if (harmed || toGuard <= (throwsIt ? THROW : CONTACT)) {
            return Answer.ENGAGE;
        }
        return toWard <= EARSHOT ? Answer.INTERPOSE : Answer.NONE;
    }

    /** Which foe matters most: one that has drawn blood, then the one closest to someone of the village. */
    public static double urgency(boolean harmed, double toGuard, double toWard) {
        return (harmed ? 32.0 : 0.0) - toWard - 0.5 * toGuard;
    }

    /** Whether a guardian there is worth running to: near, still standing, and not behind the danger. */
    public static boolean isRefuge(double x, double z, double guardX, double guardZ, float guardHp, double dangerX, double dangerZ) {
        double dx = guardX - x;
        double dz = guardZ - z;
        return guardHp > STILL_STANDING && dx * dx + dz * dz <= REFUGE * REFUGE
                && TacticalMind.isWayOpen(x, z, guardX, guardZ, dangerX, dangerZ);
    }
}
