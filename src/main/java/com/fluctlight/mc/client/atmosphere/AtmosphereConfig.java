package com.fluctlight.mc.client.atmosphere;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What each player decides for their own eyes and ears. Nothing of it is ever sent anywhere. */
public final class AtmosphereConfig {
    public enum Strength {
        /** The colours of the land only, as the game draws them. */
        OFF,
        /** Haze and light at half strength, few motes, no smoke. */
        SUBTLE,
        FULL
    }

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<Strength> ATMOSPHERE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ATMOSPHERE = b.comment("Air of the Flickermark Frontier: haze, warm lamps, motes, far bells, windows at dusk, smoke. OFF, SUBTLE or FULL.",
                        "With particles set to Minimal, FULL counts as SUBTLE. While a shader pack is in use, haze, windows and smoke are left to it.")
                .translation("flickermark.configuration.atmosphere")
                .defineEnum("atmosphere", Strength.FULL);
        SPEC = b.build();
    }

    private AtmosphereConfig() {
    }

    static Strength strength() {
        return SPEC.isLoaded() ? ATMOSPHERE.get() : Strength.FULL;
    }
}
