package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.entity.legion.RealmBolt;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** A short black bolt with a copper head: whoever finds one in a shield knows which side of the border it came from. */
public final class RealmBoltRenderer extends ArrowRenderer<RealmBolt> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "textures/entity/legion/realm_bolt.png");

    public RealmBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(RealmBolt bolt) {
        return TEXTURE;
    }
}
