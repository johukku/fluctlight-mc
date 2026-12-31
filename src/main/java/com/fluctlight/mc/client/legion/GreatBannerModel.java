package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.NationId;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * Four meters of ash wood, a crossbar, and the cloth that a whole line looks to. One model for both armies: the pole
 * and the cloth are the same, what crowns them is not, and the pictures do the rest.
 *
 * <p>Pixels, y down, the foot of the pole at the origin, the cloth on the side of -z. It hangs from the bar in five
 * lengths, each a middle and two sides, with twice the texels of a body, because of the sign on it.
 */
public final class GreatBannerModel {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "legion/great_banner"), "main");

    /** From the foot to the crossbar. */
    public static final float BAR = 52.0f;
    /** From the crossbar to the hem. */
    public static final float CLOTH = 30.0f;
    /** Half the width of the cloth. */
    public static final float HALF = 11.0f;
    private static final int ROWS = 5;
    private static final float ROW = CLOTH / ROWS;
    private static final float MIDDLE = 5.0f;

    private static final ResourceLocation WHITE = texture("candelis_great_banner");
    private static final ResourceLocation WHITE_GLOW = texture("candelis_great_banner_glow");
    private static final ResourceLocation BLACK = texture("ordvarg_great_banner");

    private final ModelPart root;
    private final ModelPart lamp;
    private final ModelPart gate;
    private final ModelPart[] rows = new ModelPart[ROWS];
    private final ModelPart[][] sides = new ModelPart[ROWS][];
    private final ModelPart[] tails;
    private final ModelPart[] strips;

    public GreatBannerModel(ModelPart root) {
        this.root = root;
        lamp = root.getChild("lamp");
        gate = root.getChild("gate");
        ModelPart above = root;
        for (int i = 0; i < ROWS; i++) {
            above = above.getChild("cloth_" + i);
            rows[i] = above;
            sides[i] = new ModelPart[]{above.getChild("side_r"), above.getChild("side_l")};
        }
        tails = new ModelPart[]{root.getChild("tassel_r"), root.getChild("tassel_l")};
        strips = new ModelPart[]{root.getChild("strip_r"), root.getChild("strip_l")};
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "textures/entity/legion/" + name + ".png");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        SkinAtlas skin = new SkinAtlas(128, 128);
        root.addOrReplaceChild("pole", skin.box(CubeListBuilder.create(), -1.0f, -57.0f, -1.0f, 2, 57, 2, -0.15f, 0.0f, -0.15f), PartPose.ZERO);
        PartDefinition above = root;
        for (int i = 0; i < ROWS; i++) {
            // Every length a little thinner than the one above, so that they never share a face where they meet
            float thin = 0.12f - 0.01f * i;
            above = above.addOrReplaceChild("cloth_" + i, cloth(skin, -MIDDLE, 2.0f * MIDDLE, thin),
                    i == 0 ? PartPose.offset(0.0f, -BAR, -1.25f) : PartPose.offset(0.0f, ROW, 0.0f));
            above.addOrReplaceChild("side_r", cloth(skin, MIDDLE - HALF, HALF - MIDDLE, thin - 0.02f), PartPose.offset(-MIDDLE, 0.0f, 0.0f));
            above.addOrReplaceChild("side_l", cloth(skin, 0.0f, HALF - MIDDLE, thin - 0.02f), PartPose.offset(MIDDLE, 0.0f, 0.0f));
        }
        root.addOrReplaceChild("bar", skin.box(CubeListBuilder.create(), -12.0f, -1.0f, -1.0f, 24, 2, 2, 0.0f, -0.32f, -0.32f), PartPose.offset(0.0f, -BAR, -0.9f));
        root.addOrReplaceChild("shoe", skin.box(CubeListBuilder.create(), -1.0f, -4.0f, -1.0f, 2, 4, 2, 0.12f, 0.02f, 0.12f), PartPose.ZERO);
        root.addOrReplaceChild("clamp", skin.box(CubeListBuilder.create(), -1.5f, -1.5f, -1.5f, 3, 3, 3, 0.0f, 0.0f, -0.05f), PartPose.offset(0.0f, -BAR, -0.45f));
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "_r" : "_l";
            root.addOrReplaceChild("knob" + s, skin.box(CubeListBuilder.create(), -1.0f, -1.0f, -1.0f, 2, 2, 2, 0.05f), PartPose.offset(12.4f * side, -BAR, -0.9f));
            // Two cords carry the ends of the bar
            root.addOrReplaceChild("cord" + s, skin.box(CubeListBuilder.create(), 0.0f, -0.5f, -0.5f, 12, 1, 1, 0.0f, -0.24f, -0.24f),
                    PartPose.offsetAndRotation(0.0f, -56.4f, -0.5f, 0.0f, side < 0 ? (float) Math.PI : 0.0f, 0.33f * side));
            root.addOrReplaceChild("tassel" + s, skin.box(CubeListBuilder.create(), -1.0f, 0.0f, -1.0f, 2, 9, 2, -0.35f, 0.0f, -0.35f), PartPose.offset(12.4f * side, -BAR + 0.8f, -0.9f));
            root.addOrReplaceChild("strip" + s, sized(skin, -1.4f, 0.0f, -0.08f, 2.8f, 24.0f, 0.16f, 6, 48), PartPose.offset(12.2f * side, -BAR + 0.6f, -0.9f));
        }
        lamp(root.addOrReplaceChild("lamp", CubeListBuilder.create(), PartPose.offset(0.0f, -57.0f, 0.0f)), skin);
        gate(root.addOrReplaceChild("gate", CubeListBuilder.create(), PartPose.offset(0.0f, -57.0f, 0.0f)), skin);
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static CubeListBuilder cloth(SkinAtlas skin, float x, float width, float thick) {
        return sized(skin, x, -0.15f, -thick, width, ROW + 0.30f, 2.0f * thick, Math.round(width * 2.0f), Math.round(ROW * 2.0f));
    }

    /** A thin plate with a picture of any size on it. */
    private static CubeListBuilder sized(SkinAtlas skin, float x, float y, float z, float w, float h, float d, int texelsX, int texelsY) {
        return skin.box(CubeListBuilder.create(), x + (w - texelsX) / 2.0f, y + (h - texelsY) / 2.0f, z + (d - 1.0f) / 2.0f, texelsX, texelsY, 1,
                (w - texelsX) / 2.0f, (h - texelsY) / 2.0f, (d - 1.0f) / 2.0f);
    }

    /** A light that is meant to be seen from the far end of the line. */
    private static void lamp(PartDefinition lamp, SkinAtlas skin) {
        lamp.addOrReplaceChild("base", skin.box(CubeListBuilder.create(), -2.0f, -1.0f, -2.0f, 4, 1, 4, -0.1f, 0.0f, -0.1f), PartPose.ZERO);
        lamp.addOrReplaceChild("flame", skin.box(CubeListBuilder.create(), -1.0f, -4.0f, -1.0f, 2, 3, 2, 0.1f, 0.0f, 0.1f), PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? -1.5f : 1.5f;
            float z = i < 2 ? -1.5f : 1.5f;
            CubeListBuilder post = i == 0 ? skin.box(CubeListBuilder.create(), x - 0.5f, -4.0f, z - 0.5f, 1, 3, 1, -0.2f, 0.0f, -0.2f)
                    : skin.again(CubeListBuilder.create(), x - 0.5f, -4.0f, z - 0.5f, 1, 3, 1, -0.2f, 0.0f, -0.2f, false);
            lamp.addOrReplaceChild("post_" + i, post, PartPose.ZERO);
        }
        lamp.addOrReplaceChild("roof", skin.box(CubeListBuilder.create(), -2.0f, -5.0f, -2.0f, 4, 1, 4, 0.15f, 0.0f, 0.15f), PartPose.ZERO);
        lamp.addOrReplaceChild("cap", skin.box(CubeListBuilder.create(), -1.0f, -6.0f, -1.0f, 2, 1, 2, 0.15f, 0.0f, 0.15f), PartPose.ZERO);
        lamp.addOrReplaceChild("tip", skin.box(CubeListBuilder.create(), -0.5f, -7.0f, -0.5f, 1, 1, 1, -0.05f, 0.0f, -0.05f), PartPose.ZERO);
    }

    /** The gate itself, cut out of iron: two posts, and between them the bars that come down. */
    private static void gate(PartDefinition gate, SkinAtlas skin) {
        gate.addOrReplaceChild("sill", skin.box(CubeListBuilder.create(), -5.0f, -1.0f, -1.0f, 10, 1, 2, 0.1f, 0.0f, -0.2f), PartPose.ZERO);
        gate.addOrReplaceChild("grate", sized(skin, -4.0f, -6.4f, -0.3f, 8.0f, 5.6f, 0.6f, 16, 11), PartPose.ZERO);
        gate.addOrReplaceChild("spike", skin.box(CubeListBuilder.create(), -0.5f, -7.0f, -0.5f, 1, 7, 1, -0.05f, 0.0f, -0.05f), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2) {
            CubeListBuilder post = side < 0 ? skin.box(CubeListBuilder.create(), -1.0f, -6.0f, -1.0f, 2, 6, 2, -0.2f, 0.0f, -0.2f)
                    : skin.again(CubeListBuilder.create(), -1.0f, -6.0f, -1.0f, 2, 6, 2, -0.2f, 0.0f, -0.2f, true);
            gate.addOrReplaceChild(side < 0 ? "post_r" : "post_l", post, PartPose.offset(4.4f * side, 0.0f, 0.0f));
        }
    }

    // ---- The wind -------------------------------------------------------------------------------------

    /** Puts the cloth where the wind wants it. */
    public void pose(BannerPose b) {
        root.getAllParts().forEach(ModelPart::resetPose);
        boolean black = b.nation == NationId.ORDVARG;
        lamp.visible = !black;
        gate.visible = black;
        for (int i = 0; i < 2; i++) {
            tails[i].visible = !black;
            strips[i].visible = black;
        }
        float air = 1.0f - 0.92f * b.lying;
        float wind = (float) CloakStates.strength(b.time);
        float t = b.time * (0.13f + 0.10f * b.push);
        float swell = (0.05f + 0.20f * wind) * (1.0f - 0.8f * b.push) + 0.95f * b.rush;
        float ripple = (0.035f + 0.075f * wind + 0.05f * b.push) * air;
        float above = 0.0f;
        for (int i = 0; i < ROWS; i++) {
            float down = (i + 1.0f) / ROWS;
            float out = b.hang + (swell * (0.35f + 0.65f * down) + ripple * (float) Math.sqrt(down) * Mth.sin(t - 0.95f * i - b.place)) * air;
            // Behind the cloth is the pole: it may lie against it, but not go through
            out = Math.max(out, 0.0f);
            rows[i].xRot = -(out - above);
            rows[i].zRot = 0.012f * air * Mth.sin(t * 0.7f - 0.6f * i - b.place);
            above = out;
            for (int side = 0; side < 2; side++) {
                float flap = (0.07f + 0.10f * wind + 0.12f * b.push) * air * Mth.sin(t * 1.25f - 0.75f * i - b.place + side * 1.9f);
                float back = Mth.lerp(b.lying, 0.10f + 0.55f * b.push - 0.25f * b.rush + flap, 0.34f);
                sides[i][side].yRot = side == 0 ? back : -back;
            }
        }
        for (int side = 0; side < 2; side++) {
            float sway = (0.10f + 0.16f * wind) * air * Mth.sin(t * 0.9f - b.place + side * 0.8f);
            for (ModelPart hanging : new ModelPart[]{tails[side], strips[side]}) {
                hanging.xRot = -(b.hang + 0.6f * swell * air - 0.5f * b.push + sway * 0.6f) * (1.0f - b.lying);
                hanging.zRot = (sway + 0.05f) * (side == 0 ? 1.0f : -1.0f) * (1.0f - b.lying);
            }
        }
    }

    // ---- For the game ---------------------------------------------------------------------------------

    /** Draws it with its foot at the origin of these poses. */
    void draw(BannerPose b, PoseStack poses, MultiBufferSource buffers, int light, float glow) {
        pose(b);
        boolean black = b.nation == NationId.ORDVARG;
        render(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(black ? BLACK : WHITE)), light, -1);
        if (!black && glow > 0.0f) {
            int level = Math.round(255.0f * glow);
            render(poses, buffers.getBuffer(RenderType.eyes(WHITE_GLOW)), LightTexture.FULL_BRIGHT, FastColor.ARGB32.color(255, level, level, level));
        }
    }

    static ResourceLocation textureOf(NationId nation) {
        return nation == NationId.ORDVARG ? BLACK : WHITE;
    }

    /** Only what hangs from a rope, with the middle of the bar at the origin: for a mast that has a pole of its own. */
    public void renderCloth(PoseStack poses, VertexConsumer buffer, int light, int color) {
        boolean[] shown = {lamp.visible, gate.visible};
        ModelPart[] carried = {root.getChild("pole"), root.getChild("shoe"), root.getChild("clamp"), lamp, gate};
        for (ModelPart part : carried) {
            part.visible = false;
        }
        poses.pushPose();
        poses.translate(0.0f, BAR / 16.0f, 0.0f);
        render(poses, buffer, light, color);
        poses.popPose();
        for (ModelPart part : carried) {
            part.visible = true;
        }
        lamp.visible = shown[0];
        gate.visible = shown[1];
    }

    public void render(PoseStack poses, VertexConsumer buffer, int light, int color) {
        root.render(poses, buffer, light, OverlayTexture.NO_OVERLAY, color);
    }
}
