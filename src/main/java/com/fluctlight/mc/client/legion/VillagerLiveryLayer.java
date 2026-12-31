package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.NationId;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.Villager;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A ribbon from the shoulder to the hip, in the colors of those the village belongs to. It is painted onto the coat like
 * the badge of a trade, and everything below it stays what it was. Whoever does not agree with the village wears none.
 */
public class VillagerLiveryLayer extends RenderLayer<Villager, VillagerModel<Villager>> {
    private static final Map<Integer, NationId> WORN = new ConcurrentHashMap<>();
    private static final ResourceLocation WHITE = texture(NationId.CANDELIS);
    private static final ResourceLocation BLACK = texture(NationId.ORDVARG);

    public VillagerLiveryLayer(RenderLayerParent<Villager, VillagerModel<Villager>> parent) {
        super(parent);
    }

    private static ResourceLocation texture(NationId nation) {
        return ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "textures/entity/villager/livery_" + nation.key() + ".png");
    }

    /** The server has said whose ribbon this one wears. */
    public static void wear(int entityId, byte nation) {
        NationId of = NationId.fromId(nation);
        if (of == NationId.NONE) {
            WORN.remove(entityId);
        } else {
            WORN.put(entityId, of);
        }
    }

    /** It is out of sight, and its number may soon be that of somebody else. */
    public static void forget(int entityId) {
        WORN.remove(entityId);
    }

    public static void clear() {
        WORN.clear();
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, Villager villager, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        NationId nation = WORN.get(villager.getId());
        if (nation != null && !villager.isInvisible()) {
            renderColoredCutoutModel(getParentModel(), nation == NationId.ORDVARG ? BLACK : WHITE, poses, buffers, light, villager, -1);
        }
    }
}
