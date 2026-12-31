package com.fluctlight.mc.core.legion;

import com.fluctlight.mc.core.legion.FormationDoctrine.Profile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class FormationDoctrineTest {
    private static final Profile CAVALRY = FormationDoctrine.ANTI_CAVALRY.profile();
    /** Half a body, the bolt, and what a drilled shooter is off by: the lane the shooters ask for. */
    private static final double LANE = 0.72;

    // ---- The doctrines --------------------------------------------------------------------------------

    @Test
    void everySquadIsDrilledAgainstHorses() {
        assertSame(FormationDoctrine.ANTI_CAVALRY, FormationDoctrine.DEFAULT);
        assertFalse(FormationDoctrine.DEFAULT.isReserved());
        assertArrayEquals(new FormationDoctrine[]{FormationDoctrine.ANTI_CAVALRY, FormationDoctrine.ANTI_CHAMPION, FormationDoctrine.OPEN_LINE,
                        FormationDoctrine.RING_FORMATION, FormationDoctrine.DEFEAT_IN_DETAIL},
                FormationDoctrine.values());
    }

    @Test
    void againstHorsesItStandsCloseAndStaysThere() {
        assertTrue(CAVALRY.frontSpacing() <= 1.1, "a horse fits between them");
        assertTrue(CAVALRY.frontPursuitLeash() <= 1.0, "shields run after horses");
        assertTrue(CAVALRY.reserveLeashRadius() >= 4.5 && CAVALRY.reserveLeashRadius() <= 5.5);
        // The points stop a horse before it is among the shields
        double pointsBeforeTheWall = LegionClass.IRONGATE_HALBERDIER.reach() - CAVALRY.halberdRowOffset();
        assertTrue(pointsBeforeTheWall > CavalryCharge.KNOCK_RADIUS, "the horse is there first: " + pointsBeforeTheWall);
        // Down in time even for a horse at full gallop
        double way = CAVALRY.braceTriggerDistance() - LegionClass.IRONGATE_HALBERDIER.reach();
        assertTrue(way / CavalryCharge.TOP_SPEED > CavalryCharge.BRACE_SET + 4L, "too late: " + way);
        assertTrue(CAVALRY.bracesAt(14.0) && !CAVALRY.bracesAt(14.1) && !CAVALRY.bracesAt(Double.NaN));
    }

    /** Specified, reachable for whoever builds on it, and chosen by nothing. */
    @Test
    void theOneAgainstAChampionIsWrittenDownAndNotInUse() {
        for (FormationDoctrine d : FormationDoctrine.values()) {
            assertEquals(d == FormationDoctrine.ANTI_CHAMPION, d.isReserved(), d.name());
        }
        Profile champion = FormationDoctrine.ANTI_CHAMPION.profile();
        assertTrue(champion.frontSpacing() > 2.0 * CAVALRY.frontSpacing(), "one blow takes several of them");
        assertTrue(champion.shooterRowOffset() > 2.0 * CAVALRY.shooterRowOffset());
        assertTrue(champion.reserveLeashRadius() > CAVALRY.reserveLeashRadius());
        assertTrue(champion.flankAdvance() > 0.0 && champion.kitingDistance() > 0.0);
        assertEquals(0.0, CAVALRY.flankAdvance());
        assertEquals(0.0, CAVALRY.kitingDistance());
    }

    @Test
    void theNumbersDecideWhatItDoes() {
        for (int shields = 0; shields <= 6; shields++) {
            assertSame(FormationDoctrine.ANTI_CAVALRY, FormationDoctrine.against(ForceBalance.EVEN, shields));
            assertSame(FormationDoctrine.DEFEAT_IN_DETAIL, FormationDoctrine.against(ForceBalance.DISADVANTAGE, shields));
            assertSame(shields >= 3 ? FormationDoctrine.RING_FORMATION : FormationDoctrine.ANTI_CAVALRY,
                    FormationDoctrine.against(ForceBalance.ADVANTAGE, shields), shields + " shields");
            for (ForceBalance balance : ForceBalance.values()) {
                assertFalse(FormationDoctrine.against(balance, shields).isReserved(), "nobody has asked for that one yet");
            }
        }
    }

    @Test
    void aRingLetsNobodyGoAndFewAgainstManyGoFar() {
        Profile ring = FormationDoctrine.RING_FORMATION.profile();
        Profile detail = FormationDoctrine.DEFEAT_IN_DETAIL.profile();
        assertTrue(ring.frontPursuitLeash() <= CAVALRY.frontPursuitLeash() && ring.reserveLeashRadius() <= CAVALRY.reserveLeashRadius());
        assertTrue(detail.reserveLeashRadius() >= 2.0 * CAVALRY.reserveLeashRadius());
        assertTrue(detail.frontPursuitLeash() <= 1.0, "the shields are what the others come back to");
        assertTrue(ring.bracesAt(14.0) && detail.bracesAt(14.0));
    }

    @ParameterizedTest
    @EnumSource(FormationDoctrine.class)
    void volleysLeaveTimeToCloseTheWallAndToReload(FormationDoctrine doctrine) {
        Profile p = doctrine.profile();
        assertSame(p, doctrine.profile());
        assertFalse(p.isVolleyDue(0L) || p.isVolleyDue(VolleyDrill.CLOSES_AT) || p.isVolleyDue(p.volleyCadenceTicks() - 1L));
        assertTrue(p.isVolleyDue(p.volleyCadenceTicks()) && p.isVolleyDue(-1L));
        assertTrue(p.volleyCadenceTicks() >= VolleyDrill.shotAt(VolleyDrill.RANKS - 1) + 50L, "the last rank is still loading");
    }

    @Test
    void nonsenseIsNoProfile() {
        assertDoesNotThrow(() -> new Profile(1.0, 1.0, 2.0, 5.0, 1.0, 90L, 12.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(0.5, 1.0, 2.0, 5.0, 1.0, 90L, 12.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(Double.NaN, 1.0, 2.0, 5.0, 1.0, 90L, 12.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1.0, 0.0, 2.0, 5.0, 1.0, 90L, 12.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1.0, 2.0, 2.0, 5.0, 1.0, 90L, 12.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1.0, 1.0, 2.0, 0.5, 1.0, 90L, 12.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1.0, 1.0, 2.0, 5.0, -1.0, 90L, 12.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1.0, 1.0, 2.0, 5.0, 1.0, VolleyDrill.CLOSES_AT, 12.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1.0, 1.0, 2.0, 5.0, 1.0, 90L, 0.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1.0, 1.0, 2.0, 5.0, 1.0, 90L, Double.POSITIVE_INFINITY, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1.0, 1.0, 2.0, 5.0, 1.0, 90L, 12.0, -1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Profile(1.0, 1.0, 2.0, 5.0, 1.0, 90L, 12.0, 0.0, Double.NaN));
    }

    @Test
    void nobodyStepsFartherThanTheLeash() {
        assertEquals(0.0, Profile.stepOut(2.0, 2.6, 0.8));
        assertEquals(0.5, Profile.stepOut(3.1, 2.6, 0.8), 1e-9);
        assertEquals(0.8, Profile.stepOut(3.4, 2.6, 0.8), 1e-9);
        assertTrue(Double.isNaN(Profile.stepOut(3.5, 2.6, 0.8)));
        assertTrue(Double.isNaN(Profile.stepOut(2.7, 2.6, 0.0)), "a leash of nothing");
        assertTrue(Double.isNaN(Profile.stepOut(Double.NaN, 2.6, 5.0)));
    }

    // ---- The places -----------------------------------------------------------------------------------

    @Test
    void theUsualSquadStandsInFourRanks() {
        FormationLayout line = new FormationLayout(CAVALRY, 4, 3, 3, 2, true);
        assertPlaces(new double[]{-1.5, -0.5, 0.5, 1.5}, line::shieldSide);
        assertPlaces(new double[]{-1.0, 1.0, 2.0}, line::halberdSide);
        assertPlaces(new double[]{-3.65, 0.0, 3.65}, line::shooterSide);
        assertPlaces(new double[]{-5.15, 5.15}, line::reserveSide);
        assertEquals(CAVALRY.shooterRowOffset(), line.depth());
        // Whoever the points stop anywhere before the wall is within reach of a great blade
        double toTheMiddle = Math.hypot(line.reserveSide(1), CAVALRY.halberdRowOffset() + 2.5);
        assertFalse(Double.isNaN(Profile.stepOut(toTheMiddle, LegionClass.OBSIDIAN_CLEAVER.reach() - 0.5, CAVALRY.reserveLeashRadius())));
    }

    private static void assertPlaces(double[] wanted, java.util.function.IntToDoubleFunction side) {
        for (int i = 0; i < wanted.length; i++) {
            assertEquals(wanted[i], side.applyAsDouble(i), 1e-9, "place " + i);
        }
    }

    /** Whatever is left of a squad: everyone has a place, from left to right, and nobody stands in another one's way. */
    @ParameterizedTest
    @EnumSource(FormationDoctrine.class)
    void nobodyStandsInALaneOfFire(FormationDoctrine doctrine) {
        Profile p = doctrine.profile();
        for (int shields = 1; shields <= 6; shields++) {
            for (int halberds = 0; halberds <= 4; halberds++) {
                for (int shooters = 0; shooters <= 5; shooters++) {
                    for (int reserves = 0; reserves <= 3; reserves++) {
                        for (boolean opens : new boolean[]{true, false}) {
                            FormationLayout line = new FormationLayout(p, shields, halberds, shooters, reserves, opens);
                            String all = line.toString();
                            assertAscending(halberds, line::halberdSide, all);
                            assertAscending(shooters, line::shooterSide, all);
                            assertAscending(reserves, line::reserveSide, all);
                            for (int s = 0; s < shooters; s++) {
                                assertLaneIsFree(line, s, all);
                            }
                            for (int r = 0; r < reserves; r++) {
                                for (int s = 0; s < shooters; s++) {
                                    assertTrue(Math.abs(line.reserveSide(r) - line.shooterSide(s)) > LANE, all);
                                }
                                assertTrue(Math.abs(line.reserveSide(r)) > line.shieldSide(shields - 1), all);
                            }
                        }
                    }
                }
            }
        }
    }

    private static void assertAscending(int count, java.util.function.IntToDoubleFunction side, String all) {
        for (int i = 1; i < count; i++) {
            assertTrue(side.applyAsDouble(i) - side.applyAsDouble(i - 1) >= 1.0 - 1e-9, all);
        }
    }

    /** At someone eleven blocks before the middle of the wall. */
    private static void assertLaneIsFree(FormationLayout line, int shooter, String all) {
        double from = line.shooterSide(shooter);
        double back = line.profile().shooterRowOffset();
        double slant = Math.cos(Math.atan2(from, back + 11.0));
        double atWall = from * 11.0 / (back + 11.0);
        double atPoints = from * (11.0 + line.profile().halberdRowOffset()) / (back + 11.0);
        for (int i = 0; i < line.shields(); i++) {
            double step = !line.opens() ? 0.0 : i < line.shields() / 2 ? -VolleyDrill.HALF_STEP : VolleyDrill.HALF_STEP;
            double off = Math.abs(line.shieldSide(i) + step - atWall) * slant;
            assertTrue(off >= LANE, "shooter " + shooter + " looks at shield " + i + ", " + off + ": " + all);
        }
        for (int i = 0; i < line.halberds(); i++) {
            double off = Math.abs(line.halberdSide(i) - atPoints) * slant;
            assertTrue(off >= LANE, "shooter " + shooter + " looks at halberd " + i + ", " + off + ": " + all);
        }
    }

    @Test
    void withoutShootersTheHalberdsStandBetweenTheShields() {
        for (int shields = 1; shields <= 6; shields++) {
            for (int halberds = 1; halberds <= 4; halberds++) {
                FormationLayout line = new FormationLayout(CAVALRY, shields, halberds, 0, 0, true);
                for (int h = 0; h < halberds; h++) {
                    for (int s = 0; s < shields; s++) {
                        assertTrue(Math.abs(line.halberdSide(h) - line.shieldSide(s)) >= CAVALRY.frontSpacing() / 2.0 - 1e-9, line.toString());
                    }
                }
                assertEquals(CAVALRY.halberdRowOffset(), line.depth());
            }
        }
        assertEquals(0.0, new FormationLayout(CAVALRY, 3, 0, 0, 0, true).depth());
    }
}
