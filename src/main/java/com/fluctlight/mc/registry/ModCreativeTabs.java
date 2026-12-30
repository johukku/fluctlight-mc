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
     * Survival-friendly tools and keepsakes.
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FLUCTLIGHT_TAB =
            CREATIVE_MODE_TABS.register("fluctlight_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.flickermark"))
                    .icon(() -> new ItemStack(ModItems.FLUCTLIGHT_GOGGLES.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.FLUCTLIGHT_GOGGLES.get());
                        output.accept(ModItems.MEMORY_ANCHOR.get());
                        output.accept(ModItems.GNAWED_BONE.get());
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
