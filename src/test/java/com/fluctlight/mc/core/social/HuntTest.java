package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightState;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class HuntTest {
    @Test
    void thePackRoamsTheSameWayUntilItLeadsNowhere() {
        HuntPlan plan = new HuntPlan();
        double way = plan.trail(0.25, 0L);
        assertEquals(way, plan.trail(0.75, 100L));
        plan.leaveTrail();
        assertNotEquals(way, plan.trail(0.75, 101L));
    }

    private static final long SHEEP = 5L;

    // ---- Hunger ---------------------------------------------------------------------------------------

    @Test
    void onlyHungerMakesAHunterAndAMealEndsIt() {
        FluctlightState s = new FluctlightState();
        assertFalse(Appetite.isHungry(s));
        s.hunger = Appetite.HUNTS_ABOVE;
        assertFalse(Appetite.isHungry(s));
        assertEquals(0.0f, Appetite.strain(s));
        Appetite.pass(s, 1.0f);
        assertTrue(Appetite.isHungry(s));
        Appetite.pass(s, 1.0e6f);
        assertEquals(1.0f, s.hunger);
        assertEquals(0.30f, Appetite.strain(s), 1e-5f);

        Appetite.eat(s);
        assertFalse(Appetite.isHungry(s));
        int seconds = 0;
        while (!Appetite.isHungry(s)) {
            Appetite.pass(s, 1.0f);
            seconds++;
        }
        assertEquals(600.0, seconds, 60.0, "hungry again after about half a day");
    }

    // ---- The plan -------------------------------------------------------------------------------------

    @Test
    void aHuntClosesInWhenEveryoneIsReadyOrThePreyRuns() {
        for (boolean runs : new boolean[]{false, true}) {
            HuntPlan plan = new HuntPlan();
            assertTrue(plan.begin(SHEEP, SHEEP, 0L));
            assertFalse(plan.begin(6L, 6L, 1L), "one prey at a time");
            assertTrue(plan.begin(SHEEP, SHEEP, 1L));
            plan.ready(false, false, 10L);
            assertSame(HuntPlan.Phase.ENCIRCLE, plan.phase(10L));
            plan.ready(!runs, runs, 11L);
            assertSame(HuntPlan.Phase.CLOSE, plan.phase(11L));
        }
    }

    @Test
    void theKillEndsTheHuntAndIsFollowedByALongRest() {
        HuntPlan plan = new HuntPlan();
        plan.begin(SHEEP, SHEEP, 0L);
        plan.killed(50L);
        assertSame(HuntPlan.Phase.FEED, plan.phase(50L));
        assertFalse(plan.isAfter(SHEEP, SHEEP));
        assertSame(HuntPlan.Phase.REST, plan.phase(50L + HuntPlan.FEED_TICKS));
        assertFalse(plan.begin(6L, 6L, 49L + HuntPlan.REST_AFTER_KILL));
        assertTrue(plan.begin(6L, 6L, 50L + HuntPlan.REST_AFTER_KILL));
    }

    @Test
    void thePreyIsLetGoWhenItIsOutOfSight() {
        HuntPlan plan = new HuntPlan();
        plan.begin(SHEEP, SHEEP, 0L);
        plan.sighted(30L);
        assertTrue(plan.isHunting(30L + HuntPlan.LOST_AFTER));
        assertFalse(plan.isHunting(31L + HuntPlan.LOST_AFTER));
        assertFalse(plan.isIdle(32L + HuntPlan.LOST_AFTER));
        assertTrue(plan.isIdle(31L + HuntPlan.LOST_AFTER + HuntPlan.REST_AFTER_FAILURE));
    }

    @Test
    void noChaseLastsForeverEvenInFullView() {
        HuntPlan plan = new HuntPlan();
        plan.begin(SHEEP, SHEEP, 0L);
        long now = 0L;
        while (plan.isHunting(now) && now < 10_000L) {
            plan.sighted(now);
            now++;
        }
        assertEquals(HuntPlan.ENCIRCLE_MAX + HuntPlan.CLOSE_MAX, now);
        assertFalse(plan.isIdle(now));
    }

    @Test
    void theOthersWaitOnTheFarSideOfThePrey() {
        for (int seat = 1; seat <= 3; seat++) {
            assertTrue(Math.cos(HuntPlan.bearing(0.7, seat) - 0.7) < 0.0, "seat " + seat);
        }
        assertEquals(0.7, HuntPlan.bearing(0.7, 0));
        assertTrue(Math.sin(HuntPlan.bearing(0.0, 1)) * Math.sin(HuntPlan.bearing(0.0, 2)) < 0.0, "one on each side");
    }

    // ---- What is no prey ------------------------------------------------------------------------------

    private static PreyRules.Candidate wild() {
        PreyRules.Candidate c = new PreyRules.Candidate();
        c.adultsAround = 6;
        return c;
    }

    @Test
    void whatBelongsToSomeoneOrCarriesOnItsKindIsProtected() {
        assertFalse(PreyRules.isProtected(wild()));
        List<Consumer<PreyRules.Candidate>> reasons = List.of(
                c -> c.named = true, c -> c.leashed = true, c -> c.ridden = true, c -> c.tame = true,
                c -> c.fenced = true, c -> c.breeding = true, c -> c.young = true,
                c -> c.adultsAround = PreyRules.LAST_PAIR);
        for (int i = 0; i < reasons.size(); i++) {
            PreyRules.Candidate c = wild();
            reasons.get(i).accept(c);
            assertTrue(PreyRules.isProtected(c), "reason " + i);
        }
        PreyRules.Candidate c = wild();
        c.adultsAround = PreyRules.LAST_PAIR + 1;
        assertFalse(PreyRules.isProtected(c));
    }

    @Test
    void theHurtAndTheStragglerComeFirst() {
        PreyRules.Candidate hurt = wild();
        hurt.hpShare = 0.3f;
        PreyRules.Candidate straggler = wild();
        straggler.isolation = 10.0;
        assertTrue(PreyRules.score(hurt) > PreyRules.score(wild()));
        assertTrue(PreyRules.score(straggler) > PreyRules.score(wild()));
    }

    // ---- A pack and a herd ----------------------------------------------------------------------------

    @Test
    void aPackTakesOneSheepAndLeavesTheRestUntilItIsHungryAgain() {
        List<FluctlightState> pack = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            FluctlightState s = new FluctlightState();
            s.hunger = 0.5f + 0.05f * i;
            pack.add(s);
        }
        HuntPlan plan = new HuntPlan();
        PreyRules.Candidate sheep = wild();
        List<Long> kills = new ArrayList<>();
        int herd = 6;
        long begunAt = 0L;
        for (long now = 0L; now < 240_000L; now += 10L) {
            for (FluctlightState s : pack) {
                Appetite.pass(s, 0.5f);
            }
            sheep.adultsAround = herd;
            if (plan.isIdle(now) && pack.stream().anyMatch(Appetite::isHungry) && !PreyRules.isProtected(sheep)
                    && plan.begin(herd, herd, now)) {
                begunAt = now;
            }
            if (plan.isHunting(now)) {
                plan.sighted(now);
                plan.ready(now - begunAt >= 60L, false, now);
                if (plan.phase(now) == HuntPlan.Phase.CLOSE && now - begunAt >= 160L) {
                    herd--;
                    kills.add(now);
                    plan.killed(now);
                    pack.forEach(Appetite::eat);
                }
            }
            if (now == 10_000L) {
                assertEquals(5, herd, "one kill feeds the pack");
            }
        }
        assertEquals(PreyRules.LAST_PAIR, herd, "the last pair stays, however many days go by");
        for (int i = 1; i < kills.size(); i++) {
            assertTrue(kills.get(i) - kills.get(i - 1) > 11_000L, kills.toString());
        }
    }
}
