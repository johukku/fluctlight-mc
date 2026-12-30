package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CivicBondTest {
    @Test
    void startsWithNothing() {
        CivicBond c = new FluctlightState().civic;
        assertFalse(c.hasHome());
        assertFalse(c.hasPatron());
        assertFalse(c.hasCommission(0L));
        assertEquals("", c.patronNation);
    }

    @Test
    void halfAnIdIsAHomeToo() {
        CivicBond c = new CivicBond();
        c.setHome(0L, 5L);
        assertTrue(c.hasHome());
        c.setHome(5L, 0L);
        assertTrue(c.hasHome());
        c.setHome(0L, 0L);
        assertFalse(c.hasHome());
    }

    @Test
    void theNameOfThePatronIsClipped() {
        CivicBond c = new CivicBond();
        c.setPatron("lumen");
        assertTrue(c.hasPatron());
        assertEquals("lumen", c.patronNation);
        c.setPatron("x".repeat(CivicBond.MAX_PATRON_LENGTH));
        assertEquals(64, c.patronNation.length());
        c.setPatron("x".repeat(500));
        assertEquals("x".repeat(64), c.patronNation);
        c.setPatron(null);
        assertFalse(c.hasPatron());
        assertEquals("", c.patronNation);
        c.setPatron("  ");
        assertFalse(c.hasPatron());
    }

    @Test
    void clippingNeverCutsACharacterInHalf() {
        CivicBond c = new CivicBond();
        c.setPatron("x".repeat(63) + "\uD83D\uDC0E" + "x");
        assertEquals("x".repeat(63), c.patronNation);
        c.setPatron("x".repeat(62) + "\uD83D\uDC0E" + "x");
        assertEquals("x".repeat(62) + "\uD83D\uDC0E", c.patronNation);
    }

    @Test
    void aCommissionEndsAtItsDeadline() {
        CivicBond c = new CivicBond();
        c.assignCommission(9L, 1_000L);
        assertTrue(c.hasCommission(0L));
        assertTrue(c.hasCommission(999L));
        assertFalse(c.hasCommission(1_000L));
        c.assignCommission(10L, 5_000L);
        assertEquals(10L, c.commissionId);
        assertTrue(c.hasCommission(1_000L));
        c.clearCommission();
        assertFalse(c.hasCommission(0L));
        assertEquals(0L, c.commissionExpiry);
        c.assignCommission(0L, 5_000L);
        assertFalse(c.hasCommission(1L));
        assertEquals(0L, c.commissionExpiry);
    }

    @Test
    void clearForgetsEverything() {
        CivicBond c = new CivicBond();
        c.setHome(1L, 2L);
        c.setPatron("lumen");
        c.assignCommission(3L, 100L);
        c.clear();
        assertFalse(c.hasHome() || c.hasPatron() || c.hasCommission(1L));
    }

    @Test
    void joiningAndLeavingASquadTouchesNeitherHomeNorPatron() {
        FluctlightState s = new FluctlightState();
        s.civic.setHome(1L, 2L);
        s.civic.setPatron("lumen");
        s.civic.assignCommission(3L, 100L);
        s.allegiance.join(7L, 7L, CollectiveKind.HERD, Allegiance.BORN_INTO);
        s.allegiance.join(8L, 8L, CollectiveKind.SQUAD, Allegiance.NEWCOMER);
        s.allegiance.leave();
        assertEquals(1L, s.civic.homeSiteMost);
        assertEquals(2L, s.civic.homeSiteLeast);
        assertEquals("lumen", s.civic.patronNation);
        assertTrue(s.civic.hasCommission(50L));
    }

    @Test
    void sanitizeRepairsWhatWasWrittenPastTheSetters() {
        FluctlightState s = new FluctlightState();
        s.civic.patronNation = null;
        s.civic.commissionExpiry = 100L;
        assertFalse(s.civic.hasPatron());
        s.sanitize();
        assertEquals("", s.civic.patronNation);
        assertEquals(0L, s.civic.commissionExpiry);
        s.civic.patronNation = "y".repeat(90);
        s.sanitize();
        assertEquals(64, s.civic.patronNation.length());
    }
}
