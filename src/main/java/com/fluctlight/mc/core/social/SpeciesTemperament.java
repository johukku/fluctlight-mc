package com.fluctlight.mc.core.social;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a species is like on average. Everyone is born somewhere around these means, and its young inherit from
 * their parents, not from here.
 *
 * @param species name of the vanilla entity type, without its namespace
 */
public record SpeciesTemperament(String species, float boldness, float warmth, float curiosity, float will) {
    private static final Map<String, SpeciesTemperament> TABLE = new LinkedHashMap<>();

    static {
        // Herds that run together
        add("sheep", 0.25f, 0.55f, 0.45f, 0.40f);
        add("pig", 0.40f, 0.48f, 0.62f, 0.45f);
        add("camel", 0.36f, 0.60f, 0.28f, 0.68f);
        add("sniffer", 0.30f, 0.72f, 0.82f, 0.54f);
        add("armadillo", 0.18f, 0.46f, 0.40f, 0.48f);
        // Those that scatter
        add("chicken", 0.14f, 0.38f, 0.34f, 0.22f);
        add("rabbit", 0.10f, 0.42f, 0.52f, 0.18f);
        // Those that stand their ground
        add("cow", 0.42f, 0.62f, 0.30f, 0.50f);
        add("mooshroom", 0.38f, 0.68f, 0.36f, 0.46f);
        add("horse", 0.50f, 0.56f, 0.46f, 0.58f);
        add("donkey", 0.46f, 0.50f, 0.34f, 0.78f);
        add("mule", 0.52f, 0.44f, 0.32f, 0.84f);
        add("skeleton_horse", 0.64f, 0.20f, 0.24f, 0.72f);
        add("zombie_horse", 0.60f, 0.14f, 0.16f, 0.66f);
        add("llama", 0.56f, 0.40f, 0.42f, 0.70f);
        add("trader_llama", 0.60f, 0.46f, 0.38f, 0.74f);
        add("goat", 0.66f, 0.34f, 0.60f, 0.80f);
        add("panda", 0.44f, 0.58f, 0.56f, 0.36f);
        // Hunters
        add("wolf", 0.60f, 0.70f, 0.55f, 0.60f);
        add("fox", 0.34f, 0.42f, 0.78f, 0.52f);
        add("ocelot", 0.36f, 0.30f, 0.58f, 0.62f);
        add("cat", 0.40f, 0.52f, 0.72f, 0.56f);
        add("polar_bear", 0.82f, 0.64f, 0.26f, 0.86f);
        // The people of a village and those who guard it
        add("villager", 0.28f, 0.54f, 0.50f, 0.55f);
        add("wandering_trader", 0.34f, 0.56f, 0.80f, 0.62f);
        add("iron_golem", 0.90f, 0.55f, 0.20f, 0.95f);
        add("snow_golem", 0.28f, 0.68f, 0.55f, 0.45f);
        add("zombie_villager", 0.52f, 0.24f, 0.42f, 0.45f);
        // Those who come for it
        add("pillager", 0.68f, 0.22f, 0.30f, 0.50f);
        add("vindicator", 0.86f, 0.16f, 0.20f, 0.62f);
        add("evoker", 0.54f, 0.20f, 0.58f, 0.82f);
        add("witch", 0.44f, 0.24f, 0.66f, 0.72f);
        add("ravager", 0.92f, 0.12f, 0.14f, 0.88f);
        add("vex", 0.78f, 0.10f, 0.48f, 0.32f);
        add("illusioner", 0.56f, 0.22f, 0.64f, 0.78f);
        // Those who come with the night. The horde
        add("zombie", 0.72f, 0.10f, 0.20f, 0.42f);
        add("husk", 0.80f, 0.08f, 0.18f, 0.68f);
        add("drowned", 0.68f, 0.12f, 0.30f, 0.56f);
        // The archers
        add("skeleton", 0.58f, 0.14f, 0.36f, 0.60f);
        add("stray", 0.54f, 0.10f, 0.42f, 0.72f);
        add("bogged", 0.50f, 0.12f, 0.46f, 0.64f);
        // Those who lie in wait
        add("spider", 0.66f, 0.12f, 0.54f, 0.52f);
        add("cave_spider", 0.74f, 0.10f, 0.58f, 0.48f);
        // And each in its own way
        add("slime", 0.60f, 0.38f, 0.72f, 0.26f);
        add("silverfish", 0.44f, 0.18f, 0.48f, 0.34f);
        add("breeze", 0.76f, 0.18f, 0.90f, 0.75f);
        add("creeper", 0.35f, 0.45f, 0.70f, 0.35f);
        add("enderman", 0.50f, 0.30f, 0.90f, 0.70f);
        // Those of the sky
        add("bee", 0.62f, 0.72f, 0.56f, 0.78f);
        add("parrot", 0.36f, 0.76f, 0.92f, 0.42f);
        add("bat", 0.08f, 0.28f, 0.40f, 0.20f);
        add("allay", 0.30f, 0.92f, 0.88f, 0.64f);
        add("phantom", 0.74f, 0.08f, 0.44f, 0.58f);
        // Those of the water, and those at home on both sides of it
        add("cod", 0.14f, 0.46f, 0.30f, 0.24f);
        add("salmon", 0.22f, 0.48f, 0.36f, 0.44f);
        add("tropical_fish", 0.18f, 0.52f, 0.62f, 0.26f);
        add("pufferfish", 0.48f, 0.24f, 0.32f, 0.52f);
        add("squid", 0.16f, 0.34f, 0.38f, 0.28f);
        add("glow_squid", 0.20f, 0.44f, 0.74f, 0.34f);
        add("dolphin", 0.66f, 0.86f, 0.94f, 0.74f);
        add("axolotl", 0.58f, 0.78f, 0.72f, 0.66f);
        add("turtle", 0.28f, 0.64f, 0.34f, 0.86f);
        add("frog", 0.42f, 0.46f, 0.66f, 0.48f);
        add("tadpole", 0.10f, 0.40f, 0.34f, 0.16f);
        // The monument, and what sleeps below everything
        add("guardian", 0.80f, 0.14f, 0.34f, 0.78f);
        add("elder_guardian", 0.88f, 0.12f, 0.40f, 0.96f);
        add("warden", 0.98f, 0.04f, 0.30f, 0.99f);
    }

    private static void add(String species, float boldness, float warmth, float curiosity, float will) {
        TABLE.put(species, new SpeciesTemperament(species, boldness, warmth, curiosity, will));
    }

    /** @return null for a species without an entry of its own */
    public static SpeciesTemperament of(String species) {
        return TABLE.get(species);
    }

    public static Collection<SpeciesTemperament> all() {
        return Collections.unmodifiableCollection(TABLE.values());
    }
}
