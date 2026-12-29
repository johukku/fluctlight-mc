package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.social.VillageDefense.Answer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VillageDefenseTest {
    @Test
    void whoDrewBloodIsFoughtWhereverItStands() {
        assertEquals(Answer.ENGAGE, VillageDefense.decide(true, false, 30, 30));
        assertEquals(Answer.ENGAGE, VillageDefense.decide(true, true, 1, 1));
    }

    @Test
    void aGuardianStandsBetweenAMonsterAndItsVictimUntilTheyMeet() {
        assertEquals(Answer.INTERPOSE, VillageDefense.decide(false, false, VillageDefense.CONTACT + 0.1, 5));
        assertEquals(Answer.ENGAGE, VillageDefense.decide(false, false, VillageDefense.CONTACT, 5));
        assertEquals(Answer.INTERPOSE, VillageDefense.decide(false, false, 12, VillageDefense.EARSHOT));
        assertEquals(Answer.NONE, VillageDefense.decide(false, false, 12, VillageDefense.EARSHOT + 0.1));
    }

    @Test
    void whoThrowsNeedNotComeSoClose() {
        assertEquals(Answer.ENGAGE, VillageDefense.decide(false, true, VillageDefense.THROW, 5));
        assertEquals(Answer.INTERPOSE, VillageDefense.decide(false, true, VillageDefense.THROW + 0.1, 5));
    }

    @Test
    void bloodCountsMoreThanNearness() {
        assertTrue(VillageDefense.urgency(true, 16, 16) > VillageDefense.urgency(false, 1, 1));
        assertTrue(VillageDefense.urgency(false, 10, 2) > VillageDefense.urgency(false, 2, 10), "the one closest to the weak");
        assertTrue(VillageDefense.urgency(false, 3, 5) > VillageDefense.urgency(false, 9, 5));
    }

    @Test
    void aGuardianIsARefugeOnlyIfItStandsAndIsNotBehindTheDanger() {
        assertTrue(VillageDefense.isRefuge(0, 0, 10, 0, 1.0f, -5, 0));
        assertFalse(VillageDefense.isRefuge(0, 0, 10, 0, 1.0f, 5, 0), "past the monster");
        assertFalse(VillageDefense.isRefuge(0, 0, VillageDefense.REFUGE + 1, 0, 1.0f, -5, 0), "too far");
        assertFalse(VillageDefense.isRefuge(0, 0, 10, 0, 0.2f, -5, 0), "about to fall");
    }
}
