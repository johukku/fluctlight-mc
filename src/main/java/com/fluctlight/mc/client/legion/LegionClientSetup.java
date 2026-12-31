package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.item.legion.FoldedBannerItem;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.registry.ModItems;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Tells the game how the armies and their arms look. Called on the mod event bus of a client, and nowhere else. */
public final class LegionClientSetup {
    private LegionClientSetup() {
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (LegionClass c : LegionClass.values()) {
            for (NationId homeland : homelands(c)) {
                event.registerEntityRenderer(ModEntities.typeOf(c, homeland), context -> new LegionRenderer(context, c, homeland));
            }
        }
        event.registerEntityRenderer(ModEntities.BATTLE_BANNER.get(), BattleBannerRenderer::new);
        event.registerEntityRenderer(ModEntities.BANNER_STAND.get(), BannerStandRenderer::new);
        event.registerEntityRenderer(ModEntities.WHITE_WARHORSE.get(), WarhorseRenderer::new);
        event.registerEntityRenderer(ModEntities.REALM_BOLT.get(), RealmBoltRenderer::new);
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (LegionClass c : LegionClass.values()) {
            for (NationId homeland : homelands(c)) {
                event.registerLayerDefinition(LegionRenderer.layer(c, homeland), () -> LegionModel.createBodyLayer(c, homeland));
            }
        }
        event.registerLayerDefinition(GreatBannerModel.LAYER, GreatBannerModel::createBodyLayer);
        event.registerLayerDefinition(BannerStandModel.LAYER, BannerStandModel::createBodyLayer);
        event.registerLayerDefinition(WarhorseRenderer.LAYER, WarhorseModel::createBodyLayer);
    }

    /** One more layer over what villagers wear. The renderer stays the one of the game, or of whoever has replaced it. */
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        if (event.getRenderer(EntityType.VILLAGER) instanceof VillagerRenderer villagers) {
            villagers.addLayer(new VillagerLiveryLayer(villagers));
        }
    }

    /** The nations that have soldiers of this kind. */
    private static NationId[] homelands(LegionClass c) {
        return c.nation() == NationId.NONE ? new NationId[]{NationId.CANDELIS, NationId.ORDVARG} : new NationId[]{c.nation()};
    }

    /** What the item models ask about the stack and its holder. Not thread-safe: enqueue it. */
    public static void registerItemProperties() {
        registerBlocking(ModItems.VIGIL_SHIELD.get());
        registerBlocking(ModItems.OBSIDIAN_SHIELD.get());
        registerCrossbow(ModItems.SILENT_CROSSBOW.get());
        // The folded cloth shows whose it was
        ItemProperties.register(ModItems.FOLDED_BANNER.get(), ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "ordvarg"),
                (stack, level, holder, seed) -> FoldedBannerItem.nationOf(stack) == NationId.ORDVARG ? 1.0f : 0.0f);
        // From the saddle the lance is held level and not over the shoulder
        ItemProperties.register(ModItems.LAMPBEARER_LANCE.get(), ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "mounted"),
                (stack, level, holder, seed) -> holder != null && holder.isPassenger() ? 1.0f : 0.0f);
    }

    private static void registerBlocking(Item shield) {
        ItemProperties.register(shield, ResourceLocation.withDefaultNamespace("blocking"),
                (stack, level, holder, seed) -> holder != null && holder.isUsingItem() && holder.getUseItem() == stack ? 1.0f : 0.0f);
    }

    /** The same four questions as for the vanilla crossbow, which only answers them for itself. */
    private static void registerCrossbow(Item crossbow) {
        ItemProperties.register(crossbow, ResourceLocation.withDefaultNamespace("pull"), (stack, level, holder, seed) -> {
            if (holder == null || CrossbowItem.isCharged(stack)) {
                return 0.0f;
            }
            return (float) (stack.getUseDuration(holder) - holder.getUseItemRemainingTicks()) / CrossbowItem.getChargeDuration(stack, holder);
        });
        ItemProperties.register(crossbow, ResourceLocation.withDefaultNamespace("pulling"),
                (stack, level, holder, seed) -> holder != null && holder.isUsingItem() && holder.getUseItem() == stack && !CrossbowItem.isCharged(stack) ? 1.0f : 0.0f);
        ItemProperties.register(crossbow, ResourceLocation.withDefaultNamespace("charged"),
                (stack, level, holder, seed) -> CrossbowItem.isCharged(stack) ? 1.0f : 0.0f);
        ItemProperties.register(crossbow, ResourceLocation.withDefaultNamespace("firework"), (stack, level, holder, seed) -> {
            ChargedProjectiles loaded = stack.get(DataComponents.CHARGED_PROJECTILES);
            return loaded != null && loaded.contains(Items.FIREWORK_ROCKET) ? 1.0f : 0.0f;
        });
    }
}
