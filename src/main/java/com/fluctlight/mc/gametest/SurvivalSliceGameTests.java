package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchGrid;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.RouteGraph;
import com.fluctlight.mc.core.arch.survival.DenseTownBlock;
import com.fluctlight.mc.core.arch.survival.Works;
import com.fluctlight.mc.core.village.VillageCloth;
import com.fluctlight.mc.entity.legion.BannerStandEntity;
import com.fluctlight.mc.realm.Settlement;
import com.fluctlight.mc.realm.SettlementSavedData;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.world.arch.ArchPalette;
import com.fluctlight.mc.world.arch.FixtureTable;
import com.fluctlight.mc.world.arch.SurvivalSlicePlacer;
import com.fluctlight.mc.world.frontier.FrontierChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The town, the bridge and the gatehouses in the overworld of the game itself, on a slope, among trees. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SurvivalSliceGameTests {
    private SurvivalSliceGameTests() {
    }

    // ---- The land -------------------------------------------------------------------------------------

    /** A spot with a hill in it and no sea: the nearest to the given corner of the world. */
    private static BlockPos hillside(ServerLevel level, int fromX, int fromZ, int halfX, int halfZ) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        for (int ring = 0; ring < 40; ring++) {
            for (int i = 0; i < 8; i++) {
                int x = fromX + ring * 96 + (i % 3) * 32;
                int z = fromZ + (i / 3) * 96;
                int low = Integer.MAX_VALUE;
                int high = Integer.MIN_VALUE;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        int y = generator.getBaseHeight(x + dx * halfX / 2, z + dz * halfZ / 2, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                        low = Math.min(low, y);
                        high = Math.max(high, y);
                    }
                }
                if (low >= 64 && high <= 110 && high - low >= 6 && high - low <= 24) {
                    return new BlockPos(x, generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random), z);
                }
            }
        }
        throw new IllegalStateException("no hillside anywhere");
    }

    private static int command(ServerLevel level, BlockPos feet, String piece) {
        return BannerAndBattleGameTests.run("fmark slice " + piece, BannerAndBattleGameTests.director(level, Vec3.atBottomCenterOf(feet)));
    }

    private static BlockPos origin(ServerLevel level, BlockPos feet, int dx, int dz) {
        return (level.getBlockState(feet).isCollisionShapeFullBlock(level, feet) ? feet.above() : feet).offset(dx, 0, dz);
    }

    private static void empty(ServerLevel level) {
        for (var p : List.copyOf(level.players())) {
            level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    // ---- What has to be true of everything that is built ----------------------------------------------

    private static BlockPos at(BlockPos origin, int x, int y, int z) {
        return origin.offset(x, y, z);
    }

    /** Every stone and every chair is where the drawing has it. */
    private static void standsAsDrawn(GameTestHelper test, ServerLevel level, BlockPos origin, ArchBlueprint plan, ArchGrid grid) {
        Box b = plan.bounds();
        Set<BlockPos> furniture = new HashSet<>();
        for (Fixture f : plan.fixtures()) {
            for (FixtureTable.Piece p : FixtureTable.of(f)) {
                BlockPos here = at(origin, f.x() + p.dx(), f.y() + p.dy(), f.z() + p.dz());
                furniture.add(here);
                String name = p.state().split("\\[")[0];
                BlockState state = level.getBlockState(here);
                test.assertTrue(f.tint() >= 0 || state.is(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name))), f.kind() + " at " + f.x() + " " + f.y() + " " + f.z() + " is " + state);
                test.assertFalse(state.isAir(), f.kind() + " is missing at " + f.x() + " " + f.y() + " " + f.z());
            }
        }
        for (int x = b.x0(); x < b.x1(); x++) {
            for (int z = b.z0(); z < b.z1(); z++) {
                for (int y = b.y0(); y < b.y1(); y++) {
                    int cell = grid.cell(x, y, z);
                    BlockPos here = at(origin, x, y, z);
                    if (cell != Cell.NONE && !furniture.contains(here)) {
                        BlockState state = level.getBlockState(here);
                        test.assertTrue(state.is(ArchPalette.stateOf(cell).getBlock()), plan.name() + " at " + x + " " + y + " " + z + " is " + state + ", drawn is " + ArchPalette.stateOf(cell));
                    }
                }
            }
        }
    }

    /** Caves have stones of their own that hang in the air, and those are nobody's fault. */
    private static void nothingFloats(GameTestHelper test, ServerLevel level, BlockPos origin, ArchBlueprint plan, Set<BlockPos> before) {
        List<String> floating = new ArrayList<>();
        for (BlockPos p : floating(level, origin, plan)) {
            if (!before.contains(p)) {
                floating.add(level.getBlockState(p).getBlock() + " at " + p.subtract(origin).toShortString());
            }
        }
        test.assertTrue(floating.isEmpty(), floating.size() + " blocks float: " + floating.subList(0, Math.min(6, floating.size())));
    }

    /** From the land outward, block to block. What is left over hangs in the air. */
    private static Set<BlockPos> floating(ServerLevel level, BlockPos origin, ArchBlueprint plan) {
        Box b = plan.bounds().grow(8);
        int x0 = b.x0();
        int y0 = b.y0() - 8;
        int z0 = b.z0();
        int wide = b.width();
        int deep = b.depth();
        int tall = b.y1() + 24 - y0;
        boolean[] held = new boolean[wide * deep * tall];
        ArrayDeque<int[]> next = new ArrayDeque<>();
        for (int x = 0; x < wide; x++) {
            for (int z = 0; z < deep; z++) {
                if (isThere(level, at(origin, x0 + x, y0, z0 + z))) {
                    held[(x * deep + z) * tall] = true;
                    next.add(new int[]{x, 0, z});
                }
            }
        }
        while (!next.isEmpty()) {
            int[] p = next.poll();
            for (Direction d : Direction.values()) {
                int x = p[0] + d.getStepX();
                int y = p[1] + d.getStepY();
                int z = p[2] + d.getStepZ();
                if (x < 0 || y < 0 || z < 0 || x >= wide || y >= tall || z >= deep || held[(x * deep + z) * tall + y] || !isThere(level, at(origin, x0 + x, y0 + y, z0 + z))) {
                    continue;
                }
                held[(x * deep + z) * tall + y] = true;
                next.add(new int[]{x, y, z});
            }
        }
        Set<BlockPos> floating = new HashSet<>();
        for (int x = 8; x < wide - 8; x++) {
            for (int z = 8; z < deep - 8; z++) {
                for (int y = 0; y < tall; y++) {
                    BlockPos here = at(origin, x0 + x, y0 + y, z0 + z);
                    // A branch may hold on to its tree by a corner; a wall may not, and neither may a chair
                    if (!held[(x * deep + z) * tall + y] && isThere(level, here) && !level.getBlockState(here).is(BlockTags.LEAVES)) {
                        floating.add(here);
                    }
                }
            }
        }
        return floating;
    }

    private static boolean isThere(ServerLevel level, BlockPos p) {
        BlockState state = level.getBlockState(p);
        return !state.isAir() && !state.is(Blocks.WATER) && !state.is(Blocks.LAVA);
    }

    /** What somebody walks through: nothing, a carpet, a slab on the floor, a door. */
    private static boolean isOpen(ServerLevel level, BlockPos p) {
        BlockState state = level.getBlockState(p);
        VoxelShape shape = state.getCollisionShape(level, p);
        return state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock || shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.5;
    }

    private static boolean isStandable(ServerLevel level, BlockPos p) {
        if (!isOpen(level, p) || !isOpen(level, p.above()) || !level.getFluidState(p).isEmpty()) {
            return false;
        }
        VoxelShape here = level.getBlockState(p).getCollisionShape(level, p);
        VoxelShape floor = level.getBlockState(p.below()).getCollisionShape(level, p.below());
        return !here.isEmpty() && !(level.getBlockState(p).getBlock() instanceof DoorBlock || level.getBlockState(p).getBlock() instanceof FenceGateBlock)
                || !floor.isEmpty() && floor.max(Direction.Axis.Y) > 0.5 && floor.max(Direction.Axis.Y) <= 1.0;
    }

    /** On foot, a block up and three down, from the road outside to every place that has a name. */
    private static void everyPlaceIsReached(GameTestHelper test, ServerLevel level, BlockPos origin, ArchBlueprint plan, BlockPos from) {
        Box b = plan.bounds().grow(40);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        test.assertTrue(isStandable(level, from), "nobody can stand at the start, " + from.subtract(origin) + ": " + level.getBlockState(from.below()) + ", " + level.getBlockState(from));
        seen.add(from);
        next.add(from);
        while (!next.isEmpty()) {
            BlockPos p = next.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy = 1; dy >= -3; dy--) {
                    BlockPos q = p.relative(d).above(dy);
                    if (!b.contains(q.getX() - origin.getX(), Math.clamp(q.getY() - origin.getY(), b.y0(), b.y1() - 1), q.getZ() - origin.getZ()) || seen.contains(q) || !isStandable(level, q)) {
                        continue;
                    }
                    boolean clear = dy == 1 ? isOpen(level, p.above(2)) : true;
                    for (int y = dy; clear && y <= 0; y++) {
                        clear = isOpen(level, p.relative(d).above(y)) && isOpen(level, p.relative(d).above(y + 1));
                    }
                    if (clear) {
                        seen.add(q);
                        next.add(q);
                    }
                }
            }
        }
        List<String> lost = new ArrayList<>();
        for (RouteGraph.Node n : plan.routes().nodes()) {
            BlockPos p = at(origin, n.x(), n.y(), n.z());
            boolean found = false;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                found |= seen.contains(q);
            }
            if (!found) {
                lost.add(n.name() + " " + n.x() + " " + n.y() + " " + n.z());
            }
        }
        test.assertTrue(lost.isEmpty(), "cut off: " + lost);
    }

    private static void everybodyIsFree(GameTestHelper test, ServerLevel level, BlockPos origin, Box b) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1()).move(origin), e -> !(e instanceof ServerPlayer))) {
            test.assertTrue(level.noBlockCollision(e, e.getBoundingBox().deflate(1.0e-3)), e.getType() + " is stuck at " + e.blockPosition().subtract(origin));
        }
    }

    // ---- 1. The whole slice ---------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "survival_slice", timeoutTicks = 1200)
    public static void sliceStandsInAnOrdinaryOverworld(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 1200L;
        ServerLevel level = FrontierStage.openOrdinary(a.level.getServer());
        test.assertTrue(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator g && !(g instanceof FrontierChunkGenerator), "no ordinary overworld");
        test.assertTrue(level.dimensionType().natural() && level.getMinBuildHeight() == -64 && level.getMaxBuildHeight() == 320, "not the height of the overworld");
        BlockPos feet = hillside(level, 0, 0, 92, 32);
        level.getChunk(feet);
        ServerPlayer player = Arena.visit(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        BlockPos origin = origin(level, feet, 0, 0);
        Works works = SurvivalSlicePlacer.Piece.SLICE.draw(DenseTownBlock.CLOTH);
        Set<BlockPos> before = floating(level, origin, works.plan());
        long start = System.nanoTime();
        test.assertValueEqual(command(level, feet, "place"), 1, "fmark slice place");
        FluctlightMod.LOGGER.info("Survival slice at {}: {} ms", origin, (System.nanoTime() - start) / 1_000_000L);

        ArchGrid grid = ArchGrid.build(works.plan());
        BlockPos bell = at(origin, works.bell()[0], works.bell()[1], works.bell()[2]);
        standsAsDrawn(test, level, origin, works.plan(), grid);
        nothingFloats(test, level, origin, works.plan(), before);
        everyPlaceIsReached(test, level, origin, works.plan(), at(origin, works.plan().bounds().x0() + 1, 0, 0));
        everybodyIsFree(test, level, origin, works.plan().bounds());
        test.assertTrue(level.noCollision(player), "whoever asked for it is stuck");
        moveIn(test, a, level, origin, works, bell, player);
    }

    // ---- 2. The town, twice ---------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "survival_town", timeoutTicks = 1200)
    public static void townBuiltTwiceIsStillOneTown(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 1200L;
        ServerLevel level = FrontierStage.openOrdinary(a.level.getServer());
        BlockPos feet = hillside(level, 0, 2400, 24, 24);
        level.getChunk(feet);
        BlockPos origin = origin(level, feet, -DenseTownBlock.SIZE / 2, -DenseTownBlock.STREET);
        ServerPlayer player = Arena.visit(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        Works works = DenseTownBlock.draw();
        Set<BlockPos> before = floating(level, origin, works.plan());
        test.assertValueEqual(command(level, feet, "town"), 1, "fmark slice town");
        test.assertValueEqual(command(level, origin.offset(DenseTownBlock.SIZE / 2, 0, DenseTownBlock.STREET), "town"), 1, "once more");
        ArchGrid grid = ArchGrid.build(works.plan());
        standsAsDrawn(test, level, origin, works.plan(), grid);
        nothingFloats(test, level, origin, works.plan(), before);
        everyPlaceIsReached(test, level, origin, works.plan(), at(origin, 1, 0, DenseTownBlock.STREET));
        everybodyIsFree(test, level, origin, works.plan().bounds());
        moveIn(test, a, level, origin, works, at(origin, DenseTownBlock.BELL[0], DenseTownBlock.BELL[1], DenseTownBlock.BELL[2]), player);
    }

    /** As many people as beds, one bell, one village in the book, and its one mast on the dais. */
    private static void moveIn(GameTestHelper test, Arena a, ServerLevel level, BlockPos origin, Works works, BlockPos bell, ServerPlayer player) {
        Box b = works.plan().bounds();
        AABB town = new AABB(bell).inflate(48.0);
        test.assertTrue(level.getBlockState(bell).is(Blocks.BELL) && level.canSeeSky(bell.above()), "the bell is " + level.getBlockState(bell));
        int beds = 0;
        for (BlockPos p : BlockPos.betweenClosed(at(origin, b.x0(), b.y0(), b.z0()), at(origin, b.x1() - 1, b.y1() - 1, b.z1() - 1))) {
            beds += level.getBlockState(p).getBlock() instanceof BedBlock ? 1 : 0;
        }
        test.assertValueEqual(beds, 2 * works.beds().size(), "halves of beds");
        test.assertTrue(works.beds().size() <= DenseTownBlock.MOST_BEDS, works.beds().size() + " beds");
        test.assertValueEqual(level.getEntitiesOfClass(Villager.class, town).size(), works.beds().size(), "villagers");
        long horses = works.plan().fixtures().stream().filter(f -> f.kind() == FixtureKind.WARHORSE).count();
        test.assertValueEqual((long) level.getEntitiesOfClass(Mob.class, new AABB(b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1()).move(origin), m -> m.getType() == ModEntities.WHITE_WARHORSE.get()).size(), horses, "horses");
        player.moveTo(bell.getX() + 4.5, bell.getY() + 1.0, bell.getZ() + 4.5);
        a.doneWhen(() -> {
            long bells = level.getPoiManager().getCountInRange(h -> h.is(PoiTypes.MEETING), bell, 96, PoiManager.Occupancy.ANY);
            List<BannerStandEntity> masts = level.getEntitiesOfClass(BannerStandEntity.class, town);
            Settlement s = SettlementSavedData.of(level).nearest(Vec3.atCenterOf(bell), 96.0);
            if (bells != 1 || s == null || masts.isEmpty()) {
                return false;
            }
            test.assertValueEqual(masts.size(), 1, "masts");
            test.assertValueEqual(s.center(), bell, "middle of the town");
            BlockPos mast = masts.getFirst().blockPosition();
            test.assertValueEqual(mast, bell.offset(-3, 0, -3), "where the mast stands");
            for (int i = 0; i < 7; i++) {
                test.assertTrue(level.getBlockState(mast.above(i)).isAir(), "something in the way of the mast at " + i);
            }
            test.assertTrue(SettlementSavedData.of(level).all().stream().filter(o -> o.center().closerThan(bell, 96.0)).count() == 1, "two villages in one place");
            empty(level);
            return true;
        }, () -> "bells " + level.getPoiManager().getCountInRange(h -> h.is(PoiTypes.MEETING), bell, 96, PoiManager.Occupancy.ANY)
                + ", book " + SettlementSavedData.of(level).nearest(Vec3.atCenterOf(bell), 96.0) + ", masts " + level.getEntitiesOfClass(BannerStandEntity.class, town).size());
    }

    // ---- 3. Each of the others by itself --------------------------------------------------------------

    private static void alone(GameTestHelper test, SurvivalSlicePlacer.Piece piece, int fromZ, int startX, int startZ) {
        Arena a = new Arena(test);
        ServerLevel level = FrontierStage.openOrdinary(a.level.getServer());
        BlockPos feet = hillside(level, 0, fromZ, 28, 24);
        level.getChunk(feet);
        BlockPos origin = origin(level, feet, 0, 0);
        Works works = piece.draw(VillageCloth.of(5, 0));
        Set<BlockPos> before = floating(level, origin, works.plan());
        test.assertValueEqual(command(level, feet, piece.key()), 1, "fmark slice " + piece.key());
        ArchGrid grid = ArchGrid.build(works.plan());
        standsAsDrawn(test, level, origin, works.plan(), grid);
        nothingFloats(test, level, origin, works.plan(), before);
        everyPlaceIsReached(test, level, origin, works.plan(), at(origin, startX, 0, startZ));
        everybodyIsFree(test, level, origin, works.plan().bounds());
        a.done();
    }

    @GameTest(template = Arena.TEMPLATE, batch = "survival_bridge", timeoutTicks = 400)
    public static void bridgeStandsByItself(GameTestHelper test) {
        alone(test, SurvivalSlicePlacer.Piece.BRIDGE, 4800, -19, 0);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "survival_white_gate", timeoutTicks = 400)
    public static void whiteGatehouseStandsByItself(GameTestHelper test) {
        alone(test, SurvivalSlicePlacer.Piece.WHITE_GATE, 7200, 0, 2);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "survival_black_gate", timeoutTicks = 400)
    public static void blackGatehouseStandsByItself(GameTestHelper test) {
        alone(test, SurvivalSlicePlacer.Piece.BLACK_GATE, 9600, 0, 2);
    }

    // ---- 4. Who may, and where ------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "survival_refusals", timeoutTicks = 100)
    public static void nobodyBuildsWithoutPermissionOrIntoTheSky(GameTestHelper test) {
        Arena a = new Arena(test);
        ServerLevel level = FrontierStage.openOrdinary(a.level.getServer());
        var director = BannerAndBattleGameTests.director(level, new Vec3(0.5, 300.0, 0.5));
        test.assertValueEqual(BannerAndBattleGameTests.run("fmark slice town", director), -1, "a town above the sky");
        test.assertValueEqual(BannerAndBattleGameTests.run("fmark slice town", director.withPosition(new Vec3(0.5, -62.0, 0.5))), -1, "a town below the bedrock");
        test.assertValueEqual(BannerAndBattleGameTests.run("fmark slice town", director.withPosition(new Vec3(0.5, 80.0, 0.5)).withPermission(0)), -1, "a town for anybody");
        ServerLevel nether = a.level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        if (nether != null) {
            test.assertValueEqual(BannerAndBattleGameTests.run("fmark slice town", director.withLevel(nether).withPosition(new Vec3(0.5, 64.0, 0.5))), -1, "a town in the Nether");
        }
        a.done();
    }

    // ---- 5. Without a client --------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "survival_server", timeoutTicks = 100)
    public static void nothingOfTheSliceKnowsAClient(GameTestHelper test) {
        Arena a = new Arena(test);
        test.assertValueEqual(FMLEnvironment.dist, Dist.DEDICATED_SERVER, "where the tests run");
        for (String name : new String[]{"world/arch/SurvivalSlicePlacer", "world/arch/SurvivalSlicePlacer$Piece", "world/arch/SurvivalSlicePlacer$Raised", "world/arch/FixtureTable", "world/arch/ArchPalette",
                "command/FmarkCommand", "realm/SettlementSavedData", "core/arch/SurvivalAudit", "core/arch/survival/Works", "core/arch/survival/Craft", "core/arch/survival/Roof",
                "core/arch/survival/Townhouse", "core/arch/survival/TownHouses", "core/arch/survival/Stonework", "core/arch/survival/DenseTownBlock", "core/arch/survival/TwoTierStoneBridge",
                "core/arch/survival/CompactWhiteGatehouse", "core/arch/survival/CompactBlackGatehouse", "core/arch/survival/SurvivalBorderSlice"}) {
            try (InputStream in = SurvivalSliceGameTests.class.getResourceAsStream("/com/fluctlight/mc/" + name + ".class")) {
                String constants = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
                test.assertFalse(constants.contains("net/minecraft/client/"), name + " knows the client");
                test.assertFalse(name.startsWith("core/") && (constants.contains("net/minecraft/") || constants.contains("net/neoforged/")), name + " knows the game");
            } catch (IOException e) {
                throw new IllegalStateException(name, e);
            }
        }
        a.done();
    }
}
