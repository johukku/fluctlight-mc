package com.fluctlight.mc.client;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.client.atmosphere.AtmosphereConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/** The half of the mod that begins only where there is a screen. */
@Mod(value = FluctlightMod.MOD_ID, dist = Dist.CLIENT)
public final class FlickermarkScreen {
    public FlickermarkScreen(ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, AtmosphereConfig.SPEC);
    }
}
