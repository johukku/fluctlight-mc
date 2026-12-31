package com.fluctlight.mc.core.legion;

/**
 * How much more the server lets itself think while many soldiers fight. The budgets of a tick are made for a world
 * with a few dozen minds; shared among six hundred they would leave everyone standing there. They grow evenly with the
 * number of soldiers, up to a ceiling that no battle exceeds, and are what they always were for everybody else.
 */
public final class BattleRelief {
    /** Up to this many soldiers nothing changes. */
    public static final int FROM = 60;
    /** So many more soldiers are worth the whole budget once again. */
    public static final int EACH = 60;

    private BattleRelief() {
    }

    public static boolean isGreatBattle(int soldiers) {
        return soldiers > FROM;
    }

    /** 1 up to {@link #FROM} soldiers, and growing without a step from there up to {@code most}. */
    public static double scale(int soldiers, double most) {
        return Math.max(1.0, Math.min(most, 1.0 + Math.max(0, soldiers - FROM) / (double) EACH));
    }

    /**
     * What a budget is with so many soldiers in the field.
     *
     * @param base    without any
     * @param most    how many times that it may become
     * @param ceiling what it never exceeds because of a battle; a budget that is larger from the start stays as it is
     */
    public static int relieved(int base, int soldiers, double most, int ceiling) {
        return Math.max(base, Math.min(ceiling, (int) Math.floor(base * scale(soldiers, most))));
    }
}
