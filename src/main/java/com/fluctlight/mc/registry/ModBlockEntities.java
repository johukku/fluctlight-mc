package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.block.AnomalyPrismBlockEntity;
import com.fluctlight.mc.block.DeprivationBeaconBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, FluctlightMod.MOD_ID);

    @SuppressWarnings("ConstantConditions")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DeprivationBeaconBlockEntity>> DEPRIVATION_BEACON =
            BLOCK_ENTITIES.register("deprivation_beacon", () ->
                    BlockEntityType.Builder.of(
                            DeprivationBeaconBlockEntity::new,
                            ModBlocks.DEPRIVATION_BEACON.get()
                    ).build(null));

    @SuppressWarnings("ConstantConditions")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnomalyPrismBlockEntity>> ANOMALY_PRISM =
            BLOCK_ENTITIES.register("anomaly_prism", () ->
                    BlockEntityType.Builder.of(
                            AnomalyPrismBlockEntity::new,
                            ModBlocks.ANOMALY_PRISM.get()
                    ).build(null));

    private ModBlockEntities() {
    }
}
