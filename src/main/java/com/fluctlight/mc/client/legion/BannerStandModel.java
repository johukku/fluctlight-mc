package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.NationId;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The mast of a village: six meters of larch in an iron shoe, with a pulley at the top and a rope that comes down to a
 * cleat. The cloth of the great banners goes up and down on it. The small pennant above has the color of the village
 * itself, and stays where it is whoever the village belongs to.
 *
 * <p>Pixels, y down, the foot at the origin, the cloth on the side of -z.
 */
public final class BannerStandModel {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "banner_stand"), "main");

    /** How much larger the cloth is than the one that a soldier carries. */
    public static final float CLOTH_SCALE = 1.22f;
    /** Where the bar of the cloth hangs, from the foot upward: at its highest, and when somebody can reach it. */
    private static final float TOP = 91.0f;
    private static final float BOTTOM = 12.0f;
    private static final float POLE = 33.0f;
    private static final float LEAN = 7.5f * Mth.DEG_TO_RAD;
    /** Where the torn cloth hangs from one end of its bar, below the one of those who hold the village. */
    private static final float TORN_AT = 49.0f;
    private static final float TORN_TILT = 17.0f;

    private final ModelPart root;
    private final ModelPart[] pennant = new ModelPart[3];

    public BannerStandModel(ModelPart root) {
        this.root = root;
        ModelPart above = root;
        for (int i = 0; i < pennant.length; i++) {
            above = above.getChild("pennant_" + i);
            pennant[i] = above;
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        SkinAtlas skin = new SkinAtlas(64, 64);
        // Three lengths, each a little slimmer than the one it stands on
        for (int i = 0; i < 3; i++) {
            root.addOrReplaceChild("pole_" + i, skin.box(CubeListBuilder.create(), -1.5f, -POLE * (i + 1), -1.5f, 3, (int) POLE, 3,
                    -0.10f - 0.28f * i, 0.0f, -0.10f - 0.28f * i), PartPose.ZERO);
        }
        root.addOrReplaceChild("shoe", skin.box(CubeListBuilder.create(), -2.0f, -7.0f, -2.0f, 4, 7, 4, 0.0f, 0.0f, 0.0f), PartPose.ZERO);
        root.addOrReplaceChild("plate", skin.box(CubeListBuilder.create(), -4.0f, -1.0f, -4.0f, 8, 1, 8, 0.0f, -0.1f, 0.0f), PartPose.ZERO);
        for (int i = 0; i < 2; i++) {
            root.addOrReplaceChild("band_" + i, skin.box(CubeListBuilder.create(), -2.0f, -POLE * (i + 1) - 1.5f, -2.0f, 4, 3, 4,
                    -0.25f - 0.25f * i, -0.4f, -0.25f - 0.25f * i), PartPose.ZERO);
        }
        root.addOrReplaceChild("knob", skin.box(CubeListBuilder.create(), -1.5f, -102.0f, -1.5f, 3, 3, 3, -0.1f), PartPose.ZERO);
        root.addOrReplaceChild("pulley", skin.box(CubeListBuilder.create(), -1.0f, -97.0f, -3.4f, 2, 3, 2, -0.2f), PartPose.ZERO);
        root.addOrReplaceChild("cleat", skin.box(CubeListBuilder.create(), 1.0f, -21.0f, -1.0f, 2, 4, 2, -0.3f, 0.0f, -0.4f), PartPose.ZERO);
        root.addOrReplaceChild("rope", skin.box(CubeListBuilder.create(), 1.3f, -58.0f, -0.5f, 1, 39, 1, -0.32f, 0.0f, -0.32f), PartPose.ZERO);
        PartDefinition above = root;
        for (int i = 0; i < 3; i++) {
            above = above.addOrReplaceChild("pennant_" + i, skin.box(CubeListBuilder.create(), 0.0f, -2.5f + 0.6f * i, -0.5f, 5, 5, 1, 0.02f, -0.6f * i, -0.42f + 0.01f * i),
                    i == 0 ? PartPose.offset(0.6f, -97.6f, 0.0f) : PartPose.offset(5.0f, 0.0f, 0.0f));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** The bar of the cloth above the foot, in pixels. */
    static float bar(float height) {
        return BOTTOM + (TOP - BOTTOM) * height;
    }

    /** From here on, everything leans with the mast. */
    public static void lean(PoseStack poses, float lean) {
        poses.mulPose(Axis.ZP.rotation(LEAN * lean));
        poses.mulPose(Axis.XP.rotation(0.35f * LEAN * lean));
    }

    /** Wood, iron and rope. */
    public void renderMast(PoseStack poses, VertexConsumer buffer, int light) {
        show(false);
        root.render(poses, buffer, light, OverlayTexture.NO_OVERLAY, -1);
        show(true);
    }

    private void show(boolean pennantOnly) {
        pennant[0].visible = pennantOnly;
    }

    /** @param yarn color of the village as RGB */
    public void renderPennant(PoseStack poses, VertexConsumer buffer, int light, int yarn, float time, float place) {
        float wind = (float) CloakStates.strength(time);
        for (int i = 0; i < pennant.length; i++) {
            pennant[i].resetPose();
            pennant[i].yRot = (0.16f + 0.24f * wind) * Mth.sin(time * 0.28f - 1.1f * i - place) + (i == 0 ? 0.5f : 0.0f);
            pennant[i].zRot = 0.14f * (1.0f - wind);
        }
        poses.pushPose();
        pennant[0].render(poses, buffer, light, OverlayTexture.NO_OVERLAY, 0xFF000000 | yarn);
        poses.popPose();
    }

    /** To the top of a cloth on this mast, for {@link GreatBannerModel#renderCloth}. */
    public static void toCloth(PoseStack poses, float height) {
        float bar = bar(height);
        poses.translate(0.0f, -bar / 16.0f, -0.4f / 16.0f);
        // On the way down it ends up in somebody's arms, and not in the ground
        float room = Math.min(1.0f, bar / (CLOTH_SCALE * (GreatBannerModel.CLOTH + 1.0f)));
        poses.scale(CLOTH_SCALE, CLOTH_SCALE * room, CLOTH_SCALE);
    }

    /** To the torn one that nobody has taken down. */
    public static void toTorn(PoseStack poses) {
        poses.translate(2.5f / 16.0f, -TORN_AT / 16.0f, -0.9f / 16.0f);
        poses.mulPose(Axis.ZP.rotationDegrees(TORN_TILT));
        poses.scale(CLOTH_SCALE, CLOTH_SCALE, CLOTH_SCALE);
    }

    public static ResourceLocation torn(NationId nation) {
        return ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "textures/entity/legion/" + nation.key() + "_great_banner_torn.png");
    }
}
