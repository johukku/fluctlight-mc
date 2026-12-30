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
    private static final List<String> NIGHT = List.of("zombie", "husk", "drowned", "skeleton", "stray", "bogged", "spider",
            "cave_spider", "slime", "silverfish", "breeze", "creeper", "enderman");
    private static final List<String> SKY = List.of("bee", "parrot", "bat", "allay", "phantom");
    private static final List<String> SEA = List.of("cod", "salmon", "tropical_fish", "pufferfish", "squid", "glow_squid", "dolphin",
            "axolotl", "turtle", "frog", "tadpole");
    private static final List<String> DEEP = List.of("guardian", "elder_guardian", "warden");

    @Test
    void everySpeciesHasACharacterOfItsOwn() {
        Set<List<Float>> seen = new HashSet<>();
        List<String> species = Stream.of(LAND_ANIMALS, VILLAGE, ILLAGERS, NIGHT, SKY, SEA, DEEP).flatMap(List::stream).toList();
        for (String name : species) {
            SpeciesTemperament t = SpeciesTemperament.of(name);
            assertNotNull(t, name);
            assertEquals(name, t.species());
            for (float axis : new float[]{t.boldness(), t.warmth(), t.curiosity(), t.will()}) {
                assertTrue(axis >= 0.0f && axis <= 1.0f, name);
            }
            assertTrue(seen.add(List.of(t.boldness(), t.warmth(), t.curiosity(), t.will())), name + " is like another");
        }
        assertEquals(67, species.size());
        assertEquals(species.size(), SpeciesTemperament.all().size());
        assertNull(SpeciesTemperament.of("ghast"));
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
    void theNightIsAsTheSpecificationSays() {
        expect("zombie", 0.72f, 0.10f, 0.20f, 0.42f);
        expect("husk", 0.80f, 0.08f, 0.18f, 0.68f);
        expect("drowned", 0.68f, 0.12f, 0.30f, 0.56f);
        expect("skeleton", 0.58f, 0.14f, 0.36f, 0.60f);
        expect("stray", 0.54f, 0.10f, 0.42f, 0.72f);
        expect("bogged", 0.50f, 0.12f, 0.46f, 0.64f);
        expect("spider", 0.66f, 0.12f, 0.54f, 0.52f);
        expect("cave_spider", 0.74f, 0.10f, 0.58f, 0.48f);
        expect("slime", 0.60f, 0.38f, 0.72f, 0.26f);
        expect("silverfish", 0.44f, 0.18f, 0.48f, 0.34f);
        expect("breeze", 0.76f, 0.18f, 0.90f, 0.75f);
        expect("creeper", 0.35f, 0.45f, 0.70f, 0.35f);
        expect("enderman", 0.50f, 0.30f, 0.90f, 0.70f);
    }

    @Test
    void theSkyTheSeaAndTheDeepAreAsTheSpecificationSays() {
        expect("bee", 0.62f, 0.72f, 0.56f, 0.78f);
        expect("parrot", 0.36f, 0.76f, 0.92f, 0.42f);
        expect("bat", 0.08f, 0.28f, 0.40f, 0.20f);
        expect("allay", 0.30f, 0.92f, 0.88f, 0.64f);
        expect("phantom", 0.74f, 0.08f, 0.44f, 0.58f);
        expect("cod", 0.14f, 0.46f, 0.30f, 0.24f);
        expect("salmon", 0.22f, 0.48f, 0.36f, 0.44f);
        expect("tropical_fish", 0.18f, 0.52f, 0.62f, 0.26f);
        expect("pufferfish", 0.48f, 0.24f, 0.32f, 0.52f);
        expect("squid", 0.16f, 0.34f, 0.38f, 0.28f);
        expect("glow_squid", 0.20f, 0.44f, 0.74f, 0.34f);
        expect("dolphin", 0.66f, 0.86f, 0.94f, 0.74f);
        expect("axolotl", 0.58f, 0.78f, 0.72f, 0.66f);
        expect("turtle", 0.28f, 0.64f, 0.34f, 0.86f);
        expect("frog", 0.42f, 0.46f, 0.66f, 0.48f);
        expect("tadpole", 0.10f, 0.40f, 0.34f, 0.16f);
        expect("guardian", 0.80f, 0.14f, 0.34f, 0.78f);
        expect("elder_guardian", 0.88f, 0.12f, 0.40f, 0.96f);
        expect("warden", 0.98f, 0.04f, 0.30f, 0.99f);
    }

    @Test
    void nobodyIsBolderOrColderThanTheWardenAndNobodyShyerThanTheBat() {
        for (SpeciesTemperament t : SpeciesTemperament.all()) {
            assertTrue(t.boldness() <= SpeciesTemperament.of("warden").boldness(), t.species());
            assertTrue(t.warmth() >= SpeciesTemperament.of("warden").warmth(), t.species());
            assertTrue(t.boldness() >= SpeciesTemperament.of("bat").boldness(), t.species());
        }
    }

    @Test
    void ofEachKindTheOneFromTheHarsherLandHasTheStrongerWill() {
        assertTrue(SpeciesTemperament.of("husk").will() > SpeciesTemperament.of("drowned").will());
        assertTrue(SpeciesTemperament.of("drowned").will() > SpeciesTemperament.of("zombie").will());
        assertTrue(SpeciesTemperament.of("stray").will() > SpeciesTemperament.of("skeleton").will());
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
