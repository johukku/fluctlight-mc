package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.item.DilemmaTetherItem;
import com.fluctlight.mc.item.FluctlightGogglesItem;
import com.fluctlight.mc.item.GnawedBoneItem;
import com.fluctlight.mc.item.LambdaInjectorItem;
import com.fluctlight.mc.item.MemoryAnchorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FluctlightMod.MOD_ID);

    public static final DeferredItem<LambdaInjectorItem> LAMBDA_INJECTOR =
            ITEMS.register("lambda_injector", () -> new LambdaInjectorItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
            ));

    public static final DeferredItem<FluctlightGogglesItem> FLUCTLIGHT_GOGGLES =
            ITEMS.register("fluctlight_goggles", () -> new FluctlightGogglesItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)
            ));

    public static final DeferredItem<GnawedBoneItem> GNAWED_BONE =
            ITEMS.register("gnawed_bone", () -> new GnawedBoneItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)
            ));

    public static final DeferredItem<MemoryAnchorItem> MEMORY_ANCHOR =
            ITEMS.register("memory_anchor", () -> new MemoryAnchorItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
            ));

    public static final DeferredItem<DilemmaTetherItem> DILEMMA_TETHER =
            ITEMS.register("dilemma_tether", () -> new DilemmaTetherItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
            ));

    public static final DeferredItem<BlockItem> DEPRIVATION_BEACON =
            ITEMS.registerSimpleBlockItem("deprivation_beacon", ModBlocks.DEPRIVATION_BEACON);

    public static final DeferredItem<BlockItem> ANOMALY_PRISM =
            ITEMS.registerSimpleBlockItem("anomaly_prism", ModBlocks.ANOMALY_PRISM);

    private ModItems() {
    }
}
