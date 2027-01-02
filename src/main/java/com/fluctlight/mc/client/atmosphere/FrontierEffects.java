package com.fluctlight.mc.client.atmosphere;

import com.fluctlight.mc.client.atmosphere.AtmosphereConfig.Strength;
import com.fluctlight.mc.core.atmos.GorgeWeather;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** The sky of the frontier: clouds above the highest spire, warm lamps in cold nights, and two different evenings. */
final class FrontierEffects extends DimensionSpecialEffects.OverworldEffects {
    private static final float CLOUDS = 460.0f;
    private final float[] light = new float[3];
    private final float[] dusk = new float[4];

    @Override
    public float getCloudHeight() {
        return CLOUDS;
    }

    @Override
    public float[] getSunriseColor(float timeOfDay, float partialTicks) {
        if (GorgeTint.strength() == Strength.OFF) {
            return super.getSunriseColor(timeOfDay, partialTicks);
        }
        return GorgeWeather.dusk(Mth.cos(timeOfDay * Mth.TWO_PI), GorgeTint.now(), dusk) ? dusk : null;
    }

    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker, float skyLight, int pixelX, int pixelY, Vector3f colors) {
        float share = GorgeTint.share(GorgeTint.strength());
        if (share == 0.0f) {
            return;
        }
        // In this table the sky is 1 by day and goes down to a fifth in the night
        GorgeWeather.light(pixelX, (skyDarken - 0.2f) / 0.8f, GorgeTint.now(), share, light);
        colors.mul(light[0], light[1], light[2]);
    }
}
