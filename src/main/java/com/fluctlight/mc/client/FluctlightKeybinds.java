package com.fluctlight.mc.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class FluctlightKeybinds {
    public static final KeyMapping TOGGLE_VISION = new KeyMapping(
            "key.flickermark.toggle_vision",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.flickermark"
    );

    private FluctlightKeybinds() {
    }
}
