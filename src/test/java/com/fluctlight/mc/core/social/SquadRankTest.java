package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SquadRankTest {
    private static FluctlightState one(float boldness, float warmth, float will) {
        FluctlightState s = new FluctlightState();
        s.initTemperament(boldness, warmth, 0.3f, will);
        s.initialized = true;
        return s;
    }

    @Test
    void theBannerAlwaysGathersOthers() {
        for (int i = 0; i < 16; i++) {
            assertTrue(SquadRank.founds(true, (i & 1) != 0, (i & 2) != 0, (i & 4) != 0, (i & 8) != 0));
        }
    }

    @Test
    void anOfficerStepsUpOnlyWhereNobodyElseLeads() {
        assertTrue(SquadRank.founds(false, true, false, false, true));
        assertFalse(SquadRank.founds(false, true, true, false, true), "the banner goes first");
        assertFalse(SquadRank.founds(false, true, false, true, true), "it joins the squad that is there");
        assertFalse(SquadRank.founds(false, true, false, false, false), "nobody to lead");
        assertFalse(SquadRank.founds(false, false, false, false, true), "no officer");
    }

    @Test
    void anOfficersWordWeighsALittleMore() {
        FluctlightState same = one(0.6f, 0.2f, 0.6f);
        assertEquals(SquadRank.OFFICER_BONUS, SquadRank.bid(same, true) - SquadRank.bid(same, false), 1e-6f);

        FluctlightState great = one(0.9f, 0.5f, 0.95f);
        assertTrue(SquadRank.bid(great, false) > SquadRank.bid(one(0.5f, 0.2f, 0.5f), true), "a great heart still wins");
    }

    @Test
    void whoIsHurtInsideLeadsLessGladly() {
        FluctlightState s = one(0.6f, 0.2f, 0.6f);
        float calm = SquadRank.bid(s, false);
        s.x = 0.8f;
        assertTrue(SquadRank.bid(s, false) < calm);
    }

    @Test
    void theLeaderLeadsWhateverItsKind() {
        assertEquals(CollectiveRole.LEADER, SquadRank.roleOf(true, false));
        assertEquals(CollectiveRole.LEADER, SquadRank.roleOf(true, true));
        assertEquals(CollectiveRole.VANGUARD, SquadRank.roleOf(false, true));
        assertEquals(CollectiveRole.SKIRMISHER, SquadRank.roleOf(false, false));
    }
}
