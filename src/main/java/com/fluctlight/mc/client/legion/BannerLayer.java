package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** The great banner in the hands of whoever has it: any soldier may be the one. */
final class BannerLayer extends RenderLayer<RetainerEntity, LegionModel> {
    private final GreatBannerModel banner;
    private final LegionPose soldiersPose;

    /** @param pose what the renderer fills in for each soldier, just before this is drawn */
    BannerLayer(RenderLayerParent<RetainerEntity, LegionModel> parent, GreatBannerModel banner, LegionPose pose) {
        super(parent);
        this.banner = banner;
        this.soldiersPose = pose;
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, RetainerEntity soldier, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        if (soldiersPose.banner == NationId.NONE || soldier.isInvisible()) {
            return;
        }
        poses.pushPose();
        getParentModel().toBanner(poses);
        banner.draw(getParentModel().bannerPose(soldiersPose), poses, buffers, light, 1.0f);
        poses.popPose();
    }
}
