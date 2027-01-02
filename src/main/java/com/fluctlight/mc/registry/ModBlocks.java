package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.block.AnomalyPrismBlock;
import com.fluctlight.mc.block.DeprivationBeaconBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(FluctlightMod.MOD_ID);

    public static final DeferredBlock<DeprivationBeaconBlock> DEPRIVATION_BEACON =
            BLOCKS.register("deprivation_beacon", () -> new DeprivationBeaconBlock(
                    BlockBehaviour.Properties.of()
                            .strength(2.5f, 6.0f)
                            .sound(SoundType.GLASS)
                            .lightLevel(state -> state.getValue(DeprivationBeaconBlock.POWER_LEVEL) * 5)
                            .noOcclusion()
            ));

    public static final DeferredBlock<AnomalyPrismBlock> ANOMALY_PRISM =
            BLOCKS.register("anomaly_prism", () -> new AnomalyPrismBlock(
                    BlockBehaviour.Properties.of()
                            .strength(2.0f, 6.0f)
                            .sound(SoundType.AMETHYST)
                            .lightLevel(state -> switch (state.getValue(AnomalyPrismBlock.MODE)) {
                                case 1 -> 8;
                                case 2 -> 14;
                                default -> 0;
                            })
                            .noOcclusion()
            ));

    /** Stone under a skin of gold as thin as a breath: looks dear, and is worth nothing to whoever scrapes it off. */
    public static final DeferredBlock<Block> GILT_STONE =
            BLOCKS.registerSimpleBlock("gilt_stone", BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(2.0f, 6.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    private ModBlocks() {
    }
}
