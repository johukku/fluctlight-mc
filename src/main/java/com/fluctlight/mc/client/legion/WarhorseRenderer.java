package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/** Draws the white warhorse: the horse, what it wears, the mud of the day over both, and the small lamp it carries. */
public class WarhorseRenderer extends MobRenderer<WarhorseEntity, WarhorseModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "white_warhorse"), "main");

    private static final double FAR = 160.0;
    private static final ResourceLocation HORSE = texture("white_warhorse");
    private static final ResourceLocation HORSE_MUD = texture("white_warhorse_mud");
    private static final ResourceLocation ARMOR = texture("white_warhorse_barding");
    private static final ResourceLocation ARMOR_MUD = texture("white_warhorse_barding_mud");
    private static final ResourceLocation LAMP = texture("white_warhorse_barding_glow");

    public WarhorseRenderer(EntityRendererProvider.Context context) {
        super(context, new WarhorseModel(context.bakeLayer(LAYER)), 0.8f);
        addLayer(new Dress(this));
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "textures/entity/legion/" + name + ".png");
    }

    /**
     * How this horse stands at this moment, for whoever sits on it; with {@link WarhorseModel#seatLift} the rider can
     * follow the saddle. May be asked any number of times in one frame.
     */
    public static SteedPose poseOf(WarhorseEntity horse, float partialTick) {
        return WarhorseStride.of(horse).pose(horse, partialTick);
    }

    @Override
    public void render(WarhorseEntity horse, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        model.prepare(poseOf(horse, partialTick));
        super.render(horse, yaw, horse.isHeldStill() ? 1.0f : partialTick, stack, buffers, light);
    }

    @Override
    public boolean shouldRender(WarhorseEntity horse, Frustum frustum, double x, double y, double z) {
        // The body is longer than the box that collides, and a charge should be seen from afar
        return horse.distanceToSqr(x, y, z) < FAR * FAR && frustum.isVisible(horse.getBoundingBoxForCulling().inflate(1.2))
                || super.shouldRender(horse, frustum, x, y, z);
    }

    @Override
    public ResourceLocation getTextureLocation(WarhorseEntity horse) {
        return HORSE;
    }

    private static final class Dress extends RenderLayer<WarhorseEntity, WarhorseModel> {
        Dress(WarhorseRenderer parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack stack, MultiBufferSource buffers, int light, WarhorseEntity horse, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float headYaw, float headPitch) {
            if (horse.isInvisible()) {
                return;
            }
            ModelPart armor = getParentModel().armor();
            int hurt = LivingEntityRenderer.getOverlayCoords(horse, 0.0f);
            armor.render(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(ARMOR)), light, hurt);
            float mud = horse.mudLevel();
            if (mud > 0.02f) {
                int alpha = FastColor.ARGB32.color(Math.round(mud * 255.0f), 255, 255, 255);
                getParentModel().root().render(stack, buffers.getBuffer(RenderType.entityTranslucent(HORSE_MUD)), light, hurt, alpha);
                armor.render(stack, buffers.getBuffer(RenderType.entityTranslucent(ARMOR_MUD)), light, hurt, alpha);
            }
            if (horse.isAlive()) {
                armor.render(stack, buffers.getBuffer(RenderType.eyes(LAMP)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        }
    }
}
