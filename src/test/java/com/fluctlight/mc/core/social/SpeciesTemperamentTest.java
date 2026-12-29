package com.fluctlight.mc.core.social;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SpeciesTemperamentTest {
    private static final List<String> LAND_ANIMALS = List.of("sheep", "cow", "mooshroom", "pig", "chicken", "rabbit", "horse",
            "donkey", "mule", "skeleton_horse", "zombie_horse", "llama", "trader_llama", "camel", "goat", "panda", "sniffer",
            "armadillo", "wolf", "fox", "ocelot", "cat", "polar_bear");

    @Test
    void everyLandAnimalHasACharacterOfItsOwn() {
        Set<List<Float>> seen = new HashSet<>();
        for (String name : LAND_ANIMALS) {
            SpeciesTemperament t = SpeciesTemperament.of(name);
            assertNotNull(t, name);
            assertEquals(name, t.species());
            for (float axis : new float[]{t.boldness(), t.warmth(), t.curiosity(), t.will()}) {
                assertTrue(axis >= 0.0f && axis <= 1.0f, name);
            }
            assertTrue(seen.add(List.of(t.boldness(), t.warmth(), t.curiosity(), t.will())), name + " is like another");
        }
        assertEquals(LAND_ANIMALS.size(), SpeciesTemperament.all().size());
        assertNull(SpeciesTemperament.of("creeper"));
    }

    @Test
    void sheepAndWolvesAreWhoTheyAlwaysWere() {
        assertEquals(new SpeciesTemperament("sheep", 0.25f, 0.55f, 0.45f, 0.40f), SpeciesTemperament.of("sheep"));
        assertEquals(new SpeciesTemperament("wolf", 0.60f, 0.70f, 0.55f, 0.60f), SpeciesTemperament.of("wolf"));
    }

    @Test
    void theOnesThatScatterAreTheMostTimidAndTheBearTheBoldest() {
        for (SpeciesTemperament t : SpeciesTemperament.all()) {
            if (!t.species().equals("chicken") && !t.species().equals("rabbit")) {
                assertTrue(t.boldness() > SpeciesTemperament.of("chicken").boldness(), t.species());
            }
            assertTrue(t.boldness() <= SpeciesTemperament.of("polar_bear").boldness(), t.species());
        }
    }
}
