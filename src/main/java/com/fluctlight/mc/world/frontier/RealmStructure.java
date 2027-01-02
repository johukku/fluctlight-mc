package com.fluctlight.mc.world.frontier;

import com.fluctlight.mc.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.List;
import java.util.Optional;

/**
 * {@code flickermark:spool_village}: a name on the map for a place whose stones the generator of the frontier sets by
 * itself. It brings no blocks along, and can be found nowhere else.
 */
public final class RealmStructure extends Structure {
    public static final MapCodec<RealmStructure> CODEC = simpleCodec(RealmStructure::new);
    public static final ResourceKey<Structure> SPOOL_VILLAGE = ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("flickermark", "spool_village"));
    private static final int HALF = 64;
    private static final int HALF_HEIGHT = 32;

    public RealmStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return Optional.empty();
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.REALM_PLACE.get();
    }

    /** What makes the game take the square around this bell for a village; null in a world that does not know the name. */
    static StructureStart around(BlockPos bell, RegistryAccess registries) {
        Registry<Structure> structures = registries.registryOrThrow(Registries.STRUCTURE);
        Structure village = structures.get(SPOOL_VILLAGE);
        return village == null ? null : new StructureStart(village, new ChunkPos(bell), 0, new PiecesContainer(List.of(new Piece(bell))));
    }

    /** The middle of its box is the bell, which is where the book of villages looks for it. */
    public static final class Piece extends StructurePiece {
        Piece(BlockPos bell) {
            super(ModStructures.REALM_PLACE_PIECE.get(), 0, new BoundingBox(bell.getX() - HALF, bell.getY() - HALF_HEIGHT, bell.getZ() - HALF,
                    bell.getX() + HALF - 1, bell.getY() + HALF_HEIGHT - 1, bell.getZ() + HALF - 1));
        }

        public Piece(StructurePieceSerializationContext context, CompoundTag tag) {
            super(ModStructures.REALM_PLACE_PIECE.get(), tag);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        }
    }
}
