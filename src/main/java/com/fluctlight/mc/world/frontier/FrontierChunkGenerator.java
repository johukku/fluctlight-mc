package com.fluctlight.mc.world.frontier;

import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.frontier.FrontierGround;
import com.fluctlight.mc.core.frontier.FrontierPlan;
import com.fluctlight.mc.core.realm.RealmAtlas;
import com.fluctlight.mc.core.village.VillageCloth;
import com.fluctlight.mc.registry.ModEntities;
import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * {@code flickermark:frontier}. The land comes from the noise settings like any other, only that they know the gorge.
 * On it the masons work in two goes: first all stone, each chunk for itself and before any cave is dug; later, when the
 * neighbours are there as well, the furniture, the people and a little grass. Nothing of the game that grows or is
 * built at random comes near.
 */
public final class FrontierChunkGenerator extends NoiseBasedChunkGenerator {
    public static final MapCodec<FrontierChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings)).apply(i, FrontierChunkGenerator::new));

    /** Below this, caves go where they like, even under the gorge. */
    private static final int SOLID = 34;
    /** So far from the outermost stone nothing large begins. */
    private static final int STRUCTURES_KEEP_OFF = 176;
    private static final int CLIFF = 84;
    private static final int STEP_ORES = GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();

    private final Supplier<FrontierWorks> works = Suppliers.memoize(() -> new FrontierWorks(FrontierPlan.get()));

    public FrontierChunkGenerator(BiomeSource biomes, Holder<NoiseGeneratorSettings> settings) {
        super(biomes, settings);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    private static FrontierPlan plan() {
        return FrontierPlan.get();
    }

    // ---- First go: stone ------------------------------------------------------------------------------

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        return super.fillFromNoise(blender, random, structures, chunk).thenApply(c -> {
            shapeGorge(c);
            works.get().stamp(c);
            return c;
        });
    }

    /** Layers in the cliffs, pale in the west and dark in the east, and the river where it belongs. */
    private static void shapeGorge(ChunkAccess chunk) {
        FrontierGround ground = plan().ground();
        ChunkPos at = chunk.getPos();
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockState water = Blocks.WATER.defaultBlockState();
        for (int x = at.getMinBlockX(); x <= at.getMaxBlockX(); x++) {
            for (int z = at.getMinBlockZ(); z <= at.getMaxBlockZ(); z++) {
                double out = x - FrontierGround.course(z);
                if (Math.abs(out) > FrontierGround.RIM + 24) {
                    continue;
                }
                int top = ground.surface(x, z);
                for (int y = top; y < ground.water(x, z); y++) {
                    if (chunk.getSection(chunk.getSectionIndex(y)).getBlockState(x & 15, y & 15, z & 15) != water) {
                        chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x & 15, y & 15, z & 15, water, false);
                        surface.update(x & 15, y, z & 15, water);
                    }
                }
                if (Math.abs(out) < CLIFF) {
                    continue;
                }
                for (int y = FrontierGround.BANK - 6; y < Math.min(top - 3, FrontierGround.PLAIN); y++) {
                    BlockState layer = layer(out < 0.0, x, y, z);
                    var section = chunk.getSection(chunk.getSectionIndex(y));
                    if (layer != null && section.getBlockState(x & 15, y & 15, z & 15).is(Blocks.STONE)) {
                        section.setBlockState(x & 15, y & 15, z & 15, layer, false);
                    }
                }
            }
        }
    }

    private static BlockState layer(boolean white, int x, int y, int z) {
        int bed = Math.floorMod(y + (int) (3.0 * Math.sin(x / 37.0 + z / 61.0) + 2.0 * Math.sin(z / 17.0)), 23);
        boolean frayed = FrontierGround.hash(x, z * 31 + y, 21) > 0.55;
        if (white) {
            return bed < 3 ? Blocks.CALCITE.defaultBlockState() : bed == 3 && frayed ? Blocks.CALCITE.defaultBlockState()
                    : bed > 10 && bed < 14 ? Blocks.ANDESITE.defaultBlockState() : bed == 17 ? Blocks.DIORITE.defaultBlockState() : null;
        }
        return bed < 6 ? Blocks.DEEPSLATE.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X) : bed == 6 && frayed ? Blocks.DEEPSLATE.defaultBlockState()
                : bed > 10 && bed < 16 ? Blocks.TUFF.defaultBlockState() : bed == 19 ? Blocks.BLACKSTONE.defaultBlockState() : null;
    }

    // ---- Caves, and what the game would like to put here ----------------------------------------------

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
        ChunkPos at = chunk.getPos();
        if (plan().isNearWorks(at.x, at.z) || isOnGorge(at)) {
            CarvingMask mask = ((ProtoChunk) chunk).getOrCreateCarvingMask(step);
            for (int y = SOLID; y < chunk.getMaxBuildHeight(); y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        mask.set(x, y, z);
                    }
                }
            }
        }
        super.applyCarvers(level, seed, random, biomes, structures, chunk, step);
    }

    private static boolean isOnGorge(ChunkPos at) {
        return Math.abs(at.getMiddleBlockX() - FrontierGround.course(at.getMiddleBlockZ())) < FrontierGround.RIM + 24;
    }

    @Override
    public void createStructures(RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk, StructureTemplateManager templates) {
        ChunkPos at = chunk.getPos();
        if (plan().isFarFromWorks(at.x, at.z, STRUCTURES_KEEP_OFF)) {
            super.createStructures(registries, state, structures, chunk, templates);
            return;
        }
        BlockPos bell = bell();
        if (bell != null && at.equals(new ChunkPos(bell))) {
            StructureStart start = RealmStructure.around(bell, registries);
            if (start != null) {
                structures.setStartForStructure(SectionPos.bottomOf(chunk), start.getStructure(), start, chunk);
            }
        }
    }

    /** The one bell of the village, where the drawing has put it. */
    public static BlockPos bell() {
        return plan().settlement().fixtures().stream().filter(f -> f.kind() == FixtureKind.BELL).map(f -> new BlockPos(f.x(), f.y(), f.z())).findFirst().orElse(null);
    }

    // ---- Second go: furniture, grass, people ----------------------------------------------------------

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        ChunkPos at = chunk.getPos();
        if (!plan().isNearWorks(at.x, at.z)) {
            super.applyBiomeDecoration(level, chunk, structures);
            return;
        }
        ores(level, chunk);
        furnish(level, at);
        plant(level, chunk);
    }

    /** The land below the walls is worth digging in, as anywhere. */
    private void ores(WorldGenLevel level, ChunkAccess chunk) {
        BlockPos origin = SectionPos.of(chunk.getPos(), level.getMinSection()).origin();
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        long seed = random.setDecorationSeed(level.getSeed(), origin.getX(), origin.getZ());
        List<HolderSet<PlacedFeature>> steps = level.getBiome(origin.offset(8, FrontierGround.PLAIN - level.getMinBuildHeight(), 8)).value().getGenerationSettings().features();
        if (steps.size() <= STEP_ORES) {
            return;
        }
        int i = 0;
        for (Holder<PlacedFeature> ore : steps.get(STEP_ORES)) {
            random.setFeatureSeed(seed, i++, STEP_ORES);
            ore.value().placeWithBiomeCheck(level, this, random, origin);
        }
    }

    /** The yarn its people will wear, once the book of villages knows them. */
    public static VillageCloth clothOf(long seed) {
        BlockPos bell = bell();
        return VillageCloth.of(RealmAtlas.settlementId(seed, bell.getX(), bell.getY(), bell.getZ()));
    }

    private void furnish(WorldGenLevel level, ChunkPos at) {
        List<FrontierWorks.Placed> all = works.get().furniture(at, clothOf(level.getSeed()));
        for (FrontierWorks.Placed p : all) {
            if (FrontierWorks.isNothing(level.getBlockState(p.at()))) {
                level.setBlock(p.at(), p.state(), Block.UPDATE_CLIENTS);
            }
        }
        // Rails and panes reach for each other once all of them are there; over the edge of the chunk, when it is done
        for (FrontierWorks.Placed p : all) {
            if (p.state().getBlock() instanceof CrossCollisionBlock) {
                BlockState joined = Block.updateFromNeighbourShapes(level.getBlockState(p.at()), level, p.at());
                level.setBlock(p.at(), joined, Block.UPDATE_CLIENTS);
                int x = p.at().getX() & 15;
                int z = p.at().getZ() & 15;
                if (x == 0 || x == 15 || z == 0 || z == 15) {
                    level.getChunk(p.at()).markPosForPostprocessing(p.at());
                }
            }
        }
    }

    /** What the biomes would do here, with more restraint: no tree on a field, and none that leans on a wall. */
    private void plant(WorldGenLevel level, ChunkAccess chunk) {
        ChunkPos at = chunk.getPos();
        FrontierGround ground = plan().ground();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = at.getMinBlockX(); x <= at.getMaxBlockX(); x++) {
            for (int z = at.getMinBlockZ(); z <= at.getMaxBlockZ(); z++) {
                double tuft = FrontierGround.hash(x, z, 31);
                if (tuft < 0.45 || FrontierPlan.isVillage(x, z)) {
                    continue;
                }
                p.set(x, ground.surface(x, z), z);
                if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) {
                    continue;
                }
                BlockState plant = tuft < 0.93 ? Blocks.SHORT_GRASS.defaultBlockState() : x > 96 ? tuft > 0.985 ? Blocks.POPPY.defaultBlockState() : Blocks.FERN.defaultBlockState()
                        : tuft > 0.985 ? Blocks.CORNFLOWER.defaultBlockState() : tuft > 0.96 ? Blocks.OXEYE_DAISY.defaultBlockState() : Blocks.AZURE_BLUET.defaultBlockState();
                level.setBlock(p, plant, Block.UPDATE_CLIENTS);
            }
        }
        int x = at.getMinBlockX() + 5 + (int) (3.0 * (FrontierGround.hash(at.x, at.z, 32) + 1.0));
        int z = at.getMinBlockZ() + 5 + (int) (3.0 * (FrontierGround.hash(at.x, at.z, 33) + 1.0));
        if (FrontierGround.hash(at.x, at.z, 34) > 0.25 && plan().mayGrow(x, z)) {
            p.set(x, ground.surface(x, z), z);
            if (level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) {
                ResourceKey<ConfiguredFeature<?, ?>> kind = x > 0 ? TreeFeatures.SPRUCE : FrontierGround.hash(at.x, at.z, 35) > 0.0 ? TreeFeatures.BIRCH : TreeFeatures.OAK;
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getHolder(kind)
                        .ifPresent(tree -> tree.value().place(level, this, RandomSource.create(x * 341873128712L + z * 132897987541L), new BlockPos(x, ground.surface(x, z), z)));
            }
        }
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {
        ChunkPos at = level.getCenter();
        if (!plan().isNearWorks(at.x, at.z)) {
            super.spawnOriginalMobs(level);
            return;
        }
        for (Fixture f : works.get().inhabitants(at)) {
            settle(level, ModEntities.WHITE_WARHORSE.get(), new BlockPos(f.x(), f.y(), f.z()), 180.0f + 90.0f * f.facing().ordinal());
        }
        int turn = 0;
        for (int[] feet : FrontierPlan.neighbours()) {
            turn += 37;
            if (feet[0] >> 4 == at.x && feet[2] >> 4 == at.z) {
                settle(level, EntityType.VILLAGER, new BlockPos(feet[0], feet[1], feet[2]), turn);
            }
        }
    }

    private static void settle(WorldGenRegion level, EntityType<? extends Mob> kind, BlockPos at, float yaw) {
        Mob mob = kind.create(level.getLevel());
        if (mob == null) {
            return;
        }
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0f);
        mob.setPersistenceRequired();
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        level.addFreshEntity(mob);
    }

    // ---- Questions about heights ----------------------------------------------------------------------

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        if (!plan().isNearWorks(x >> 4, z >> 4)) {
            return super.getBaseHeight(x, z, type, level, random);
        }
        NoiseColumn column = getBaseColumn(x, z, level, random);
        for (int y = level.getMaxBuildHeight() - 1; y >= level.getMinBuildHeight(); y--) {
            if (type.isOpaque().test(column.getBlock(y))) {
                return y + 1;
            }
        }
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        NoiseColumn land = super.getBaseColumn(x, z, level, random);
        if (!plan().isNearWorks(x >> 4, z >> 4)) {
            return land;
        }
        BlockState[] all = new BlockState[level.getHeight()];
        for (int i = 0; i < all.length; i++) {
            all[i] = land.getBlock(level.getMinBuildHeight() + i);
        }
        works.get().overlay(x, z, level.getMinBuildHeight(), all);
        return new NoiseColumn(level.getMinBuildHeight(), all);
    }
}
