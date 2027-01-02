package com.fluctlight.mc.world.frontier;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchChunk;
import com.fluctlight.mc.core.arch.ArchCompiler;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.frontier.FrontierPlan;
import com.fluctlight.mc.core.village.VillageCloth;
import com.fluctlight.mc.world.arch.ArchPalette;
import com.fluctlight.mc.world.arch.FixtureTable;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The masons of one generator: everything that is built on the frontier, chunk by chunk, in any order and on any
 * thread. What a chunk looks like depends on nothing but where it is.
 */
public final class FrontierWorks {
    private static final int KEPT = 48;

    /** A block that somebody has put there after the masons had left. */
    record Placed(BlockPos at, BlockState state) {
    }

    private final List<ArchCompiler> masons;
    private final FrontierPlan plan;
    private final Map<Long, List<Placed>> furniture = new HashMap<>();
    /** What stands in the village depends on the yarn it mends with, and so on the world. */
    private final Map<VillageCloth, Map<Long, List<Placed>>> settled = new ConcurrentHashMap<>();
    private final Map<Long, List<Fixture>> inhabitants = new HashMap<>();
    /** The last few finished chunks, for those who ask for one height after the other. */
    private final Map<Long, List<ArchChunk>> recent = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, List<ArchChunk>> eldest) {
            return size() > KEPT;
        }
    };

    FrontierWorks(FrontierPlan plan) {
        this.plan = plan;
        masons = plan.works().stream().map(ArchCompiler::new).toList();
        for (ArchBlueprint work : plan.works()) {
            for (Fixture f : work.fixtures()) {
                if (f.kind() == FixtureKind.WARHORSE) {
                    inhabitants.computeIfAbsent(ChunkPos.asLong(f.x() >> 4, f.z() >> 4), k -> new ArrayList<>()).add(f);
                }
            }
            if (work != plan.settlement()) {
                sort(work.fixtures(), furniture);
            }
        }
    }

    private static Map<Long, List<Placed>> sort(List<Fixture> fixtures, Map<Long, List<Placed>> into) {
        Map<String, BlockState> names = new HashMap<>();
        for (Fixture f : fixtures) {
            for (FixtureTable.Piece p : FixtureTable.of(f)) {
                BlockPos at = new BlockPos(f.x() + p.dx(), f.y() + p.dy(), f.z() + p.dz());
                into.computeIfAbsent(ChunkPos.asLong(at), k -> new ArrayList<>()).add(new Placed(at, names.computeIfAbsent(p.state(), FrontierWorks::parse)));
            }
        }
        return into;
    }

    private static BlockState parse(String name) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), name, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("A fixture names a block that does not exist: " + name, e);
        }
    }

    List<Placed> furniture(ChunkPos at, VillageCloth cloth) {
        List<Placed> out = new ArrayList<>(furniture.getOrDefault(at.toLong(), List.of()));
        Box village = plan.settlement().bounds();
        if (at.getMinBlockX() < village.x1() && at.getMaxBlockX() >= village.x0() && at.getMinBlockZ() < village.z1() && at.getMaxBlockZ() >= village.z0()) {
            out.addAll(settled.computeIfAbsent(cloth, c -> sort(plan.settled(c), new HashMap<>())).getOrDefault(at.toLong(), List.of()));
        }
        return out;
    }

    List<Fixture> inhabitants(ChunkPos at) {
        return inhabitants.getOrDefault(at.toLong(), List.of());
    }

    /** What is built in this chunk, in the order it is built. */
    List<ArchChunk> chunks(ChunkPos at) {
        synchronized (recent) {
            List<ArchChunk> known = recent.get(at.toLong());
            if (known != null) {
                return known;
            }
        }
        List<ArchChunk> out = new ArrayList<>();
        for (ArchCompiler mason : masons) {
            Box b = mason.plan().bounds();
            if (at.getMinBlockX() < b.x1() && at.getMaxBlockX() >= b.x0() && at.getMinBlockZ() < b.z1() && at.getMaxBlockZ() >= b.z0()) {
                ArchChunk c = mason.chunk(at.x, at.z);
                if (!c.isEmpty()) {
                    out.add(c);
                }
            }
        }
        synchronized (recent) {
            recent.put(at.toLong(), out);
        }
        return out;
    }

    /** Sets every stone of this chunk, and nothing outside of it. */
    void stamp(ChunkAccess chunk) {
        Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for (ArchChunk c : chunks(chunk.getPos())) {
            int top = Math.min(c.lowest() + c.height(), chunk.getMaxBuildHeight());
            for (int y = Math.max(c.lowest(), chunk.getMinBuildHeight()); y < top; y++) {
                LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        int cell = c.cell(x, y, z);
                        if (cell == Cell.NONE) {
                            continue;
                        }
                        BlockState state = ArchPalette.stateOf(cell);
                        if (section.getBlockState(x, y & 15, z) != state) {
                            section.setBlockState(x, y & 15, z, state, false);
                            floor.update(x, y, z, state);
                            surface.update(x, y, z, state);
                        }
                    }
                }
            }
        }
    }

    /** Changes a column of natural land into what it is once everything is built. */
    void overlay(int x, int z, int lowest, BlockState[] column) {
        for (ArchChunk c : chunks(new ChunkPos(x >> 4, z >> 4))) {
            for (int y = Math.max(c.lowest(), lowest); y < Math.min(c.lowest() + c.height(), lowest + column.length); y++) {
                int cell = c.cell(x & 15, y, z & 15);
                if (cell != Cell.NONE) {
                    column[y - lowest] = ArchPalette.stateOf(cell);
                }
            }
        }
    }

    static boolean isNothing(BlockState state) {
        return state.isAir() || state.is(Blocks.SHORT_GRASS);
    }
}
