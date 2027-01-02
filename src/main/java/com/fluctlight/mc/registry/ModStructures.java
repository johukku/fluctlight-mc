package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.world.frontier.FrontierBiomeSource;
import com.fluctlight.mc.world.frontier.FrontierChunkGenerator;
import com.fluctlight.mc.world.frontier.FrontierDensity;
import com.fluctlight.mc.world.frontier.RealmStructure;
import com.fluctlight.mc.world.valley.ValleyPiece;
import com.fluctlight.mc.world.valley.ValleyStructure;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Places that are built by code. What they are called in a world is in {@code data/flickermark/worldgen/structure}. */
public final class ModStructures {
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, FluctlightMod.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, FluctlightMod.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, FluctlightMod.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES = DeferredRegister.create(Registries.BIOME_SOURCE, FluctlightMod.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITIES = DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, FluctlightMod.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<ValleyStructure>> TWIN_GATE_VALLEY =
            TYPES.register("twin_gate_valley", () -> () -> ValleyStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> TWIN_GATE_VALLEY_PIECE =
            PIECES.register("twin_gate_valley", () -> ValleyPiece::new);
    public static final DeferredHolder<StructureType<?>, StructureType<RealmStructure>> REALM_PLACE =
            TYPES.register("realm_place", () -> () -> RealmStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> REALM_PLACE_PIECE =
            PIECES.register("realm_place", () -> RealmStructure.Piece::new);

    static {
        GENERATORS.register("frontier", () -> FrontierChunkGenerator.CODEC);
        BIOME_SOURCES.register("frontier", () -> FrontierBiomeSource.CODEC);
        DENSITIES.register("frontier_land", () -> FrontierDensity.DATA);
    }

    public static void register(IEventBus modEventBus) {
        TYPES.register(modEventBus);
        PIECES.register(modEventBus);
        GENERATORS.register(modEventBus);
        BIOME_SOURCES.register(modEventBus);
        DENSITIES.register(modEventBus);
    }

    private ModStructures() {
    }
}
