package com.fluctlight.mc.core;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FactTypeTest {
    @Test
    void everyFactSurvivesBeingSaved() {
        Set<String> keys = new HashSet<>();
        for (FactType f : FactType.values()) {
            assertEquals(f, FactType.fromId(f.id()), f.name());
            assertTrue(keys.add(f.translationKey()), f.translationKey());
        }
        assertEquals(17, FactType.LENT_A_HAND.id());
        assertEquals(FactType.NONE, FactType.fromId((byte) 99));
    }
}
