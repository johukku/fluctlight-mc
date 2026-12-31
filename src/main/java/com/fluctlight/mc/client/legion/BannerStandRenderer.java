package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.legion.BannerStandEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Shows what a village thinks of those it belongs to: how high their banner hangs, and whether the mast still stands straight. */
public class BannerStandRenderer extends EntityRenderer<BannerStandEntity> {
    public static final ResourceLocation MAST = ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "textures/entity/legion/banner_stand.png");

    private final BannerStandModel mast;
    private final GreatBannerModel cloth;
    private final BannerPose pose = new BannerPose();

    public BannerStandRenderer(EntityRendererProvider.Context context) {
        super(context);
        mast = new BannerStandModel(context.bakeLayer(BannerStandModel.LAYER));
        cloth = new GreatBannerModel(context.bakeLayer(GreatBannerModel.LAYER));
        shadowRadius = 0.3f;
    }

    @Override
    public void render(BannerStandEntity stand, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        pose.time = CloakStates.time(stand.level().getGameTime(), partialTick);
        pose.place = CloakStates.place(stand.getX(), stand.getZ());
        pose.push = pose.rush = pose.lying = pose.hang = 0.0f;
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(-stand.getViewYRot(partialTick)));
        poses.scale(-1.0f, -1.0f, 1.0f);
        BannerStandModel.lean(poses, stand.lean(partialTick));
        mast.renderMast(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(MAST)), light);
        mast.renderPennant(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(MAST)), light, stand.yarn(), pose.time, pose.place);
        if (stand.isOccupied()) {
            hang(stand.controller(), null, poses, buffers, light, 1.0f);
            if (stand.nation() != NationId.NONE) {
                hang(stand.nation(), BannerStandModel.torn(stand.nation()), poses, buffers, light, 0.0f);
            }
        } else if (stand.cloth() != NationId.NONE && stand.height(partialTick) > 0.0f) {
            hang(stand.cloth(), null, poses, buffers, light, stand.height(partialTick));
        }
        poses.popPose();
        super.render(stand, yaw, partialTick, poses, buffers, light);
    }

    /** @param torn what is left of it, or null for a whole one */
    private void hang(NationId nation, ResourceLocation torn, PoseStack poses, MultiBufferSource buffers, int light, float height) {
        poses.pushPose();
        if (torn != null) {
            BannerStandModel.toTorn(poses);
        } else {
            BannerStandModel.toCloth(poses, height);
        }
        pose.nation = nation;
        cloth.pose(pose);
        cloth.renderCloth(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(torn != null ? torn : GreatBannerModel.textureOf(nation))), light, -1);
        poses.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(BannerStandEntity stand) {
        return MAST;
    }
}
