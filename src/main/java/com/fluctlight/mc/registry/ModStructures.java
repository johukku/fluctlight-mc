package com.fluctlight.mc.registry;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.world.valley.ValleyPiece;
import com.fluctlight.mc.world.valley.ValleyStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Places that are built by code. What they are called in a world is in {@code data/flickermark/worldgen/structure}. */
public final class ModStructures {
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, FluctlightMod.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, FluctlightMod.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<ValleyStructure>> TWIN_GATE_VALLEY =
            TYPES.register("twin_gate_valley", () -> () -> ValleyStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> TWIN_GATE_VALLEY_PIECE =
            PIECES.register("twin_gate_valley", () -> ValleyPiece::new);

    public static void register(IEventBus modEventBus) {
        TYPES.register(modEventBus);
        PIECES.register(modEventBus);
    }

    private ModStructures() {
    }
}
