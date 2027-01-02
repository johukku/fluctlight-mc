package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FluctlightMod.MOD_ID);

    /**
     * Survival-friendly tools and keepsakes, and the two armies with their arms.
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FLUCTLIGHT_TAB =
            CREATIVE_MODE_TABS.register("fluctlight_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.flickermark"))
                    .icon(() -> new ItemStack(ModItems.FLUCTLIGHT_GOGGLES.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.FLUCTLIGHT_GOGGLES.get());
                        output.accept(ModItems.MEMORY_ANCHOR.get());
                        output.accept(ModItems.GNAWED_BONE.get());
                        output.accept(ModItems.LAMPBEARER_LANCE.get());
                        output.accept(ModItems.LAMPBEARER_LONGSWORD.get());
                        output.accept(ModItems.VIGIL_SHIELD.get());
                        output.accept(ModItems.IRONGATE_HALBERD.get());
                        output.accept(ModItems.OBSIDIAN_CLEAVER.get());
                        output.accept(ModItems.OBSIDIAN_SHIELD.get());
                        output.accept(ModItems.SILENT_CROSSBOW.get());
                        output.accept(ModItems.CANDELIS_GREAT_BANNER.get());
                        output.accept(ModItems.ORDVARG_GREAT_BANNER.get());
                        output.accept(ModItems.RELIEF_WRIT.get());
                        output.accept(ModItems.FOLDED_BANNER.get());
                        output.accept(ModItems.GILT_STONE.get());
                        output.accept(ModItems.LAMPBEARER_LANCER_SPAWN_EGG.get());
                        output.accept(ModItems.WHITE_WARHORSE_SPAWN_EGG.get());
                        output.accept(ModItems.VIGIL_SHIELD_SPAWN_EGG.get());
                        output.accept(ModItems.BELL_ARCHER_SPAWN_EGG.get());
                        output.accept(ModItems.CANDELIS_STANDARD_BEARER_SPAWN_EGG.get());
                        output.accept(ModItems.OBSIDIAN_VANGUARD_SPAWN_EGG.get());
                        output.accept(ModItems.IRONGATE_HALBERDIER_SPAWN_EGG.get());
                        output.accept(ModItems.OBSIDIAN_CLEAVER_SPAWN_EGG.get());
                        output.accept(ModItems.SILENT_VOLLEY_SPAWN_EGG.get());
                        output.accept(ModItems.ORDVARG_STANDARD_BEARER_SPAWN_EGG.get());
                    })
                    .build());

    /**
     * Creative-mode laboratory interference devices (5 apparatus).
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FLUCTLIGHT_LAB_TAB =
            CREATIVE_MODE_TABS.register("fluctlight_lab_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.flickermark.lab"))
                    .icon(() -> new ItemStack(ModItems.LAMBDA_INJECTOR.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.LAMBDA_INJECTOR.get());
                        output.accept(ModItems.MEMORY_ANCHOR.get());
                        output.accept(ModItems.DILEMMA_TETHER.get());
                        output.accept(ModItems.DEPRIVATION_BEACON.get());
                        output.accept(ModItems.ANOMALY_PRISM.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
