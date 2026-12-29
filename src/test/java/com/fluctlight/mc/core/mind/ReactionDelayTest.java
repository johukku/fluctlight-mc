package com.fluctlight.mc.core.mind;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ReactionDelayTest {
    @Test
    void neverAtOnceAndNeverLate() {
        for (long id = 0; id < 500; id++) {
            for (float alert = -0.5f; alert <= 1.5f; alert += 0.25f) {
                int t = ReactionDelay.ticks(id, id * 31, alert);
                assertTrue(t >= 3 && t <= 8, "took " + t);
                assertEquals(t, ReactionDelay.ticks(id, id * 31, alert));
            }
        }
    }

    @Test
    void theyDoNotAllTurnInTheSameMoment() {
        Set<Integer> seen = new HashSet<>();
        for (long id = 0; id < 12; id++) {
            seen.add(ReactionDelay.ticks(id, 77L, 0.5f));
        }
        assertTrue(seen.size() >= 3, "all of them after " + seen);
    }

    @Test
    void whoeverIsOnItsGuardIsQuicker() {
        for (long id = 0; id < 50; id++) {
            assertTrue(ReactionDelay.ticks(id, 1L, 1.0f) < ReactionDelay.ticks(id, 1L, 0.0f));
        }
    }

    @Test
    void theFirstOneIsNotAlwaysTheSame() {
        Set<Integer> seen = new HashSet<>();
        for (long occasion = 0; occasion < 20; occasion++) {
            seen.add(ReactionDelay.ticks(5L, occasion, 0.5f));
        }
        assertTrue(seen.size() > 1);
    }
}
