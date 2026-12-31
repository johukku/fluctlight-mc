package com.fluctlight.mc.core.legion;

import java.util.ArrayList;
import java.util.List;

/**
 * One side of a battle before it begins: how many squads there are, who serves in them, and where everybody stands.
 * Places are told from the middle of the line, forward toward the enemy and to the right of it.
 */
public final class BattlePlan {
    public static final int SQUAD = 12;
    /** A squad smaller than this has no hand to spare for a banner. */
    public static final int BANNER_FROM = 4;
    /** Between the middles of the two front lines, in blocks. */
    public static final double APART = 28.0;
    /** The same between two armies: their riders need more room to come about. */
    public static final double ARMIES_APART = 34.0;
    /** From so many soldiers on one side it is an army. */
    public static final int ARMY = 100;
    /** Squads side by side in one row, where there is room for no more. */
    public static final int ABREAST = 3;
    /** Where there is room for as many as one likes. More would not see each other's banners. */
    public static final int MOST_ABREAST = 12;
    /** On one side. A typing error should not be the end of the world; anything a machine can bear is less than this. */
    public static final int MOST = 1000;

    private static final double SHOULDER = 1.1;
    private static final double ELBOW = 1.3;
    private static final double STIRRUP = 2.3;
    private static final double SECOND_ROW = -1.5;
    private static final double SHOOTERS = -3.0;
    private static final double BANNER = -4.6;
    private static final double BETWEEN_SQUADS = 3.0;
    private static final double BETWEEN_ROWS = 9.0;

    /**
     * @param forward blocks toward the enemy, negative if behind the line
     * @param side    blocks to the right of whoever looks at the enemy
     */
    public record Post(LegionClass arm, double forward, double side) {
    }

    /** The first one is the officer the others follow. */
    public record Squad(List<Post> posts) {
        public Post officer() {
            return posts.getFirst();
        }
    }

    private BattlePlan() {
    }

    /**
     * How many squads stand side by side. On open ground the line is about three times as wide as it is deep, so that
     * most of an army has an enemy before it from the beginning.
     *
     * @param valley whether there is only as much room as between two slopes
     */
    public static int abreastFor(int soldiers, boolean valley) {
        int squads = (Math.max(0, soldiers) + SQUAD - 1) / SQUAD;
        return valley ? ABREAST : (int) Math.max(ABREAST, Math.min(MOST_ABREAST, Math.round(Math.sqrt(3.0 * squads))));
    }

    /** Between the middles of the two front lines, given how many the larger side has. */
    public static double apartFor(int soldiers) {
        return soldiers >= ARMY ? ARMIES_APART : APART;
    }

    public static List<Squad> of(NationId nation, int soldiers) {
        return of(nation, soldiers, ABREAST);
    }

    /**
     * @param abreast how many squads fit beside each other; the others stand behind them
     */
    public static List<Squad> of(NationId nation, int soldiers, int abreast) {
        int left = Math.max(0, soldiers);
        int squads = (left + SQUAD - 1) / SQUAD;
        int row = Math.max(1, abreast);
        List<Squad> out = new ArrayList<>();
        double forward = 0.0;
        for (int first = 0; first < squads; first += row) {
            List<List<Post>> beside = new ArrayList<>();
            double width = -BETWEEN_SQUADS;
            for (int i = first; i < Math.min(squads, first + row); i++) {
                int size = (left + squads - i - 1) / (squads - i); // the first ones are the fuller ones
                left -= size;
                List<Post> squad = squad(nation, size);
                beside.add(squad);
                width += widthOf(squad) + BETWEEN_SQUADS;
            }
            double from = -width / 2.0;
            for (List<Post> squad : beside) {
                double half = widthOf(squad) / 2.0;
                out.add(moved(squad, forward, from + half));
                from += 2.0 * half + BETWEEN_SQUADS;
            }
            forward -= BETWEEN_ROWS;
        }
        return out;
    }

    // ---- One squad ------------------------------------------------------------------------------------

    private static List<Post> squad(NationId nation, int size) {
        return nation == NationId.ORDVARG ? black(size) : white(size);
    }

    /** Shields in front, bows behind them, horses on both wings. */
    private static List<Post> white(int size) {
        int banner = size >= BANNER_FROM ? 1 : 0;
        int lancers = Math.max(1, Math.round(size / 4.0f));
        int shields = Math.min(size - banner - lancers, Math.round(size / 3.0f));
        int archers = size - banner - lancers - shields;
        double half = Math.max(halfOf(shields, SHOULDER), halfOf(archers, ELBOW));
        List<Post> posts = new ArrayList<>();
        for (int i = 0; i < lancers; i++) {
            double out = lancers == size ? 0.0 : half + STIRRUP * (i / 2 + 1);
            posts.add(new Post(LegionClass.LAMPBEARER_LANCER, 0.0, i % 2 == 0 ? out : -out));
        }
        row(posts, LegionClass.VIGIL_SHIELD, shields, SHOULDER, 0.0);
        row(posts, LegionClass.BELL_ARCHER, archers, ELBOW, SHOOTERS);
        row(posts, LegionClass.STANDARD_BEARER, banner, ELBOW, BANNER);
        return posts;
    }

    /** The wall, points and great blades right behind it, the crossbows last. */
    private static List<Post> black(int size) {
        int banner = size >= BANNER_FROM ? 1 : 0;
        int shields = Math.max(1, Math.round(size / 3.0f));
        int halberds = Math.min(size - banner - shields, Math.round(size / 4.0f));
        int cleavers = Math.min(size - banner - shields - halberds, Math.round(size / 6.0f));
        int bolts = size - banner - shields - halberds - cleavers;
        List<Post> posts = new ArrayList<>();
        row(posts, LegionClass.OBSIDIAN_VANGUARD, shields, SHOULDER, 0.0);
        // The great blades on the outside, where they have room to swing
        double half = halfOf(halberds, ELBOW);
        row(posts, LegionClass.IRONGATE_HALBERDIER, halberds, ELBOW, SECOND_ROW);
        for (int i = 0; i < cleavers; i++) {
            double out = half + 1.8 * (i / 2 + 1);
            posts.add(new Post(LegionClass.OBSIDIAN_CLEAVER, SECOND_ROW, i % 2 == 0 ? out : -out));
        }
        row(posts, LegionClass.SILENT_VOLLEY, bolts, ELBOW, SHOOTERS);
        row(posts, LegionClass.STANDARD_BEARER, banner, ELBOW, BANNER);
        return posts;
    }

    private static void row(List<Post> posts, LegionClass arm, int count, double apart, double forward) {
        for (int i = 0; i < count; i++) {
            posts.add(new Post(arm, forward, (i - (count - 1) / 2.0) * apart));
        }
    }

    private static double halfOf(int count, double apart) {
        return Math.max(0, count - 1) / 2.0 * apart;
    }

    /** The wings are never even; what counts is the longer one. */
    private static double widthOf(List<Post> squad) {
        double half = 0.0;
        for (Post p : squad) {
            half = Math.max(half, Math.abs(p.side));
        }
        return 2.0 * half;
    }

    private static Squad moved(List<Post> squad, double forward, double side) {
        List<Post> out = new ArrayList<>(squad.size());
        for (Post p : squad) {
            out.add(new Post(p.arm, p.forward + forward, p.side + side));
        }
        return new Squad(List.copyOf(out));
    }
}
