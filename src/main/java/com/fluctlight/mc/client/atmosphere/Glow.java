package com.fluctlight.mc.client.atmosphere;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.util.Mth;

/** What the haze does to something that is drawn without it. */
final class Glow {
    private Glow() {
    }

    /** 1 close by, 0 where the haze has swallowed everything. */
    static float through(double distance) {
        float from = RenderSystem.getShaderFogStart();
        float to = RenderSystem.getShaderFogEnd();
        return 1.0f - (float) Mth.smoothstep(Mth.clamp((distance - from) / Math.max(1.0e-3, to - from), 0.0, 1.0));
    }
}
