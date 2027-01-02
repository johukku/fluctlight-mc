package com.fluctlight.mc.gametest;

import net.minecraft.core.registries.BuiltInRegistries;
import com.fluctlight.mc.world.arch.FixtureTable;
import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.frontier.FrontierGround;
import com.fluctlight.mc.core.frontier.FrontierPlan;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.legion.BannerStandEntity;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.realm.Settlement;
import com.fluctlight.mc.realm.SettlementSavedData;
import com.fluctlight.mc.world.frontier.FrontierBiomeSource;
import com.fluctlight.mc.world.frontier.FrontierChunkGenerator;
import com.fluctlight.mc.world.frontier.FrontierWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.WorldPresetTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

/** The gorge, the bridge and the village as a new world has them, built by the real generator in a real level. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FrontierGorgeGameTests {
    private static final int SOLDIERS = 300;

    private FrontierGorgeGameTests() {
    }

    // ---- 1. What a new world is made from --------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "frontier_preset", timeoutTicks = 100)
    public static void presetBringsItsOwnDimensionAndLeavesTheOthersAlone(GameTestHelper test) {
        Arena a = new Arena(test);
        var server = a.level.getServer();
        var presets = server.registryAccess().registryOrThrow(Registries.WORLD_PRESET);
        test.assertTrue(presets.getHolderOrThrow(FrontierStage.PRESET).is(WorldPresetTags.NORMAL), "not on the list of world types");
        Map<?, LevelStem> stems = presets.getOrThrow(FrontierStage.PRESET).createWorldDimensions().dimensions();
        test.assertValueEqual(stems.size(), 3, "dimensions");
        LevelStem stem = FrontierStage.stem(server);
        test.assertTrue(stem.generator() instanceof FrontierChunkGenerator, "generator");
        test.assertValueEqual(stem.type().value().minY(), -64, "lowest block");
        test.assertValueEqual(stem.type().value().minY() + stem.type().value().height() - 1, 511, "highest block");
        test.assertValueEqual(stem.type().value().logicalHeight(), 576, "logical height");
        test.assertTrue(stem.type().value().natural() && stem.type().value().bedWorks(), "nations live in natural worlds only");
        test.assertValueEqual(a.level.dimensionType().height(), 384, "height of an ordinary overworld");
        test.assertTrue(server.registryAccess().registryOrThrow(Registries.LEVEL_STEM).stream().noneMatch(s -> s.generator() instanceof FrontierChunkGenerator),
                "a world of another type has got the frontier");
        for (String kind : new String[]{"dimension", "dimension_type"}) {
            test.assertTrue(FrontierGorgeGameTests.class.getResource("/data/minecraft/" + kind + "/overworld.json") == null
                            || !FrontierGorgeGameTests.class.getResource("/data/minecraft/" + kind + "/overworld.json").toString().contains("flickermark"),
                    "the overworld has been replaced: " + kind);
        }
        for (int i = 0; i <= FrontierBiomeSource.EDGES.length; i++) {
            test.assertTrue(server.registryAccess().registryOrThrow(Registries.BIOME).containsKey(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "frontier_band_" + i)), "band " + i);
        }
        a.done();
    }

    // ---- 2. Seams --------------------------------------------------------------------------------------

    /** Chunks across the bridge, the gorge, the ramp, the village and both walls. */
    private static List<ChunkPos> sample() {
        List<ChunkPos> out = new ArrayList<>();
        int[][] middles = {{0, 0}, {-60, -127}, {100, 110}, {-172, 4}, {-136, -286}, {-100, -228}, {-44, -286}, {FrontierPlan.VILLAGE_X, FrontierPlan.VILLAGE_Z},
                {FrontierPlan.VILLAGE_X + 32, FrontierPlan.VILLAGE_Z + 16}, {-504, -300}, {-470, 46}, {470, 60}, {556, 300}, {0, 500}, {-500, 1000}};
        for (int[] m : middles) {
            for (int i = 0; i < 4; i++) {
                out.add(new ChunkPos((m[0] >> 4) + (i & 1), (m[1] >> 4) + (i >> 1)));
            }
        }
        return out;
    }

    private static ProtoChunk stone(ServerLevel level, FrontierChunkGenerator generator, ChunkPos at) {
        Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        ProtoChunk chunk = new ProtoChunk(at, UpgradeData.EMPTY, level, biomes, null);
        // No beard for anybody: asking the level for structures would wait for the very thread that waits here
        StructureManager nobody = new StructureManager(level, new WorldOptions(0L, false, false), null) {
            @Override
            public List<StructureStart> startsForStructure(ChunkPos pos, Predicate<Structure> which) {
                return List.of();
            }
        };
        return (ProtoChunk) generator.fillFromNoise(Blender.empty(), level.getChunkSource().randomState(), nobody, chunk).join();
    }

    private static long print(ProtoChunk chunk) {
        long h = 1L;
        for (LevelChunkSection s : chunk.getSections()) {
            for (int i = 0; i < 4096; i++) {
                h = h * 31L + Block.getId(s.getBlockState(i & 15, i >> 8, i >> 4 & 15));
            }
        }
        for (Heightmap.Types t : new Heightmap.Types[]{Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG}) {
            for (int i = 0; i < 256; i++) {
                h = h * 31L + chunk.getHeight(t, i & 15, i >> 4);
            }
        }
        return h;
    }

    @GameTest(template = Arena.TEMPLATE, batch = "frontier_seams", timeoutTicks = 400)
    public static void stoneIsTheSameInWhateverOrderChunksAreAskedFor(GameTestHelper test) {
        Arena a = new Arena(test);
        ServerLevel level = FrontierStage.open(a.level.getServer());
        List<ChunkPos> order = sample();
        Map<ChunkPos, Long> first = new HashMap<>();
        for (int pass = 0; pass < 3; pass++) {
            FrontierChunkGenerator generator = (FrontierChunkGenerator) FrontierStage.stem(a.level.getServer()).generator();
            FrontierChunkGenerator fresh = new FrontierChunkGenerator(generator.getBiomeSource(), generator.generatorSettings());
            if (pass > 0) {
                Collections.shuffle(order, new Random(pass));
            }
            Map<ChunkPos, Long> now = Collections.synchronizedMap(new HashMap<>());
            long start = System.nanoTime();
            (pass == 2 ? order.parallelStream() : order.stream()).forEach(p -> now.put(p, print(stone(level, fresh, p))));
            FluctlightMod.LOGGER.info("Frontier stone, pass {}: {} ms per chunk", pass, Math.round((System.nanoTime() - start) / 1.0e5 / order.size()) / 10.0);
            if (pass == 0) {
                first.putAll(now);
            } else {
                first.forEach((p, print) -> test.assertValueEqual(now.get(p), print, "chunk " + p));
            }
        }
        // The river is full and nothing else is: where the plan has free land, there is land, and then nothing
        FrontierGround ground = FrontierPlan.get().ground();
        ProtoChunk river = stone(level, (FrontierChunkGenerator) level.getChunkSource().getGenerator(), new ChunkPos(0, 31));
        for (int i = 0; i < 256; i++) {
            int x = river.getPos().getBlockX(i & 15);
            int z = river.getPos().getBlockZ(i >> 4);
            int top = ground.surface(x, z);
            test.assertTrue(river.getBlockState(new BlockPos(x, top - 1, z)).isSolid(), "no bed at " + x + " " + z);
            for (int y = top; y < 200; y++) {
                BlockState state = river.getBlockState(new BlockPos(x, y, z));
                test.assertTrue(y < ground.water(x, z) ? state.is(Blocks.WATER) : state.isAir(), state + " at " + x + " " + y + " " + z);
            }
            test.assertValueEqual(level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState()), top, "what the map says of " + x + " " + z);
        }
        a.done();
    }

    // ---- 3. The village --------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "frontier_village", timeoutTicks = 1200)
    public static void villageHasOneBellOneMastAndNoBanner(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 1200L;
        ServerLevel level = FrontierStage.open(a.level.getServer());
        BlockPos bell = FrontierChunkGenerator.bell();
        test.assertTrue(bell != null, "no bell in the village");
        double ms = FrontierStage.build(level, bell, 72, 72);
        FluctlightMod.LOGGER.info("Frontier village: {} ms per chunk", Math.round(ms * 10.0) / 10.0);

        test.assertTrue(level.getBlockState(bell).is(Blocks.BELL), "the bell is " + level.getBlockState(bell));
        test.assertValueEqual(bell.getY(), FrontierGround.PLAIN + 12, "height of the bell");
        test.assertTrue(level.canSeeSky(bell.above()), "a roof over the bell");
        StructureStart start = level.structureManager().getStructureWithPieceAt(bell, StructureTags.VILLAGE);
        test.assertTrue(start.isValid() && start.getPieces().getFirst().getBoundingBox().getCenter().equals(bell), "the square is not where the bell is");
        int[] awake = FrontierPlan.awakening();
        BlockPos feet = new BlockPos(awake[0], awake[1], awake[2]);
        test.assertTrue(level.getBlockState(feet.below()).isSolid() && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty() && level.canSeeSky(feet), "nobody can wake up at " + feet);

        int beds = 0;
        int missing = 0;
        for (Fixture f : FrontierPlan.get().settlement().fixtures()) {
            BlockPos p = new BlockPos(f.x(), f.y(), f.z());
            beds += f.kind() == FixtureKind.BED ? 1 : 0;
            missing += f.kind() != FixtureKind.WARHORSE && level.getBlockState(p).isAir() ? 1 : 0;
            test.assertFalse(f.kind() == FixtureKind.BED && !level.getBlockState(p).is(BlockTags.BEDS), "no bed at " + p);
        }
        test.assertTrue(beds <= 14, beds + " beds");
        test.assertValueEqual(missing, 0, "fixtures that never came");
        for (Fixture f : FrontierPlan.get().settled(FrontierChunkGenerator.clothOf(level.getSeed()))) {
            BlockPos p = new BlockPos(f.x(), f.y(), f.z());
            test.assertFalse(f.kind() == FixtureKind.WOOL && f.tint() >= 0 && !level.getBlockState(p).is(BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(FixtureTable.of(f).getFirst().state()))), "cloth of another village at " + p);
        }
        int people = level.getEntitiesOfClass(Villager.class, new AABB(bell).inflate(80.0)).size();
        test.assertTrue(people >= 5, "only " + people + " villagers");

        Arena.visit(level, bell.getX() + 8, FrontierGround.PLAIN + 1, bell.getZ() + 20);
        a.doneWhen(() -> {
            long bells = level.getPoiManager().getCountInRange(h -> h.is(PoiTypes.MEETING), bell, 96, PoiManager.Occupancy.ANY);
            Settlement s = SettlementSavedData.of(level).nearest(Vec3.atCenterOf(bell), 48.0);
            List<BannerStandEntity> masts = level.getEntitiesOfClass(BannerStandEntity.class, new AABB(bell).inflate(64.0));
            if (bells != 1 || s == null || masts.size() != 1) {
                return false;
            }
            test.assertValueEqual(s.center(), bell, "middle of the village");
            test.assertValueEqual(s.mind().sovereign(), NationId.NONE, "whose village it is");
            BlockPos mast = masts.getFirst().blockPosition();
            test.assertValueEqual(mast, bell.offset(-3, 0, -3), "where the mast stands");
            for (int i = 0; i < 7; i++) {
                test.assertTrue(level.getBlockState(mast.above(i)).getCollisionShape(level, mast.above(i)).isEmpty(), "something in the way of the mast at " + i);
            }
            empty(level);
            return true;
        }, () -> "bells " + level.getPoiManager().getCountInRange(h -> h.is(PoiTypes.MEETING), bell, 96, PoiManager.Occupancy.ANY)
                + ", book " + SettlementSavedData.of(level).nearest(Vec3.atCenterOf(bell), 48.0)
                + ", masts " + level.getEntitiesOfClass(BannerStandEntity.class, new AABB(bell).inflate(64.0)).size());
    }

    private static void empty(ServerLevel level) {
        for (var p : List.copyOf(level.players())) {
            level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    // ---- 4. A battle on the bridge --------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "frontier_battle", timeoutTicks = 400)
    public static void threeHundredAgainstThreeHundredStandOnTheDeck(GameTestHelper test) {
        Arena a = new Arena(test);
        ServerLevel level = FrontierStage.open(a.level.getServer());
        double ms = FrontierStage.build(level, new BlockPos(0, FrontierGround.PLAIN, 0), 112, 128);
        FluctlightMod.LOGGER.info("Frontier bridge: {} ms per chunk", Math.round(ms * 10.0) / 10.0);
        test.assertValueEqual(level.getHeight(Heightmap.Types.MOTION_BLOCKING, 40, 40), FrontierGround.PLAIN, "height of the square");
        Mob walker = EntityType.VILLAGER.create(level);
        for (int y : new int[]{FrontierGround.PLAIN, 96}) {
            double floor = SafeGround.floorNear(level, walker, null, -20.5, y + 2, 0.5, 1, 3);
            test.assertTrue(Math.abs(floor - y) < 0.01, "floor near " + y + " is " + floor);
        }
        Arena.visit(level, -84.5, FrontierGround.PLAIN, 84.5);
        FrontierStage.wake(level, new BlockPos(0, FrontierGround.PLAIN, 0));
        var source = a.level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(-84.5, FrontierGround.PLAIN, 84.5)).withPermission(4).withSuppressedOutput();
        a.level.getServer().getCommands().performPrefixedCommand(source, "fmark battle start candelis " + SOLDIERS + " vs ordvarg " + SOLDIERS + " bridge");
        AABB deck = new AABB(-96.0, 130.0, -116.0, 96.0, 170.0, 116.0);
        List<RetainerEntity> all = level.getEntitiesOfClass(RetainerEntity.class, deck);
        test.assertValueEqual(all.size(), 2 * SOLDIERS, "soldiers on the deck");
        for (RetainerEntity r : all) {
            double feet = r.getVehicle() == null ? r.getY() : r.getVehicle().getY();
            test.assertTrue(Math.abs(feet - FrontierGround.PLAIN) < 1.1, r + " stands at " + feet);
            test.assertTrue(level.noCollision(r.getVehicle() == null ? r : r.getVehicle()), r + " is stuck");
        }
        test.runAtTickTime(60, () -> {
            List<RetainerEntity> still = level.getEntitiesOfClass(RetainerEntity.class, deck.inflate(0.0, 100.0, 0.0), RetainerEntity::isAlive);
            long fallen = still.stream().filter(r -> r.getY() < FrontierGround.PLAIN - 3).count();
            test.assertValueEqual(fallen, 0L, "soldiers under the bridge");
            test.assertTrue(still.size() > SOLDIERS, "only " + still.size() + " are left after three seconds");
            a.level.getServer().getCommands().performPrefixedCommand(source, "fmark battle clear");
            test.assertTrue(level.getEntitiesOfClass(RetainerEntity.class, deck).isEmpty(), "not cleared");
            FrontierStage.rest(level, new BlockPos(0, FrontierGround.PLAIN, 0));
            empty(level);
            a.done();
        });
    }

    // ---- 5. Without a client --------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "frontier_server", timeoutTicks = 100)
    public static void nothingOfTheFrontierKnowsAClient(GameTestHelper test) {
        Arena a = new Arena(test);
        test.assertValueEqual(FMLEnvironment.dist, Dist.DEDICATED_SERVER, "where the tests run");
        for (String name : new String[]{"world/frontier/FrontierChunkGenerator", "world/frontier/FrontierWorks", "world/frontier/FrontierWorld", "world/frontier/FrontierWorld$Place",
                "world/frontier/FrontierDensity", "world/frontier/FrontierBiomeSource", "world/frontier/RealmStructure", "world/arch/FixtureTable", "core/frontier/FrontierPlan",
                "core/frontier/FrontierGround", "core/frontier/GorgePath", "core/village/SpoolVillage", "registry/ModStructures", "command/FmarkCommand", "FluctlightMod"}) {
            try (InputStream in = FrontierGorgeGameTests.class.getResourceAsStream("/com/fluctlight/mc/" + name + ".class")) {
                String constants = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
                test.assertFalse(constants.contains("net/minecraft/client/"), name + " knows the client");
            } catch (IOException e) {
                throw new IllegalStateException(name, e);
            }
        }
        a.done();
    }
}
