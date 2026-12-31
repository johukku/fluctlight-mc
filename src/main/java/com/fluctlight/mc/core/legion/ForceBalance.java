package com.fluctlight.mc.core.legion;

/**
 * Who has more hands in this fight. A squad fights differently when it is many against few, and it must not change its
 * mind with every man who falls: it takes a clear difference to call it one, and a smaller one is enough to stay with it.
 */
public enum ForceBalance {
    EVEN, ADVANTAGE, DISADVANTAGE;

    /** Everyone who fights within this many blocks counts. */
    public static final double AREA = 56.0;
    /** Ticks from one count to the next. */
    public static final long COUNT_EVERY = 40L;

    public static final double ADVANTAGE_FROM = 1.25;
    public static final double ADVANTAGE_UNTIL = 1.15;
    public static final double DISADVANTAGE_FROM = 0.80;
    public static final double DISADVANTAGE_UNTIL = 0.87;
    /** Two against one is a duel with a friend at hand, and no battle: the difference has to be this many heads as well. */
    public static final int HEADS = 2;

    /**
     * What it is now, given what it was at the last count.
     *
     * @param was  null counts as {@link #EVEN}
     * @param own  how many fight on this side, whoever asks included
     * @param foes how many fight on the other. With nobody there is nothing to weigh, and it stays what it was
     */
    public static ForceBalance weigh(ForceBalance was, int own, int foes) {
        ForceBalance before = was == null ? EVEN : was;
        if (foes <= 0 || own < 0) {
            return before;
        }
        double ratio = (double) own / foes;
        if (before == ADVANTAGE && ratio >= ADVANTAGE_UNTIL || before == DISADVANTAGE && ratio <= DISADVANTAGE_UNTIL) {
            return before;
        }
        if (ratio >= ADVANTAGE_FROM && own - foes >= HEADS) {
            return ADVANTAGE;
        }
        return ratio <= DISADVANTAGE_FROM && foes - own >= HEADS ? DISADVANTAGE : EVEN;
    }
}
