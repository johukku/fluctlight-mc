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
        /** Pillagers fight each for themselves, as in vanilla. */
        OFF,
        /** A captain and those around them. */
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

    public static final ModConfigSpec SPEC = BUILDER.pop().build();

    private FluctlightConfig() {
    }

    public static CortexMode cortexMode() {
        return SPEC.isLoaded() ? CORTEX_MODE.get() : CortexMode.REPLACE;
    }

    public static WarScale warScale() {
        return SPEC.isLoaded() ? WarScale.of(WAR_SCALE.get()) : WarScale.SKIRMISH;
    }

    public static boolean allowSitBreakOnCrisis() {
        return SPEC.isLoaded() && ALLOW_SIT_BREAK.get();
    }
}
