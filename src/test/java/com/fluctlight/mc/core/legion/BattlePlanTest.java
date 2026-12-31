package com.fluctlight.mc.core.legion;

import com.fluctlight.mc.core.legion.BattlePlan.Post;
import com.fluctlight.mc.core.legion.BattlePlan.Squad;
import com.fluctlight.mc.core.social.CollectiveKind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattlePlanTest {
    private static final NationId[] BOTH = {NationId.CANDELIS, NationId.ORDVARG};

    private static int count(Squad squad, LegionClass arm) {
        return (int) squad.posts().stream().filter(p -> p.arm() == arm).count();
    }

    private static double distance(Post a, Post b) {
        return Math.hypot(a.forward() - b.forward(), a.side() - b.side());
    }

    @Test
    void anArmyIsNotCutDown() {
        assertEquals(CollectiveKind.SQUAD.maxMembers(), BattlePlan.SQUAD);
        assertTrue(BattlePlan.MOST >= 300);
        for (NationId nation : BOTH) {
            for (int n : new int[]{61, 100, 300, BattlePlan.MOST}) {
                List<Squad> squads = BattlePlan.of(nation, n, BattlePlan.abreastFor(n, false));
                assertEquals(n, squads.stream().mapToInt(s -> s.posts().size()).sum(), nation + " " + n);
            }
        }
    }

    @Test
    void theFrontGrowsWithTheArmy() {
        for (int n : new int[]{0, 1, 12, 30, 36}) {
            assertEquals(3, BattlePlan.abreastFor(n, false), "" + n);
        }
        int wide = BattlePlan.abreastFor(300, false);
        assertTrue(wide >= 7 && wide <= 9, "300 stand " + wide + " abreast");
        int before = 0;
        for (int n = 0; n <= BattlePlan.MOST; n++) {
            assertEquals(3, BattlePlan.abreastFor(n, true), "there is no room for more in the valley");
            int now = BattlePlan.abreastFor(n, false);
            assertTrue(now >= before && now <= BattlePlan.MOST_ABREAST, "" + n);
            before = now;
        }
        assertEquals(BattlePlan.APART, BattlePlan.apartFor(99));
        assertTrue(BattlePlan.apartFor(100) > BattlePlan.APART && BattlePlan.apartFor(300) <= 40.0);
    }

    /** Wide rather than deep: the last row is not much farther from the enemy than the two lines are from each other. */
    @Test
    void threeHundredAreWideAndNotDeep() {
        for (NationId nation : BOTH) {
            List<Post> all = new ArrayList<>();
            BattlePlan.of(nation, 300, BattlePlan.abreastFor(300, false)).forEach(s -> all.addAll(s.posts()));
            double deep = all.stream().mapToDouble(p -> -p.forward()).max().orElseThrow();
            double wide = all.stream().mapToDouble(Post::side).max().orElseThrow() - all.stream().mapToDouble(Post::side).min().orElseThrow();
            assertTrue(deep <= 32.0 && wide > 2.0 * deep, nation + ": " + wide + " wide, " + deep + " deep");
            for (int i = 0; i < all.size(); i++) {
                for (int j = i + 1; j < all.size(); j++) {
                    assertTrue(distance(all.get(i), all.get(j)) >= 1.0, nation + ": " + all.get(i) + " and " + all.get(j));
                }
            }
        }
    }

    @Test
    void everyNumberMakesWholeSquads() {
        for (NationId nation : BOTH) {
            assertTrue(BattlePlan.of(nation, 0).isEmpty());
            for (int n = 1; n <= 60; n++) {
                String what = nation + " " + n;
                List<Squad> squads = BattlePlan.of(nation, n);
                assertEquals((n + 11) / 12, squads.size(), what);
                assertEquals(n, squads.stream().mapToInt(s -> s.posts().size()).sum(), what);
                for (Squad squad : squads) {
                    assertTrue(squad.posts().size() <= BattlePlan.SQUAD, what);
                    assertTrue(squad.officer().arm().officer(), what + " led by " + squad.officer().arm());
                    assertEquals(squad.posts().size() >= BattlePlan.BANNER_FROM ? 1 : 0, count(squad, LegionClass.STANDARD_BEARER), what);
                    for (Post p : squad.posts()) {
                        assertTrue(p.arm() == LegionClass.STANDARD_BEARER || p.arm().nation() == nation, what + " " + p.arm());
                    }
                }
            }
        }
    }

    @Test
    void aFullSquadHasEverything() {
        Squad white = BattlePlan.of(NationId.CANDELIS, 12).getFirst();
        assertEquals(3, count(white, LegionClass.LAMPBEARER_LANCER));
        assertEquals(4, count(white, LegionClass.VIGIL_SHIELD));
        assertEquals(4, count(white, LegionClass.BELL_ARCHER));
        Squad black = BattlePlan.of(NationId.ORDVARG, 12).getFirst();
        assertEquals(4, count(black, LegionClass.OBSIDIAN_VANGUARD));
        assertEquals(3, count(black, LegionClass.IRONGATE_HALBERDIER));
        assertEquals(2, count(black, LegionClass.OBSIDIAN_CLEAVER));
        assertEquals(2, count(black, LegionClass.SILENT_VOLLEY));
    }

    @Test
    void everybodyHasRoomAndNobodyIsLost() {
        for (NationId nation : BOTH) {
            for (int abreast = 1; abreast <= BattlePlan.ABREAST; abreast++) {
                for (int n = 1; n <= 60; n++) {
                    String what = nation + " " + n + " by " + abreast;
                    List<Squad> squads = BattlePlan.of(nation, n, abreast);
                    List<Post> all = new ArrayList<>();
                    for (Squad squad : squads) {
                        for (Post p : squad.posts()) {
                            assertTrue(distance(p, squad.officer()) < CollectiveKind.SQUAD.joinRadius(), what + " " + p);
                        }
                        all.addAll(squad.posts());
                    }
                    for (int i = 0; i < all.size(); i++) {
                        for (int j = i + 1; j < all.size(); j++) {
                            boolean horse = all.get(i).arm().mounted() || all.get(j).arm().mounted();
                            double d = distance(all.get(i), all.get(j));
                            assertTrue(d >= (horse ? 2.2 : 1.0), what + ": " + all.get(i) + " and " + all.get(j));
                        }
                    }
                }
            }
        }
    }

    /** Shields before shooters, the banner behind everyone; and the line is as long to the left as to the right. */
    @Test
    void theLineIsDrawnUpInOrder() {
        for (NationId nation : BOTH) {
            for (int n : new int[]{12, 30, 36}) {
                double left = 0.0;
                double right = 0.0;
                for (Squad squad : BattlePlan.of(nation, n)) {
                    double shields = Double.POSITIVE_INFINITY;
                    double shooters = Double.NEGATIVE_INFINITY;
                    double lastShooter = Double.POSITIVE_INFINITY;
                    double banner = Double.NaN;
                    for (Post p : squad.posts()) {
                        assertTrue(p.forward() <= 0.0);
                        left = Math.min(left, p.side());
                        right = Math.max(right, p.side());
                        if (p.arm().carriesShield()) {
                            shields = Math.min(shields, p.forward());
                        } else if (p.arm().shoots()) {
                            shooters = Math.max(shooters, p.forward());
                            lastShooter = Math.min(lastShooter, p.forward());
                        } else if (p.arm() == LegionClass.STANDARD_BEARER) {
                            banner = p.forward();
                        }
                    }
                    assertTrue(shooters < shields, nation + " " + n);
                    assertTrue(banner < lastShooter, nation + " " + n);
                }
                assertTrue(Math.abs(left + right) < 6.0, nation + " " + n + " from " + left + " to " + right);
            }
        }
    }
}
