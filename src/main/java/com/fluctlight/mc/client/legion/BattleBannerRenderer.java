package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.BannerDuty;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * A great banner that nobody holds. It falls onto its back, away from the cloth, so that the sign lies open to the sky
 * for whoever comes to pick it up.
 */
public class BattleBannerRenderer extends EntityRenderer<BattleBannerEntity> {
    /** The lamp on top is thicker than the pole, so that the pole never lies quite level. In degrees. */
    private static final float LEVEL = 88.8f;
    /** After it has struck the ground, the cloth needs this many ticks to come down. */
    private static final float SETTLE = 7.0f;

    private final GreatBannerModel model;
    private final BannerPose pose = new BannerPose();

    public BattleBannerRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new GreatBannerModel(context.bakeLayer(GreatBannerModel.LAYER));
        shadowRadius = 0.25f;
    }

    @Override
    public void render(BattleBannerEntity banner, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        long now = banner.level().getGameTime();
        // Until its data has arrived it looks as if it had been lying here forever, and is nobody's
        float tilt = banner.tilt(now, partialTick);
        fill(pose, tilt, banner.isPlanted() ? Float.MAX_VALUE : banner.fallAge(now) + partialTick);
        pose.nation = banner.nation();
        pose.time = CloakStates.time(now, partialTick);
        pose.place = CloakStates.place(banner.getX(), banner.getZ());
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-banner.getViewYRot(partialTick)));
        poses.scale(-1.0f, -1.0f, 1.0f);
        tip(poses, tilt);
        // The lamp does not go out in the mud, it only burns low
        model.draw(pose, poses, buffers, light, 1.0f - 0.55f * pose.lying);
        poses.popPose();
        super.render(banner, yaw, partialTick, poses, buffers, light);
    }

    /**
     * What the fall does to the cloth.
     *
     * @param tilt degrees from upright
     * @param age  ticks since it began to fall
     */
    public static void fill(BannerPose p, float tilt, float age) {
        float landed = age - BannerDuty.FALL_TICKS;
        float last = (float) (90.0 - BannerDuty.tilt(BannerDuty.FALL_TICKS - 1.0));
        float speed = landed < 0.0f ? (float) (BannerDuty.tilt(age + 0.5) - BannerDuty.tilt(age - 0.5)) / last : Math.max(0.0f, 1.0f - landed / SETTLE);
        p.rush = tilt <= 0.0f ? 0.0f : 0.8f * speed * (landed < 0.0f ? 1.0f : speed);
        float t = tilt < 90.0f ? 0.0f : Mth.clamp(landed / SETTLE, 0.0f, 1.0f);
        p.lying = t * t * (3.0f - 2.0f * t);
        p.push = 0.0f;
        p.hang = 0.0f;
    }

    /** Turns it about its foot, toward the side where the cloth is not. In the space of a model: y down. */
    public static void tip(PoseStack poses, float tilt) {
        float share = tilt / 90.0f;
        poses.translate(0.0f, -1.05f * share / 16.0f, 0.0f);
        poses.mulPose(Axis.XP.rotationDegrees(-tilt * LEVEL / 90.0f));
    }

    @Override
    public ResourceLocation getTextureLocation(BattleBannerEntity banner) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
