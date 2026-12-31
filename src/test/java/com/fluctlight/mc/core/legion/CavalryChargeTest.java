package com.fluctlight.mc.core.legion;

import com.fluctlight.mc.core.legion.CavalryCharge.Contact;
import com.fluctlight.mc.core.legion.CavalryCharge.Stage;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CavalryChargeTest {
    private static final double FAST = CavalryCharge.TOP_SPEED;

    /** Goes on with an open lane and enemies ahead until it reaches the stage, and tells when that was. */
    private static long until(CavalryCharge charge, Stage wanted, long from) {
        for (long t = from; t < from + 2000L; t++) {
            if (charge.step(t, true, true, true, 5.0) == wanted) {
                return t;
            }
        }
        return fail("never came to " + wanted);
    }

    private static CavalryCharge galloping(long[] now) {
        CavalryCharge charge = new CavalryCharge();
        assertTrue(charge.begin(0L));
        now[0] = until(charge, Stage.GALLOP, 0L);
        return charge;
    }

    @Test
    void aChargeGoesThroughItsStagesInOrder() {
        CavalryCharge charge = new CavalryCharge();
        assertTrue(charge.begin(100L));
        List<Stage> seen = new ArrayList<>(List.of(charge.stage()));
        List<Long> at = new ArrayList<>(List.of(100L));
        boolean struck = false;
        for (long t = 100L; t < 700L && charge.stage() != Stage.IDLE; t++) {
            Stage stage = charge.step(t, true, true, true, stageIsOut(charge) ? 25.0 : 5.0);
            if (stage == Stage.GALLOP && !struck && charge.stageAge(t) == 50L) {
                struck = true;
                assertEquals(Contact.IMPALE, charge.meet(t, FAST, false));
                stage = charge.stage();
            }
            if (stage != seen.get(seen.size() - 1)) {
                seen.add(stage);
                at.add(t);
            }
        }
        assertEquals(List.of(Stage.FORM, Stage.VISOR, Stage.TROT, Stage.GALLOP, Stage.IMPACT, Stage.BREAKTHROUGH, Stage.REFORM, Stage.IDLE), seen);
        assertEquals(List.of(100L, 100L, 130L, 150L, 200L, 206L, 207L, 267L), at);
    }

    private static boolean stageIsOut(CavalryCharge charge) {
        return charge.stage() == Stage.BREAKTHROUGH;
    }

    @Test
    void itWaitsForTheSlowestButNotForever() {
        CavalryCharge charge = new CavalryCharge();
        charge.begin(0L);
        for (long t = 0L; t < CavalryCharge.FORM_MAX; t++) {
            assertEquals(Stage.FORM, charge.step(t, false, true, true, 40.0));
        }
        assertEquals(Stage.VISOR, charge.step(CavalryCharge.FORM_MAX, false, true, true, 40.0));
    }

    @Test
    void visorsAreDownThirtyTicksBeforeTheFirstStep() {
        CavalryCharge charge = new CavalryCharge();
        charge.begin(0L);
        long down = until(charge, Stage.VISOR, 0L);
        long t = down;
        while (charge.paceWanted(t) == 0.0) {
            charge.step(++t, true, true, true, 40.0);
        }
        assertEquals(30L, t - down);
    }

    @Test
    void paceOnlyGrowsUpToTwelvePointFourMetersASecond() {
        CavalryCharge charge = new CavalryCharge();
        charge.begin(0L);
        double before = 0.0;
        for (long t = 0L; t < 130L; t++) {
            charge.step(t, true, true, true, 40.0);
            double pace = charge.paceWanted(t);
            assertTrue(pace >= before && pace - before < 0.03, "leap at " + t);
            before = pace;
        }
        assertEquals(12.4, before * 20.0, 1e-9);
    }

    @Test
    void whoStrikesEarlyGoesOnGatheringSpeed() {
        long[] now = new long[1];
        CavalryCharge charge = galloping(now);
        long t = now[0] + 15L;
        charge.step(t, true, true, true, 2.0);
        double before = charge.paceWanted(t);
        assertEquals(Contact.IMPALE, charge.meet(t, before, false));
        for (; charge.stage() != Stage.REFORM; t++) {
            assertTrue(Math.abs(charge.paceWanted(t) - before) < 0.03, "leap at " + t);
            before = charge.paceWanted(t);
            charge.step(t + 1L, true, true, true, 5.0);
        }
        assertEquals(CavalryCharge.TOP_SPEED, before, 1e-9);
    }

    @Test
    void thePointIsForTheFirstAndTheShaftForTheRest() {
        long[] now = new long[1];
        CavalryCharge charge = galloping(now);
        long t = now[0] + CavalryCharge.GALLOP_RAMP;
        assertFalse(charge.hasPierced());
        assertEquals(Contact.IMPALE, charge.meet(t, FAST, false));
        assertTrue(charge.hasPierced());
        assertEquals(Stage.IMPACT, charge.stage());
        for (int i = 0; i < 20; i++) {
            assertEquals(Contact.SWEEP, charge.meet(t + i, FAST, false));
            charge.step(t + i, true, true, true, 3.0);
            assertTrue(charge.paceWanted(t + i) > CavalryCharge.PIERCING_SPEED, "nobody stops for a blow");
            assertFalse(charge.isLanceSpent(), "it goes through them whole");
        }
        assertEquals(Stage.BREAKTHROUGH, charge.stage());
    }

    @Test
    void withoutALanceThereIsOnlyTheHorse() {
        long[] now = new long[1];
        CavalryCharge charge = galloping(now);
        charge.setLanceSpent(true);
        assertEquals(Contact.KNOCK_DOWN, charge.meet(now[0], FAST, false));
        assertEquals(Stage.GALLOP, charge.stage());
        assertEquals(0.0f, CavalryCharge.damageOf(Contact.KNOCK_DOWN, FAST));
        assertEquals(0.0f, CavalryCharge.damageOf(Contact.HALTED, FAST));
        assertEquals(CavalryCharge.LANCE_DAMAGE, CavalryCharge.damageOf(Contact.IMPALE, FAST));
        assertEquals(CavalryCharge.LANCE_DAMAGE * CavalryCharge.SWEEP_SHARE, CavalryCharge.damageOf(Contact.SWEEP, FAST));
        assertEquals(0.0f, CavalryCharge.damageOf(Contact.SWEEP, CavalryCharge.PIERCING_SPEED - 0.001));
    }

    @Test
    void theShaftNeedsNoThrustBeforeIt() {
        CavalryCharge idle = new CavalryCharge();
        assertEquals(Contact.NONE, idle.sweep(FAST));
        long[] now = new long[1];
        CavalryCharge charge = galloping(now);
        for (int i = 0; i < 3; i++) {
            assertEquals(Contact.SWEEP, charge.sweep(FAST));
        }
        assertEquals(Contact.NONE, charge.sweep(CavalryCharge.PIERCING_SPEED - 0.001));
        assertFalse(charge.hasPierced(), "the point is still there for whoever stands in the way");
        assertEquals(Stage.GALLOP, charge.stage());
        assertEquals(Contact.IMPALE, charge.meet(now[0], FAST, false));
        assertEquals(Contact.SWEEP, charge.sweep(FAST));
        charge.halt(now[0] + 1L);
        assertEquals(Contact.NONE, charge.sweep(FAST), "a broken one sweeps nobody");
    }

    @Test
    void aSweepFindsWhoeverIsOnItsSide() {
        for (int side = -1; side <= 1; side += 2) {
            for (double out : new double[]{1.0, 2.5, 4.0}) {
                assertTrue(CavalryCharge.isSwept(side, 0.0, out * side, 0.0), out + " to " + side);
                assertFalse(CavalryCharge.isSwept(side, 0.0, -out * side, 0.0), out + " on the other side of " + side);
            }
            assertTrue(CavalryCharge.isSwept(side, 3.0, 2.0 * side, 0.0) && CavalryCharge.isSwept(side, -1.0, 2.0 * side, 0.0));
            assertTrue(CavalryCharge.isSwept(side, 3.0, 0.0, 0.0), "straight ahead is on every side");
            assertFalse(CavalryCharge.isSwept(side, -3.5, 0.5 * side, 0.0), "behind the horse");
            assertFalse(CavalryCharge.isSwept(side, 0.0, 4.4 * side, 0.0), "too far");
            assertTrue(CavalryCharge.isSwept(side, 0.0, 4.4 * side, 0.5), "a broad one is nearer");
        }
        assertFalse(CavalryCharge.isSwept(0, 1.0, 1.0, 0.0));
        assertTrue(CavalryCharge.SWEEP_REACH >= 3.8 && CavalryCharge.SWEEP_REACH <= 4.4);
    }

    @Test
    void itGoesToWhereMoreOfThemAre() {
        assertEquals(1, CavalryCharge.sweepSide(3, 1, -2.0));
        assertEquals(-1, CavalryCharge.sweepSide(1, 2, 2.0));
        assertEquals(1, CavalryCharge.sweepSide(2, 2, 0.0));
        assertEquals(1, CavalryCharge.sweepSide(1, 1, 0.4));
        assertEquals(-1, CavalryCharge.sweepSide(1, 1, -0.4));
    }

    @Test
    void theHorseWeighsMoreOnAShieldTheFasterItIs() {
        assertEquals(0.0f, CavalryCharge.trampleDamage(CavalryCharge.PIERCING_SPEED - 0.001, true));
        assertEquals(0.0f, CavalryCharge.trampleDamage(Double.NaN, true));
        float before = 0.0f;
        for (double v = CavalryCharge.PIERCING_SPEED; v <= FAST; v += 0.02) {
            float shield = CavalryCharge.trampleDamage(v, true);
            assertTrue(shield > before && shield > CavalryCharge.trampleDamage(v, false), "at " + v);
            before = shield;
        }
        assertEquals(CavalryCharge.TRAMPLE_SHIELD_DAMAGE, CavalryCharge.trampleDamage(FAST * 2.0, true));
        assertEquals(CavalryCharge.TRAMPLE_DAMAGE, CavalryCharge.trampleDamage(FAST, false));
        assertTrue(CavalryCharge.TRAMPLE_SHIELD_DAMAGE < CavalryCharge.LANCE_DAMAGE, "the lance is still the lance");
    }

    @Test
    void theSameLanceRidesAgainAndAgain() {
        CavalryCharge charge = new CavalryCharge();
        long t = 0L;
        for (int pass = 1; pass < CavalryCharge.MAX_CHARGES; pass++) {
            assertTrue(charge.begin(t), "pass " + pass);
            assertFalse(charge.hasPierced(), "every pass has a first one of its own");
            t = until(charge, Stage.GALLOP, t) + CavalryCharge.GALLOP_RAMP;
            assertEquals(Contact.IMPALE, charge.meet(t, FAST, false));
            assertEquals(Contact.SWEEP, charge.meet(t + 1L, FAST, false));
            long out = until(charge, Stage.REFORM, t);
            t = until(charge, Stage.IDLE, out);
            assertEquals(CavalryCharge.REFORM_TICKS, t - out);
            assertFalse(charge.isLanceSpent() || charge.isDrawing(t), "no sword between two passes");
        }
        assertTrue(CavalryCharge.REFORM_TICKS >= 55L && CavalryCharge.REFORM_TICKS <= 70L);
        assertTrue(CavalryCharge.CLEAR_DISTANCE >= 16.0 && CavalryCharge.CLEAR_DISTANCE <= 22.0);
    }

    @Test
    void tooSlowMeansNothingHappens() {
        long[] now = new long[1];
        CavalryCharge charge = galloping(now);
        assertEquals(Contact.NONE, charge.meet(now[0], CavalryCharge.PIERCING_SPEED - 0.001, false));
        assertEquals(Contact.NONE, charge.meet(now[0], Double.NaN, false));
        assertFalse(charge.isLanceSpent());
        assertEquals(Stage.GALLOP, charge.stage());
        assertEquals(0.0f, CavalryCharge.lanceDamage(CavalryCharge.PIERCING_SPEED - 0.001));
        assertEquals(0.0f, CavalryCharge.lanceDamage(Double.NaN));
        assertEquals(CavalryCharge.LANCE_DAMAGE / 2.0f * 1.2f, CavalryCharge.lanceDamage(FAST * 0.6), 1e-4f);
        assertEquals(CavalryCharge.LANCE_DAMAGE, CavalryCharge.lanceDamage(FAST * 3.0));
    }

    @Test
    void nobodyIsStruckBeforeTheHorseMovesOrAfterTheCharge() {
        CavalryCharge charge = new CavalryCharge();
        assertEquals(Contact.NONE, charge.meet(0L, FAST, false));
        charge.begin(0L);
        assertEquals(Contact.NONE, charge.meet(0L, FAST, true));
        charge.breakOff(1L);
        assertEquals(Contact.NONE, charge.meet(1L, FAST, false));
        assertEquals(Stage.REFORM, charge.stage());
    }

    @Test
    void aHalberdStopsWhatComesWithinTwentyFiveDegrees() {
        for (int facing = 0; facing < 360; facing += 15) {
            double fx = Math.cos(Math.toRadians(facing)) * 3.0;
            double fz = Math.sin(Math.toRadians(facing)) * 3.0;
            for (int side = -1; side <= 1; side += 2) {
                assertTrue(braced(true, fx, fz, facing + side * 25.0), "at the edge, facing " + facing);
                assertFalse(braced(true, fx, fz, facing + side * 25.1), "past the edge, facing " + facing);
            }
            assertTrue(braced(true, fx, fz, facing));
            assertFalse(braced(true, fx, fz, facing + 180.0));
            assertFalse(braced(false, fx, fz, facing), "has not set it yet");
        }
        assertFalse(CavalryCharge.isBracedAgainst(true, 0.0, 0.0, 1.0, 0.0));
        assertFalse(CavalryCharge.isBracedAgainst(true, 1.0, 0.0, Double.NaN, 0.0));
    }

    private static boolean braced(boolean set, double fx, double fz, double bearing) {
        return CavalryCharge.isBracedAgainst(set, fx, fz, Math.cos(Math.toRadians(bearing)) * 8.0, Math.sin(Math.toRadians(bearing)) * 8.0);
    }

    @Test
    void aStoppedHorseStandsAndThenFormsUpAgain() {
        long[] now = new long[1];
        CavalryCharge charge = galloping(now);
        long t = now[0] + 20L;
        assertEquals(Contact.HALTED, charge.meet(t, FAST, true));
        assertTrue(charge.isLanceSpent());
        assertEquals(0.0, charge.paceWanted(t));
        assertEquals(Contact.NONE, charge.meet(t + 1L, FAST, false));
        charge.halt(t + 30L); // a second one does not hold it any longer
        assertEquals(t + CavalryCharge.HALTED_TICKS, until(charge, Stage.REFORM, t + 30L));
        assertEquals(t + CavalryCharge.HALTED_TICKS + CavalryCharge.REFORM_TICKS, until(charge, Stage.IDLE, t + 60L));
        assertFalse(charge.isLanceSpent());
    }

    @Test
    void theHandDrawsTheSwordForSixTicks() {
        long[] now = new long[1];
        CavalryCharge charge = galloping(now);
        assertFalse(charge.isDrawing(now[0]));
        charge.meet(now[0], FAST, true); // nothing else takes the lance from it
        for (long i = 0L; i < 6L; i++) {
            assertTrue(charge.isDrawing(now[0] + i));
        }
        assertFalse(charge.isDrawing(now[0] + 6L));
        assertTrue(charge.isLanceSpent());
    }

    @Test
    void sixChargesAndThenOnlyTheSword() {
        CavalryCharge charge = new CavalryCharge();
        long t = 0L;
        for (int i = 1; i <= CavalryCharge.MAX_CHARGES; i++) {
            assertFalse(charge.isSpent());
            assertTrue(charge.begin(t), "charge " + i);
            assertFalse(charge.begin(t), "is already riding");
            t = until(charge, Stage.GALLOP, t);
            assertEquals(i, charge.chargesRidden());
            assertEquals(Contact.IMPALE, charge.meet(t, FAST, false));
            t = until(charge, Stage.IDLE, t);
        }
        assertTrue(charge.isSpent());
        assertTrue(charge.isLanceSpent(), "nobody hands a lance to a horse that is done");
        assertFalse(charge.begin(t));
        for (long i = 0L; i < 500L; i++) {
            assertEquals(Stage.IDLE, charge.step(t + i, true, true, true, 40.0));
        }
        charge.reset();
        assertEquals(Stage.REFORM, charge.step(t + 500L, true, true, true, 40.0));
        assertTrue(charge.begin(until(charge, Stage.IDLE, t + 501L)), "a fresh horse and a new lance");
    }

    @Test
    void aTiredHorseLaysDownEvenALanceThatNeverStruck() {
        CavalryCharge charge = new CavalryCharge();
        charge.setChargesRidden(CavalryCharge.MAX_CHARGES - 1);
        charge.begin(0L);
        long t = until(charge, Stage.GALLOP, 0L);
        charge.breakOff(t);
        assertFalse(charge.isLanceSpent());
        t = until(charge, Stage.IDLE, t);
        assertTrue(charge.isLanceSpent());
        assertTrue(charge.isDrawing(t));
    }

    @Test
    void standingInLineTiresNobody() {
        CavalryCharge charge = new CavalryCharge();
        for (int i = 0; i < 5; i++) {
            long t = i * 1000L;
            assertTrue(charge.begin(t));
            charge.breakOff(t + 10L);
            until(charge, Stage.IDLE, t + 10L);
        }
        assertEquals(0, charge.chargesRidden());
    }

    @Test
    void aBlockedLaneEndsItBeforeAnyoneIsStruck() {
        CavalryCharge charge = new CavalryCharge();
        charge.begin(0L);
        until(charge, Stage.VISOR, 0L);
        assertEquals(Stage.REFORM, charge.step(CavalryCharge.VISOR_TICKS, true, false, true, 40.0));
        assertEquals(0, charge.chargesRidden());

        long[] now = new long[1];
        charge = galloping(now);
        assertEquals(Stage.REFORM, charge.step(now[0] + 1L, true, false, true, 40.0));
        assertFalse(charge.isLanceSpent());
    }

    @Test
    void nobodyRidesOnForever() {
        long[] now = new long[1];
        CavalryCharge charge = galloping(now);
        assertEquals(now[0] + CavalryCharge.GALLOP_MAX, until(charge, Stage.BREAKTHROUGH, now[0]));
        long out = now[0] + CavalryCharge.GALLOP_MAX;
        assertEquals(out + CavalryCharge.BREAKTHROUGH_MAX, until(charge, Stage.REFORM, out));
    }

    @Test
    void whoComesBackFromASavedWorldWithABrokenLanceGetsANewOne() {
        CavalryCharge charge = new CavalryCharge();
        charge.setLanceSpent(true);
        assertFalse(charge.begin(5000L));
        assertFalse(charge.isDrawing(5000L), "the sword has long been out");
        assertEquals(Stage.REFORM, charge.step(5000L, true, true, true, 40.0));
        assertEquals(5000L + CavalryCharge.REFORM_TICKS, until(charge, Stage.IDLE, 5001L));
        assertTrue(charge.begin(5000L + CavalryCharge.REFORM_TICKS));
    }

    @Test
    void theFasterItIsTheLessItTurns() {
        assertEquals(3.0, CavalryCharge.turnRate(CavalryCharge.TOP_SPEED), 1e-9);
        assertEquals(3.0, CavalryCharge.turnRate(5.0), 1e-9);
        assertEquals(14.0, CavalryCharge.turnRate(0.0), 1e-9);
        assertEquals(14.0, CavalryCharge.turnRate(Double.NaN), 1e-9);
        for (double v = 0.0; v < CavalryCharge.TOP_SPEED; v += 0.01) {
            assertTrue(CavalryCharge.turnRate(v + 0.01) <= CavalryCharge.turnRate(v));
        }
        double radius = CavalryCharge.TOP_SPEED / Math.toRadians(CavalryCharge.TURN_AT_TOP);
        assertEquals(12.0, radius, 0.5, "whoever steps aside in time is safe");
    }

    @Test
    void halberdsBeatAFrontalChargeAndAFlankBeatsHalberds() {
        CavalrySkirmishSim.Tally front = CavalrySkirmishSim.run(CavalrySkirmishSim.Setup.FRONT_AGAINST_HALBERDS, 200, 7L);
        CavalrySkirmishSim.Tally flank = CavalrySkirmishSim.run(CavalrySkirmishSim.Setup.FLANK_AGAINST_HALBERDS, 200, 7L);
        CavalrySkirmishSim.Tally open = CavalrySkirmishSim.run(CavalrySkirmishSim.Setup.FRONT_WITHOUT_HALBERDS, 200, 7L);
        CavalrySkirmishSim.Tally home = CavalrySkirmishSim.run(CavalrySkirmishSim.Setup.NO_HORSES, 50, 7L);
        String all = "\nfront " + front + "\nflank " + flank + "\nopen " + open + "\nhome " + home;

        assertTrue(front.whiteWins <= 60, "at most 30 of 100 from the front" + all);
        assertTrue(front.halted >= 11 * front.trials, "the halberds are what stops them" + all);
        assertTrue(flank.whiteWins >= 170, "at least 85 of 100 from the side" + all);
        assertTrue(open.whiteWins >= 150, "clearly better where nobody stops them" + all);
        assertTrue(home.whiteWins <= 15, "it is the horses that decide it, not the men on foot" + all);
        for (CavalrySkirmishSim.Tally tally : List.of(front, flank, open)) {
            assertTrue(tally.mostChargesOfOneHorse <= CavalryCharge.MAX_CHARGES, all);
            assertTrue(tally.mostImpaledInOneCharge <= 1, all);
        }
    }

    @Test
    void aPassingBlowIsNoStrongerThanTheSameSweepInACharge() {
        for (double speed = CavalryCharge.PIERCING_SPEED; speed <= 0.7; speed += 0.01) {
            assertEquals(CavalryCharge.damageOf(CavalryCharge.Contact.SWEEP, speed), CavalryCharge.passingDamage(speed), 0.01f, "at " + speed);
        }
        assertEquals(CavalryCharge.PASSING_LEAST, CavalryCharge.passingDamage(0.0));
        assertTrue(CavalryCharge.passingDamage(0.34) < CavalryCharge.damageOf(CavalryCharge.Contact.SWEEP, CavalryCharge.PIERCING_SPEED));
    }

    @Test
    void aPassingBlowGoesToTheSideOfTheEnemy() {
        assertEquals(1, CavalryCharge.passingSide(0.5, 2.5, 0.0));
        assertEquals(-1, CavalryCharge.passingSide(0.5, -2.5, 0.0));
        assertEquals(0, CavalryCharge.passingSide(0.0, 4.5, 0.0), "too far");
        assertEquals(0, CavalryCharge.passingSide(-3.0, 0.5, 0.0), "behind the horse");
        // Whoever it is begun at can still be reached when it lands
        for (double along = -4.0; along <= 4.0; along += 0.25) {
            for (double beside = -4.0; beside <= 4.0; beside += 0.25) {
                int side = CavalryCharge.passingSide(along, beside, 0.0);
                assertTrue(side == 0 || CavalryCharge.isSwept(side, along, beside, 0.0), along + " " + beside);
            }
        }
    }
}
