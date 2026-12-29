package com.fluctlight.mc.core.social;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class SpeciesTemperamentTest {
    private static final List<String> LAND_ANIMALS = List.of("sheep", "cow", "mooshroom", "pig", "chicken", "rabbit", "horse",
            "donkey", "mule", "skeleton_horse", "zombie_horse", "llama", "trader_llama", "camel", "goat", "panda", "sniffer",
            "armadillo", "wolf", "fox", "ocelot", "cat", "polar_bear");
    private static final List<String> VILLAGE = List.of("villager", "wandering_trader", "iron_golem", "snow_golem", "zombie_villager");
    private static final List<String> ILLAGERS = List.of("pillager", "vindicator", "evoker", "witch", "ravager", "vex", "illusioner");

    @Test
    void everySpeciesHasACharacterOfItsOwn() {
        Set<List<Float>> seen = new HashSet<>();
        List<String> species = Stream.of(LAND_ANIMALS, VILLAGE, ILLAGERS).flatMap(List::stream).toList();
        for (String name : species) {
            SpeciesTemperament t = SpeciesTemperament.of(name);
            assertNotNull(t, name);
            assertEquals(name, t.species());
            for (float axis : new float[]{t.boldness(), t.warmth(), t.curiosity(), t.will()}) {
                assertTrue(axis >= 0.0f && axis <= 1.0f, name);
            }
            assertTrue(seen.add(List.of(t.boldness(), t.warmth(), t.curiosity(), t.will())), name + " is like another");
        }
        assertEquals(species.size(), SpeciesTemperament.all().size());
        assertNull(SpeciesTemperament.of("creeper"));
    }

    @Test
    void sheepAndWolvesAreWhoTheyAlwaysWere() {
        assertEquals(new SpeciesTemperament("sheep", 0.25f, 0.55f, 0.45f, 0.40f), SpeciesTemperament.of("sheep"));
        assertEquals(new SpeciesTemperament("wolf", 0.60f, 0.70f, 0.55f, 0.60f), SpeciesTemperament.of("wolf"));
    }

    @Test
    void theOnesThatScatterAreTheMostTimidAndTheBearTheBoldest() {
        for (String name : LAND_ANIMALS) {
            SpeciesTemperament t = SpeciesTemperament.of(name);
            if (!t.species().equals("chicken") && !t.species().equals("rabbit")) {
                assertTrue(t.boldness() > SpeciesTemperament.of("chicken").boldness(), t.species());
            }
            assertTrue(t.boldness() <= SpeciesTemperament.of("polar_bear").boldness(), t.species());
        }
    }

    @Test
    void theVillageAndItsEnemiesAreAsTheMasterDesignSays() {
        expect("villager", 0.28f, 0.54f, 0.50f, 0.55f);
        expect("wandering_trader", 0.34f, 0.56f, 0.80f, 0.62f);
        expect("iron_golem", 0.90f, 0.55f, 0.20f, 0.95f);
        expect("snow_golem", 0.28f, 0.68f, 0.55f, 0.45f);
        expect("zombie_villager", 0.52f, 0.24f, 0.42f, 0.45f);
        expect("pillager", 0.68f, 0.22f, 0.30f, 0.50f);
        expect("vindicator", 0.86f, 0.16f, 0.20f, 0.62f);
        expect("evoker", 0.54f, 0.20f, 0.58f, 0.82f);
        expect("witch", 0.44f, 0.24f, 0.66f, 0.72f);
        expect("ravager", 0.92f, 0.12f, 0.14f, 0.88f);
        expect("vex", 0.78f, 0.10f, 0.48f, 0.32f);
        expect("illusioner", 0.56f, 0.22f, 0.64f, 0.78f);
    }

    @Test
    void theVillageIsWarmerThanThoseWhoRaidIt() {
        for (String folk : List.of("villager", "wandering_trader", "iron_golem", "snow_golem")) {
            for (String raider : ILLAGERS) {
                assertTrue(SpeciesTemperament.of(folk).warmth() > SpeciesTemperament.of(raider).warmth(), folk + " " + raider);
            }
        }
    }

    private static void expect(String species, float boldness, float warmth, float curiosity, float will) {
        assertEquals(new SpeciesTemperament(species, boldness, warmth, curiosity, will), SpeciesTemperament.of(species));
    }
}
