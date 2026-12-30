package com.fluctlight.mc;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

/**
 * Server config ({@code <world>/serverconfig/fluctlight-server.toml}).
 */
public final class FluctlightConfig {
    /** Who decides for ground animals, pets and villagers. */
    public enum CortexMode {
        /** v0.3 behavior: vanilla decides, Fluctlight interrupts. */
        PATCH,
        /** v0.3 behavior; the new mind only thinks along and logs what it would have done. */
        SHADOW,
        /** The Fluctlight mind decides; vanilla keeps reflexes, orders, breeding, work and its attack goals. */
        REPLACE
    }

    /** How large the conflicts between groups may become. */
    public enum WarScale {
        /** Pillagers and the monsters of the night fight each for themselves, as in vanilla. */
        OFF,
        /** A captain and those around them; a horde, a line of archers, a swarm. */
        SKIRMISH,
        /** Reserved for larger formations of later versions; behaves like skirmish. */
        CAMPAIGN;

        static WarScale of(String name) {
            return switch (name) {
                case "off" -> OFF;
                case "campaign" -> CAMPAIGN;
                default -> SKIRMISH;
            };
        }
    }

    /** How much of a server tick the minds may use: raycasts, path computations, and steps of the nearest minds. */
    public enum PerformanceTier {
        STANDARD(24, 2, 10),
        HIGH(64, 6, 24),
        UNLEASHED(128, 12, 48);

        public final int lineOfSight;
        public final int pathfinds;
        public final int lod0;

        PerformanceTier(int lineOfSight, int pathfinds, int lod0) {
            this.lineOfSight = lineOfSight;
            this.pathfinds = pathfinds;
            this.lod0 = lod0;
        }
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder().push("cortex");

    private static final ModConfigSpec.EnumValue<CortexMode> CORTEX_MODE = BUILDER
            .comment("Who decides what ground animals, pets and villagers do.",
                    "patch: vanilla AI with v0.3 interruptions. shadow: as patch, but logs what the new mind would do.",
                    "replace: the Fluctlight mind decides (default).")
            .defineEnum("cortexMode", CortexMode.REPLACE);

    private static final ModConfigSpec.BooleanValue ALLOW_SIT_BREAK = BUILDER
            .comment("Whether a bonded wolf that was told to sit may stand up when its owner is attacked nearby.",
                    "false (default): the order to sit is absolute.")
            .define("allowSitBreakOnCrisis", false);

    private static final ModConfigSpec.ConfigValue<String> WAR_SCALE = BUILDER.pop().push("society")
            .comment("How large the conflicts between groups may become.",
                    "off: no squads, pillagers fight as in vanilla.",
                    "skirmish: a captain and the pillagers around them hold together, rout, rally or avenge (default).",
                    "campaign: reserved for larger formations of later versions; the same as skirmish for now.")
            // Not List.of: a config file from before v0.6 has no such entry, and List.of throws when asked for null
            .defineInList("warScale", "skirmish", Arrays.asList("off", "skirmish", "campaign"));

    private static final ModConfigSpec.BooleanValue ALLOW_WORLD_TACTICS = BUILDER
            .comment("Whether villagers that flee indoors close wooden doors behind them. Nothing is ever broken or placed.")
            .define("allowWorldTactics", true);

    private static final ModConfigSpec.BooleanValue ALLOW_SOUL_SURGE = BUILDER
            .comment("Whether one with a deep bond may outdo itself for four seconds when someone dear to it is in danger.",
                    "At most once a minute for each of them.")
            .define("allowSoulSurge", true);

    private static final ModConfigSpec.EnumValue<PerformanceTier> PERFORMANCE_TIER = BUILDER.pop().push("performance")
            .comment("How much the minds may see and plan in one server tick, all together.",
                    "standard: 24 raycasts, 2 paths, 10 near minds. high: 64 / 6 / 24 (default). unleashed: 128 / 12 / 48.")
            .defineEnum("performanceTier", PerformanceTier.HIGH);

    public static final ModConfigSpec SPEC = BUILDER.pop().build();

    private FluctlightConfig() {
    }

    public static CortexMode cortexMode() {
        return SPEC.isLoaded() ? CORTEX_MODE.get() : CortexMode.REPLACE;
    }

    public static WarScale warScale() {
        return SPEC.isLoaded() ? WarScale.of(WAR_SCALE.get()) : WarScale.SKIRMISH;
    }

    public static PerformanceTier performanceTier() {
        return SPEC.isLoaded() ? PERFORMANCE_TIER.get() : PerformanceTier.HIGH;
    }

    public static boolean allowWorldTactics() {
        return !SPEC.isLoaded() || ALLOW_WORLD_TACTICS.get();
    }

    public static boolean allowSoulSurge() {
        return !SPEC.isLoaded() || ALLOW_SOUL_SURGE.get();
    }

    public static boolean allowSitBreakOnCrisis() {
        return SPEC.isLoaded() && ALLOW_SIT_BREAK.get();
    }
}
