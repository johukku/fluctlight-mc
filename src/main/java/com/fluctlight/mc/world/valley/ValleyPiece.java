package com.fluctlight.mc.world.valley;

import com.fluctlight.mc.registry.ModStructures;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.List;

/** The whole valley as one piece of a structure. Each chunk gets the part of it that lies inside, and no more. */
public final class ValleyPiece extends StructurePiece {
    /** Seen by clients, but no neighbour is asked what it thinks of it: every block is told its own shape. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** So far below the lowest block of a column its footing may reach. */
    private static final int FOOTING = 32;

    private static final String TAG_X = "X";
    private static final String TAG_Y = "Y";
    private static final String TAG_Z = "Z";

    /** What the names in the layout stand for. Read once per game. */
    private static BlockState[] states;

    private final BlockPos origin;

    ValleyPiece(BlockPos origin) {
        super(ModStructures.TWIN_GATE_VALLEY_PIECE.get(), 0, boxAt(origin));
        this.origin = origin;
    }

    public ValleyPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModStructures.TWIN_GATE_VALLEY_PIECE.get(), tag);
        origin = new BlockPos(tag.getInt(TAG_X), tag.getInt(TAG_Y), tag.getInt(TAG_Z));
    }

    static BoundingBox boxAt(BlockPos origin) {
        return new BoundingBox(origin.getX() - ValleyGrid.HALF, origin.getY() + ValleyGrid.LOWEST, origin.getZ() - ValleyGrid.HALF,
                origin.getX() + ValleyGrid.HALF, origin.getY() + ValleyGrid.HIGHEST, origin.getZ() + ValleyGrid.HALF);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt(TAG_X, origin.getX());
        tag.putInt(TAG_Y, origin.getY());
        tag.putInt(TAG_Z, origin.getZ());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        build(level, origin, box);
    }

    /** Everything of the valley that lies within this box, from the footing up. */
    static void build(LevelAccessor level, BlockPos origin, BoundingBox box) {
        ValleyGrid grid = ValleyLayout.get();
        BlockState[] palette = palette(grid.palette());
        int x0 = Math.max(-ValleyGrid.HALF, box.minX() - origin.getX());
        int x1 = Math.min(ValleyGrid.HALF, box.maxX() - origin.getX());
        int z0 = Math.max(-ValleyGrid.HALF, box.minZ() - origin.getZ());
        int z1 = Math.min(ValleyGrid.HALF, box.maxZ() - origin.getZ());
        int least = level.getMinBuildHeight();
        int most = level.getMaxBuildHeight() - 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean founded = false;
                for (int y = ValleyGrid.LOWEST; y <= ValleyGrid.HIGHEST; y++) {
                    int id = grid.idAt(x, y, z);
                    int height = origin.getY() + y;
                    if (id == ValleyGrid.UNTOUCHED || height < least || height > most) {
                        continue;
                    }
                    if (!founded) {
                        founded = true;
                        footing(level, pos.set(origin.getX() + x, height - 1, origin.getZ() + z), palette[ValleyGrid.FOOTING_ID], least);
                    }
                    pos.set(origin.getX() + x, height, origin.getZ() + z);
                    if (level.getBlockState(pos) != palette[id]) {
                        level.setBlock(pos, palette[id], FLAGS);
                    }
                }
            }
        }
    }

    /** Down to where the ground carries it. */
    private static void footing(LevelAccessor level, BlockPos.MutableBlockPos pos, BlockState stone, int least) {
        for (int i = 0; i < FOOTING && pos.getY() >= least; i++) {
            BlockState there = level.getBlockState(pos);
            if (!there.canBeReplaced() && there.isCollisionShapeFullBlock(level, pos)) {
                return;
            }
            level.setBlock(pos, stone, FLAGS);
            pos.move(0, -1, 0);
        }
    }

    private static synchronized BlockState[] palette(List<String> names) {
        if (states == null) {
            BlockState[] read = new BlockState[names.size()];
            for (int i = 1; i < read.length; i++) {
                try {
                    read[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), names.get(i), false).blockState();
                } catch (CommandSyntaxException e) {
                    throw new IllegalStateException("The valley has a block nobody knows: " + names.get(i), e);
                }
            }
            states = read;
        }
        return states;
    }
}
