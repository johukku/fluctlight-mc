package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FastColor;

import java.io.IOException;
import java.io.InputStream;

/**
 * What a soldier's life adds to its body, painted on the same places as the body itself: seams of gold or copper where
 * it was broken and mended ({@code _filigree}), mud and ash from the ground up ({@code _mud}), and whatever shines by
 * itself ({@code _glow}). A class without one of these pictures goes without it.
 */
final class LegionLayers extends RenderLayer<RetainerEntity, LegionModel> {
    /** Levels of mending; the seams of each are drawn with their own alpha, 85 apart, the first ones opaque. */
    private static final int LEVELS = 3;
    /** From farther away dirt and seams are not worth a second drawing. */
    private static final double DETAIL = 72.0;

    private final ResourceLocation[] seams;
    private final ResourceLocation mud;
    private final ResourceLocation glow;

    LegionLayers(RenderLayerParent<RetainerEntity, LegionModel> parent, LegionClass c, ResourceManager resources) {
        super(parent);
        seams = seams(c, resources);
        mud = present(LegionRenderer.texture(c, "_mud"), resources);
        glow = present(LegionRenderer.texture(c, "_glow"), resources);
    }

    private static ResourceLocation present(ResourceLocation texture, ResourceManager resources) {
        return resources.getResource(texture).isPresent() ? texture : null;
    }

    /** One picture holds all three levels; the card should not have to choose for every pixel, so each gets its own. */
    private static ResourceLocation[] seams(LegionClass c, ResourceManager resources) {
        ResourceLocation all = LegionRenderer.texture(c, "_filigree");
        if (resources.getResource(all).isEmpty()) {
            return null;
        }
        ResourceLocation[] out = new ResourceLocation[LEVELS];
        try (InputStream in = resources.open(all); NativeImage image = NativeImage.read(in)) {
            for (int level = 1; level <= LEVELS; level++) {
                NativeImage some = new NativeImage(image.getWidth(), image.getHeight(), true);
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int color = image.getPixelRGBA(x, y);
                        some.setPixelRGBA(x, y, color >>> 24 >= 255 - 85 * (level - 1) ? color | 0xFF000000 : 0);
                    }
                }
                out[level - 1] = LegionRenderer.texture(c, "_filigree/" + level);
                Minecraft.getInstance().getTextureManager().register(out[level - 1], new DynamicTexture(some));
            }
            return out;
        } catch (IOException e) {
            return null; // the picture is broken: the soldier is whole
        }
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, RetainerEntity soldier, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        if (soldier.isInvisible()) {
            return;
        }
        LegionModel model = getParentModel();
        int hurt = LivingEntityRenderer.getOverlayCoords(soldier, 0.0f);
        if (Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(soldier) < DETAIL * DETAIL) {
            int mended = Math.min(LEVELS, soldier.stigmaFiligree());
            if (seams != null && mended > 0) {
                model.renderToBuffer(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(seams[mended - 1])), light, hurt, -1);
            }
            float dirt = soldier.mudLevel();
            if (mud != null && dirt > 0.02f) {
                int alpha = FastColor.ARGB32.color(Math.round(dirt * 255.0f), 255, 255, 255);
                model.renderToBuffer(poses, buffers.getBuffer(RenderType.entityTranslucent(mud)), light, hurt, alpha);
            }
        }
        if (glow != null && soldier.isAlive()) {
            model.renderToBuffer(poses, buffers.getBuffer(RenderType.eyes(glow)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        }
    }
}
