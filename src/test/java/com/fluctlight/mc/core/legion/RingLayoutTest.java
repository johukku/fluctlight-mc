package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RingLayoutTest {
    private static final FormationDoctrine.Profile RING = FormationDoctrine.RING_FORMATION.profile();

    private record Post(double x, double z) {
        static Post at(double radius, double angle) {
            return new Post(radius * Math.cos(angle), radius * Math.sin(angle));
        }

        double to(Post o) {
            return Math.hypot(x - o.x, z - o.z);
        }
    }

    private interface Check {
        void on(RingLayout ring);
    }

    /** Every squad there can be, down to the last three shields. */
    private static void everyRing(Check check) {
        for (int shields = RingLayout.LEAST_SHIELDS; shields <= 9; shields++) {
            for (int halberds = 0; halberds <= 6; halberds++) {
                for (int shooters = 0; shooters <= 6; shooters++) {
                    for (int reserves = 0; reserves <= 4; reserves++) {
                        check.on(new RingLayout(RING, shields, halberds, shooters, reserves));
                    }
                }
            }
        }
    }

    private static List<Double> outside(RingLayout ring) {
        List<Double> all = new ArrayList<>();
        for (int i = 0; i < ring.shields(); i++) {
            all.add(turn(ring.shieldAngle(i)));
        }
        for (int i = 0; i < ring.halberds(); i++) {
            all.add(turn(ring.halberdAngle(i)));
        }
        all.sort(null);
        return all;
    }

    private static double turn(double angle) {
        return (angle % (2.0 * Math.PI) + 2.0 * Math.PI) % (2.0 * Math.PI);
    }

    @Test
    void theUsualSquadTakesTurnsAllAround() {
        RingLayout ring = new RingLayout(RING, 4, 4, 3, 2);
        for (int i = 0; i < 4; i++) {
            assertEquals(90.0 * i, Math.toDegrees(ring.shieldAngle(i)), 1e-9);
            assertEquals(90.0 * i + 45.0, Math.toDegrees(ring.halberdAngle(i)), 1e-9);
        }
        assertEquals(RING.halberdRowOffset(), ring.shieldRadius() - ring.halberdRadius(), 1e-9);
        assertTrue(ring.shieldRadius() < 4.0, "it is a ring and no camp: " + ring);
    }

    /** No side is open: the posts are the same angle apart, all the way around. */
    @Test
    void thereIsNoGapInIt() {
        everyRing(ring -> {
            List<Double> all = outside(ring);
            assertEquals(ring.posts(), all.size());
            for (int i = 0; i < all.size(); i++) {
                double next = i + 1 < all.size() ? all.get(i + 1) : all.getFirst() + 2.0 * Math.PI;
                assertEquals(2.0 * Math.PI / ring.posts(), next - all.get(i), 1e-9, ring.toString());
            }
        });
    }

    @Test
    void halberdsAreSpreadAmongTheShields() {
        everyRing(ring -> {
            int most = ring.halberds() == 0 ? 0 : (int) Math.ceil((double) ring.posts() / ring.halberds());
            for (int i = 0; i < ring.halberds(); i++) {
                double next = i + 1 < ring.halberds() ? ring.halberdAngle(i + 1) : ring.halberdAngle(0) + 2.0 * Math.PI;
                assertTrue(next - ring.halberdAngle(i) <= most * 2.0 * Math.PI / ring.posts() + 1e-9, "an arc without points: " + ring);
            }
        });
    }

    @Test
    void nobodyStandsOnAnyoneElse() {
        everyRing(ring -> {
            List<Post> all = new ArrayList<>();
            for (int i = 0; i < ring.shields(); i++) {
                all.add(Post.at(ring.shieldRadius(), ring.shieldAngle(i)));
            }
            for (int i = 0; i < ring.halberds(); i++) {
                all.add(Post.at(ring.halberdRadius(), ring.halberdAngle(i)));
            }
            for (int i = 0; i < ring.shooters(); i++) {
                all.add(Post.at(ring.innerRadius(), ring.shooterAngle(i)));
            }
            for (int i = 0; i < ring.reserves(); i++) {
                all.add(Post.at(ring.innerRadius(), ring.reserveAngle(i)));
            }
            for (int i = 0; i < all.size(); i++) {
                assertTrue(Double.isFinite(all.get(i).x) && Double.isFinite(all.get(i).z), ring.toString());
                for (int k = 0; k < i; k++) {
                    assertTrue(all.get(i).to(all.get(k)) >= 0.75, i + " and " + k + " are " + all.get(i).to(all.get(k)) + " apart: " + ring);
                }
            }
        });
    }

    /** Shields outside, points a little behind them, everyone else well inside; and no point is out of reach of the outside. */
    @Test
    void theRowsAreInOrder() {
        everyRing(ring -> {
            assertTrue(ring.shieldRadius() > ring.halberdRadius() && ring.halberdRadius() > ring.innerRadius(), ring.toString());
            assertTrue(LegionClass.IRONGATE_HALBERDIER.reach() - RING.halberdRowOffset() > CavalryCharge.KNOCK_RADIUS, "the horse is there first");
        });
        // From the inside a great blade gets to whoever the points have stopped in front of the shields
        RingLayout usual = new RingLayout(RING, 4, 3, 3, 2);
        double out = usual.shieldRadius() + 2.5 - usual.innerRadius();
        assertFalse(Double.isNaN(FormationDoctrine.Profile.stepOut(out, LegionClass.OBSIDIAN_CLEAVER.reach() - 0.5, RING.reserveLeashRadius())));
    }
}
