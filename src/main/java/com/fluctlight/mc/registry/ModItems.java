package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.item.DilemmaTetherItem;
import com.fluctlight.mc.item.FluctlightGogglesItem;
import com.fluctlight.mc.item.GnawedBoneItem;
import com.fluctlight.mc.item.LambdaInjectorItem;
import com.fluctlight.mc.item.MemoryAnchorItem;
import com.fluctlight.mc.item.legion.FoldedBannerItem;
import com.fluctlight.mc.item.legion.GreatBannerItem;
import com.fluctlight.mc.item.legion.LampbearerLanceItem;
import com.fluctlight.mc.item.legion.ObsidianCleaverItem;
import com.fluctlight.mc.item.legion.RealmBladeItem;
import com.fluctlight.mc.item.legion.RealmShieldItem;
import com.fluctlight.mc.item.legion.ReliefWritItem;
import com.fluctlight.mc.item.legion.SilentCrossbowItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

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

    public static final DeferredItem<BlockItem> GILT_STONE =
            ITEMS.registerSimpleBlockItem("gilt_stone", ModBlocks.GILT_STONE);

    // ---- Arms of the realms. Given, never forged at a workbench ----
    public static final DeferredItem<LampbearerLanceItem> LAMPBEARER_LANCE =
            ITEMS.register("lampbearer_lance", () -> new LampbearerLanceItem(arms()));

    public static final DeferredItem<RealmBladeItem> LAMPBEARER_LONGSWORD =
            ITEMS.register("lampbearer_longsword", () -> RealmBladeItem.longsword(arms()));

    public static final DeferredItem<RealmShieldItem> VIGIL_SHIELD =
            ITEMS.register("vigil_shield", () -> new RealmShieldItem(Items.IRON_INGOT, arms().durability(520)));

    public static final DeferredItem<RealmShieldItem> OBSIDIAN_SHIELD =
            ITEMS.register("obsidian_shield", () -> new RealmShieldItem(Items.OBSIDIAN, arms().durability(640)));

    public static final DeferredItem<RealmBladeItem> IRONGATE_HALBERD =
            ITEMS.register("irongate_halberd", () -> RealmBladeItem.halberd(arms()));

    public static final DeferredItem<ObsidianCleaverItem> OBSIDIAN_CLEAVER =
            ITEMS.register("obsidian_cleaver", () -> new ObsidianCleaverItem(arms()));

    public static final DeferredItem<SilentCrossbowItem> SILENT_CROSSBOW =
            ITEMS.register("silent_crossbow", () -> new SilentCrossbowItem(
                    arms().durability(620).component(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY)
            ));

    public static final DeferredItem<GreatBannerItem> CANDELIS_GREAT_BANNER =
            ITEMS.register("candelis_great_banner", () -> new GreatBannerItem(NationId.CANDELIS, arms()));

    public static final DeferredItem<GreatBannerItem> ORDVARG_GREAT_BANNER =
            ITEMS.register("ordvarg_great_banner", () -> new GreatBannerItem(NationId.ORDVARG, arms()));

    // ---- What villages give to those who pass through ----
    public static final DeferredItem<ReliefWritItem> RELIEF_WRIT =
            ITEMS.register("relief_writ", () -> new ReliefWritItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<FoldedBannerItem> FOLDED_BANNER =
            ITEMS.register("folded_banner", () -> new FoldedBannerItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.UNCOMMON)));

    // ---- Those who carry them ----
    public static final DeferredItem<DeferredSpawnEggItem> LAMPBEARER_LANCER_SPAWN_EGG =
            egg(ModEntities.LAMPBEARER_LANCER, "lampbearer_lancer", 0xF4F1E8, 0xE3B54A);
    public static final DeferredItem<DeferredSpawnEggItem> VIGIL_SHIELD_SPAWN_EGG =
            egg(ModEntities.VIGIL_SHIELD, "vigil_shield", 0xE9ECEF, 0xC79A3B);
    public static final DeferredItem<DeferredSpawnEggItem> BELL_ARCHER_SPAWN_EGG =
            egg(ModEntities.BELL_ARCHER, "bell_archer", 0xF7F3EA, 0x2E4272);
    public static final DeferredItem<DeferredSpawnEggItem> OBSIDIAN_VANGUARD_SPAWN_EGG =
            egg(ModEntities.OBSIDIAN_VANGUARD, "obsidian_vanguard", 0x17141C, 0xB4532E);
    public static final DeferredItem<DeferredSpawnEggItem> IRONGATE_HALBERDIER_SPAWN_EGG =
            egg(ModEntities.IRONGATE_HALBERDIER, "irongate_halberdier", 0x211E26, 0x8F8478);
    public static final DeferredItem<DeferredSpawnEggItem> OBSIDIAN_CLEAVER_SPAWN_EGG =
            egg(ModEntities.OBSIDIAN_CLEAVER, "obsidian_cleaver", 0x100D14, 0xC22A1F);
    public static final DeferredItem<DeferredSpawnEggItem> SILENT_VOLLEY_SPAWN_EGG =
            egg(ModEntities.SILENT_VOLLEY, "silent_volley", 0x2A262E, 0x8A3B24);
    public static final DeferredItem<DeferredSpawnEggItem> CANDELIS_STANDARD_BEARER_SPAWN_EGG =
            egg(ModEntities.CANDELIS_STANDARD_BEARER, "candelis_standard_bearer", 0xFBF8F0, 0xF2C75C);
    public static final DeferredItem<DeferredSpawnEggItem> ORDVARG_STANDARD_BEARER_SPAWN_EGG =
            egg(ModEntities.ORDVARG_STANDARD_BEARER, "ordvarg_standard_bearer", 0x141118, 0x9E1B22);
    public static final DeferredItem<DeferredSpawnEggItem> WHITE_WARHORSE_SPAWN_EGG =
            egg(ModEntities.WHITE_WARHORSE, "white_warhorse", 0xFFFFFF, 0x8FA9CF);

    private static Item.Properties arms() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON);
    }

    private static DeferredItem<DeferredSpawnEggItem> egg(Supplier<? extends EntityType<? extends Mob>> type, String name, int shell, int spots) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, shell, spots, new Item.Properties()));
    }

    private ModItems() {
    }
}
