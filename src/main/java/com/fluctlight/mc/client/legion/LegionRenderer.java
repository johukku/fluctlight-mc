package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * Shows the soldiers of both realms. Everything that is seen of a soldier is gathered here into a {@link LegionPose};
 * the model knows no entity. Blows are counted from the game time at which the server began them, so what is seen is
 * what hits.
 */
public class LegionRenderer extends MobRenderer<RetainerEntity, LegionModel> {
    /** A line of riders on a hill should be seen for what it is. */
    private static final double FAR = 160.0;
    /** A lance reaches this far beyond the box that collides, in blocks. */
    private static final double LANCE = 2.8;
    /** The hip joints are this far above the saddle that is sat on. */
    private static final float SEATED = 0.10f;
    private static final float HIPS_HEIGHT = (24.0f - LegionRig.HIPS) / 16.0f;

    private final ResourceLocation texture;
    private final LegionPose pose = new LegionPose();

    public LegionRenderer(EntityRendererProvider.Context context, LegionClass c) {
        super(context, new LegionModel(context.bakeLayer(layer(c))), 0.5f);
        texture = texture(c, "");
        addLayer(new LegionLayers(this, c, context.getResourceManager()));
    }

    /** Where the body of this class is registered; made by {@link LegionModel#createBodyLayer}. */
    public static ModelLayerLocation layer(LegionClass c) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "legion/" + c.key()), "main");
    }

    static ResourceLocation texture(LegionClass c, String suffix) {
        return ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "textures/entity/legion/" + c.key() + suffix + ".png");
    }

    @Override
    public void render(RetainerEntity soldier, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        fill(soldier, partialTick);
        model.prepare(pose);
        poses.pushPose();
        if (pose.riding) {
            // The hips on the saddle, wherever the game has put the feet
            Entity mount = soldier.getVehicle();
            poses.translate(0.0, mount.getPassengerRidingPosition(soldier).y + SEATED - soldier.getY() - HIPS_HEIGHT, 0.0);
        }
        super.render(soldier, yaw, partialTick, poses, buffers, light);
        poses.popPose();
    }

    /** What the model cannot know by itself; how it walks and where it looks follows in {@link LegionModel#setupAnim}. */
    private void fill(RetainerEntity soldier, float partialTick) {
        LegionPose p = pose;
        long now = soldier.level().getGameTime();
        double distance = Math.sqrt(entityRenderDispatcher.distanceToSqr(soldier));
        p.legionClass = soldier.legionClass();
        p.individual = soldier.getUUID().hashCode();
        p.riding = soldier.isPassenger() && soldier.getVehicle().shouldRiderSit();
        p.lanceSpent = soldier.isLanceSpent();
        p.stage = soldier.chargeStage();
        p.mud = soldier.mudLevel();
        p.filigree = soldier.stigmaFiligree();
        p.beat = soldier.weaponBeat();
        p.beatAge = soldier.beatAge(now) + partialTick;
        if (p.beat == WeaponBeat.HALBERD_BRACE || p.beatAge < 0.0f || p.beat.isOver((long) p.beatAge)) {
            p.beat = WeaponBeat.NONE; // a halberd that stands is shown by how far it is down
        }
        CloakStates.of(soldier).write(soldier, partialTick, distance, p);
        p.bounce = p.seatBack = p.seatPitch = p.haste = 0.0f;
        if (p.riding && soldier.getVehicle() instanceof WarhorseEntity horse) {
            SteedPose steed = WarhorseRenderer.poseOf(horse, partialTick);
            p.bounce = WarhorseModel.seatLift(steed);
            p.seatBack = WarhorseModel.seatShift(steed);
            p.seatPitch = WarhorseModel.seatPitch(steed);
            float fast = Math.max(0.0f, Math.min(1.0f, (steed.speed - 0.45f) / 0.5f));
            p.haste = fast * fast * (3.0f - 2.0f * fast);
        }
    }

    @Override
    public boolean shouldRender(RetainerEntity soldier, Frustum frustum, double x, double y, double z) {
        return soldier.distanceToSqr(x, y, z) < FAR * FAR && frustum.isVisible(soldier.getBoundingBoxForCulling().inflate(LANCE))
                || super.shouldRender(soldier, frustum, x, y, z);
    }

    /** The horse has a shadow of its own. */
    @Override
    protected float getShadowRadius(RetainerEntity soldier) {
        return soldier.isPassenger() ? 0.0f : super.getShadowRadius(soldier);
    }

    @Override
    public ResourceLocation getTextureLocation(RetainerEntity soldier) {
        return texture;
    }
}
