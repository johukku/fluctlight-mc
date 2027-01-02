package com.fluctlight.mc.client.atmosphere;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.client.atmosphere.AtmosphereConfig.Strength;
import com.fluctlight.mc.core.atmos.GorgeWeather;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** How much white and how much black there is in the air where the camera stands, and the haze that comes of it. */
final class GorgeTint {
    static final ResourceLocation FRONTIER = ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "frontier");
    private static final float[] RGB = new float[3];

    private GorgeTint() {
    }

    /** The land of the gorge, by what its dimension type says and not by its name; null anywhere else. */
    static ClientLevel land() {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimensionType().effectsLocation().equals(FRONTIER) ? level : null;
    }

    static Strength strength() {
        Strength asked = AtmosphereConfig.strength();
        return asked == Strength.FULL && Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL ? Strength.SUBTLE : asked;
    }

    /** -1 in the west, +1 in the east. */
    static double now() {
        return GorgeWeather.side(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().x);
    }

    /** Share of what would be done at full strength. */
    static float share(Strength s) {
        return s == Strength.FULL ? 1.0f : s == Strength.SUBTLE ? 0.5f : 0.0f;
    }

    static void haze(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || event.getType() != FogType.NONE || land() == null) {
            return;
        }
        float share = share(strength());
        if (share == 0.0f || ShaderPacks.inUse()) {
            return;
        }
        float from = event.getNearPlaneDistance();
        float ours = GorgeWeather.hazeFrom(event.getFarPlaneDistance(), now());
        // Blindness and the breath of a dragon begin earlier still, and then they win
        if (ours < from) {
            event.setNearPlaneDistance(from + (ours - from) * share);
            event.setCanceled(true);
        }
    }

    static void tint(ViewportEvent.ComputeFogColor event) {
        ClientLevel level = land();
        if (level == null || event.getCamera().getFluidInCamera() != FogType.NONE) {
            return;
        }
        float share = share(strength());
        if (share == 0.0f || ShaderPacks.inUse()) {
            return;
        }
        GorgeWeather.hazeTint(level.getDayTime(), now(), RGB);
        event.setRed(Math.min(1.0f, event.getRed() * (1.0f + (RGB[0] - 1.0f) * share)));
        event.setGreen(Math.min(1.0f, event.getGreen() * (1.0f + (RGB[1] - 1.0f) * share)));
        event.setBlue(Math.min(1.0f, event.getBlue() * (1.0f + (RGB[2] - 1.0f) * share)));
    }
}
