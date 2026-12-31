package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static com.fluctlight.mc.core.legion.ForceBalance.ADVANTAGE;
import static com.fluctlight.mc.core.legion.ForceBalance.DISADVANTAGE;
import static com.fluctlight.mc.core.legion.ForceBalance.EVEN;
import static org.junit.jupiter.api.Assertions.*;

class ForceBalanceTest {
    @ParameterizedTest
    @CsvSource({
            "10, 10, EVEN", "10, 9, EVEN", "9, 8, EVEN", "12, 10, EVEN",
            "10, 8, ADVANTAGE", "12, 2, ADVANTAGE", "5, 3, ADVANTAGE", "3, 1, ADVANTAGE",
            "8, 10, DISADVANTAGE", "2, 12, DISADVANTAGE", "3, 5, DISADVANTAGE", "0, 3, DISADVANTAGE",
            // A share alone is not enough: these are one head apart
            "2, 1, EVEN", "1, 2, EVEN", "4, 3, EVEN", "3, 4, EVEN",
            // And neither are heads alone
            "22, 20, EVEN", "20, 22, EVEN"})
    void whatItIsAtFirstSight(int own, int foes, ForceBalance wanted) {
        assertSame(wanted, ForceBalance.weigh(EVEN, own, foes));
        assertSame(wanted, ForceBalance.weigh(null, own, foes));
    }

    @Test
    void itTakesMoreToChangeAMindThanToKeepIt() {
        assertSame(EVEN, ForceBalance.weigh(EVEN, 12, 10));
        assertSame(ADVANTAGE, ForceBalance.weigh(ADVANTAGE, 12, 10)); // 1.20
        assertSame(ADVANTAGE, ForceBalance.weigh(ADVANTAGE, 23, 20)); // 1.15
        assertSame(EVEN, ForceBalance.weigh(ADVANTAGE, 114, 100));
        assertSame(EVEN, ForceBalance.weigh(EVEN, 85, 100));
        assertSame(DISADVANTAGE, ForceBalance.weigh(DISADVANTAGE, 85, 100));
        assertSame(DISADVANTAGE, ForceBalance.weigh(DISADVANTAGE, 87, 100));
        assertSame(EVEN, ForceBalance.weigh(DISADVANTAGE, 88, 100));
        // One head more is enough to stay with it, though not to come to it
        assertSame(ADVANTAGE, ForceBalance.weigh(ADVANTAGE, 4, 3));
        assertSame(DISADVANTAGE, ForceBalance.weigh(DISADVANTAGE, 3, 4));
    }

    @Test
    void aBattleCanTurnAtOnce() {
        assertSame(DISADVANTAGE, ForceBalance.weigh(ADVANTAGE, 4, 10));
        assertSame(ADVANTAGE, ForceBalance.weigh(DISADVANTAGE, 10, 4));
    }

    /** Men fall one by one, on this side and on that, right at the edge: it changes its mind once and not with each. */
    @Test
    void itDoesNotFlutter() {
        ForceBalance now = EVEN;
        int changes = 0;
        for (int i = 0; i < 100; i++) {
            ForceBalance next = ForceBalance.weigh(now, i % 2 == 0 ? 15 : 14, 12);
            changes += next == now ? 0 : 1;
            now = next;
        }
        assertEquals(1, changes);
        assertSame(ADVANTAGE, now);
    }

    @ParameterizedTest
    @EnumSource(ForceBalance.class)
    void withNobodyThereItStaysWhatItWas(ForceBalance was) {
        assertSame(was, ForceBalance.weigh(was, 5, 0));
        assertSame(was, ForceBalance.weigh(was, 0, 0));
        assertSame(was, ForceBalance.weigh(was, -1, 3));
    }

    /** What one side calls an advantage the other calls a disadvantage, but for the hair's breadth between the two sills. */
    @Test
    void bothSidesSeeTheSameBattle() {
        for (int own = 1; own <= 30; own++) {
            for (int foes = 1; foes <= 30; foes++) {
                ForceBalance here = ForceBalance.weigh(EVEN, own, foes);
                ForceBalance there = ForceBalance.weigh(EVEN, foes, own);
                assertEquals(here == ADVANTAGE, there == DISADVANTAGE, own + " against " + foes);
            }
        }
    }

    @Test
    void ridersDoWhatTheNumbersSay() {
        assertSame(CavalryPosture.SPEARHEAD_FOCUS, CavalryPosture.of(EVEN));
        assertSame(CavalryPosture.DISPERSED_ENCIRCLE, CavalryPosture.of(ADVANTAGE));
        assertSame(CavalryPosture.CLUSTER_SKIRMISH, CavalryPosture.of(DISADVANTAGE));
        assertFalse(CavalryPosture.SPEARHEAD_FOCUS.circles());
        assertTrue(CavalryPosture.DISPERSED_ENCIRCLE.circles() && CavalryPosture.CLUSTER_SKIRMISH.circles());
    }
}
