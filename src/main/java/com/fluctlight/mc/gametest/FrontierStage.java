package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.world.frontier.FrontierWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Unit;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.stream.Stream;

/**
 * A whole level of the frontier beside the flat world of the tests, made from the preset as a new world would be. What
 * an earlier run has left of it is thrown away first.
 */
final class FrontierStage {
    static final ResourceKey<WorldPreset> PRESET = ResourceKey.create(Registries.WORLD_PRESET, ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "frontier"));
    private static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "gametest_frontier"));
    /** Land as anybody gets it who creates a world and touches nothing. */
    private static final ResourceKey<Level> ORDINARY = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "gametest_ordinary"));
    private static final long SEED = 20270102L;

    private FrontierStage() {
    }

    static LevelStem stem(MinecraftServer server) {
        return server.registryAccess().registryOrThrow(Registries.WORLD_PRESET).getOrThrow(PRESET).createWorldDimensions().dimensions().get(LevelStem.OVERWORLD);
    }

    static ServerLevel open(MinecraftServer server) {
        return open(server, KEY, stem(server));
    }

    /** The overworld of the game itself, with its hills, woods and caves. */
    static ServerLevel openOrdinary(MinecraftServer server) {
        return open(server, ORDINARY, server.registryAccess().registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions().dimensions().get(LevelStem.OVERWORLD));
    }

    private static ServerLevel open(MinecraftServer server, ResourceKey<Level> key, LevelStem stem) {
        ServerLevel known = server.getLevel(key);
        if (known != null) {
            return known;
        }
        LevelStorageSource.LevelStorageAccess storage = field(server, "storageSource");
        throwAway(storage.getDimensionPath(key));
        ServerLevel level = new ServerLevel(server, FrontierStage.<Executor>field(server, "executor"), storage, new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData()),
                key, stem, new Silent(), false, SEED, List.of(), false, null);
        level.noSave = true;
        server.forgeGetWorldMap().put(key, level);
        server.markWorldsDirty();
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        return level;
    }

    /** @return milliseconds per chunk, everything up to light and entities included */
    static double build(ServerLevel level, BlockPos middle, int halfX, int halfZ) {
        // The tests run in a world without structures, and nobody plays in one of those
        WorldOptions bare = options(level, new WorldOptions(level.getSeed(), true, false));
        long start = System.nanoTime();
        try {
            FrontierWorld.prepare(level, middle, halfX, halfZ);
        } finally {
            options(level, bare);
        }
        int n = ((middle.getX() + halfX >> 4) - (middle.getX() - halfX >> 4) + 1) * ((middle.getZ() + halfZ >> 4) - (middle.getZ() - halfZ >> 4) + 1);
        return (System.nanoTime() - start) / 1.0e6 / n;
    }

    /** Keeps the land there awake, as somebody who plays there would. */
    static void wake(ServerLevel level, BlockPos middle) {
        level.getChunkSource().addRegionTicket(TicketType.START, new ChunkPos(middle), 12, Unit.INSTANCE);
    }

    static void rest(ServerLevel level, BlockPos middle) {
        level.getChunkSource().removeRegionTicket(TicketType.START, new ChunkPos(middle), 12, Unit.INSTANCE);
    }

    private static WorldOptions options(ServerLevel level, WorldOptions wanted) {
        try {
            Field f = PrimaryLevelData.class.getDeclaredField("worldOptions");
            f.setAccessible(true);
            WorldOptions before = (WorldOptions) f.get(level.getServer().getWorldData());
            f.set(level.getServer().getWorldData(), wanted);
            return before;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(MinecraftServer server, String name) {
        try {
            Field f = MinecraftServer.class.getDeclaredField(name);
            f.setAccessible(true);
            return (T) f.get(server);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name, e);
        }
    }

    private static void throwAway(Path folder) {
        if (!Files.exists(folder) || !folder.toString().contains("gametest_")) {
            return;
        }
        try (Stream<Path> all = Files.walk(folder)) {
            for (Path p : all.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final class Silent implements ChunkProgressListener {
        @Override
        public void updateSpawnPos(ChunkPos center) {
        }

        @Override
        public void onStatusChange(ChunkPos pos, ChunkStatus status) {
        }

        @Override
        public void start() {
        }

        @Override
        public void stop() {
        }
    }
}
