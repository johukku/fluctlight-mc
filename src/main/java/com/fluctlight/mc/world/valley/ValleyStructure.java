package com.fluctlight.mc.world.valley;

import com.fluctlight.mc.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Arrays;
import java.util.Optional;

/** {@code flickermark:twin_gate_valley}. No set names it, so it stands only where somebody has put it. */
public final class ValleyStructure extends Structure {
    public static final MapCodec<ValleyStructure> CODEC = simpleCodec(ValleyStructure::new);
    /** Around the river the ground is asked how high it lies; the middle answer counts. */
    private static final int[][] SOUNDINGS = {{0, 0}, {-30, 0}, {30, 0}, {0, -30}, {0, 30}};

    public ValleyStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        int[] heights = new int[SOUNDINGS.length];
        for (int i = 0; i < heights.length; i++) {
            heights[i] = context.chunkGenerator().getFirstFreeHeight(x + SOUNDINGS[i][0], z + SOUNDINGS[i][1],
                    Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        }
        Arrays.sort(heights);
        BlockPos origin = new BlockPos(x, heights[heights.length / 2], z);
        return Optional.of(new GenerationStub(origin, pieces -> pieces.addPiece(new ValleyPiece(origin))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.TWIN_GATE_VALLEY.get();
    }
}
