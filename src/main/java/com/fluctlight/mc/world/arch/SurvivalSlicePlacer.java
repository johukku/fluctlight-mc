package com.fluctlight.mc.world.arch;

import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchGrid;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.RouteGraph;
import com.fluctlight.mc.core.arch.survival.CompactBlackGatehouse;
import com.fluctlight.mc.core.arch.survival.CompactWhiteGatehouse;
import com.fluctlight.mc.core.arch.survival.DenseTownBlock;
import com.fluctlight.mc.core.arch.survival.SurvivalBorderSlice;
import com.fluctlight.mc.core.arch.survival.TwoTierStoneBridge;
import com.fluctlight.mc.core.arch.survival.Works;
import com.fluctlight.mc.core.realm.RealmAtlas;
import com.fluctlight.mc.core.village.VillageCloth;
import com.fluctlight.mc.realm.SettlementSavedData;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.world.frontier.FrontierWorld;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Puts the town, the bridge and the two gatehouses into land that was there before them. The land keeps its hills,
 * woods and caves: it gives way only where a wall, a room or the river goes, and where it falls off below a wall, the
 * wall goes on down until it stands on something.
 */
public final class SurvivalSlicePlacer {
    /** What can be asked for. The offset is where, on the plan, whoever asks is standing. */
    public enum Piece {
        SLICE("place", 0, 0, SurvivalBorderSlice.BOUNDS, SurvivalBorderSlice::draw,
                new int[]{SurvivalBorderSlice.TOWN_X + DenseTownBlock.BELL[0], DenseTownBlock.BELL[1], SurvivalBorderSlice.TOWN_Z + DenseTownBlock.BELL[2]}),
        TOWN("town", DenseTownBlock.SIZE / 2, DenseTownBlock.STREET, DenseTownBlock.BOUNDS, DenseTownBlock::draw, DenseTownBlock.BELL),
        BRIDGE("bridge", 0, 0, TwoTierStoneBridge.BOUNDS, TwoTierStoneBridge::draw, null),
        WHITE_GATE("white_gate", 0, 0, CompactWhiteGatehouse.BOUNDS, cloth -> CompactWhiteGatehouse.draw(), null),
        BLACK_GATE("black_gate", 0, 0, CompactBlackGatehouse.BOUNDS, cloth -> CompactBlackGatehouse.draw(), null);

        private final String key;
        private final int standX;
        private final int standZ;
        private final Box bounds;
        private final Function<VillageCloth, Works> drawing;
        private final int[] bell;

        Piece(String key, int standX, int standZ, Box bounds, Function<VillageCloth, Works> drawing, int[] bell) {
            this.key = key;
            this.standX = standX;
            this.standZ = standZ;
            this.bounds = bounds;
            this.drawing = drawing;
            this.bell = bell;
        }

        public String key() {
            return key;
        }

        public Works draw(VillageCloth cloth) {
            return drawing.apply(cloth);
        }
    }

    /**
     * What stands there now.
     *
     * @param origin    where (0, 0, 0) of the plan is in the world
     * @param bell      the bell, or null where there is no town
     * @param villagers how many have moved in
     */
    public record Raised(Works works, BlockPos origin, BlockPos bell, int villagers) {
        public BlockPos at(int x, int y, int z) {
            return origin.offset(x, y, z);
        }
    }

    /** Nobody has to be told of each of a hundred thousand blocks, except those who see them. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** Deeper than this nobody builds down for a wall. */
    private static final int DEEPEST = 64;
    /** So far beside a way the ground has to be there as well. */
    private static final int BESIDE = 1;
    private static final int ROAD_HALF = 2;
    private static final int ROAD_LONGEST = 48;
    private static final int ROAD_ROOM = 4;
    /** How far the branches of one tree reach, and how far leaves live from a branch. */
    private static final int BRANCHES = 6;
    private static final int LEAVES = 6;

    private final ServerLevel level;
    private final Works works;
    private final ArchBlueprint plan;
    private final ArchGrid grid;
    private final BlockPos origin;
    private final Box box;
    private final Map<BlockPos, BlockState> fixtures = new LinkedHashMap<>();
    /** Columns of the plan, grown by one, that the building has a say in. */
    private final boolean[][] ours;
    private final LongOpenHashSet needsGround = new LongOpenHashSet();
    private final LongOpenHashSet removed = new LongOpenHashSet();
    private final LongOpenHashSet felled = new LongOpenHashSet();

    private SurvivalSlicePlacer(ServerLevel level, Works works, BlockPos origin) {
        this.level = level;
        this.works = works;
        this.origin = origin;
        plan = works.plan();
        grid = ArchGrid.build(plan);
        box = plan.bounds();
        ours = new boolean[box.width() + 2][box.depth() + 2];
    }

    /**
     * Builds it at once. Loads the chunks it needs for that.
     *
     * @param at where somebody stands on the ground: that is the height of the street
     * @return null if the world is not deep or not high enough there
     */
    public static Raised place(ServerLevel level, BlockPos at, Piece piece) {
        BlockPos feet = level.getBlockState(at).isCollisionShapeFullBlock(level, at) ? at.above() : at;
        BlockPos origin = feet.offset(-piece.standX, 0, -piece.standZ);
        Box b = piece.bounds;
        if (origin.getY() + b.y0() <= level.getMinBuildHeight() || origin.getY() + b.y1() >= level.getMaxBuildHeight()) {
            return null;
        }
        BlockPos middle = origin.offset((b.x0() + b.x1()) / 2, 0, (b.z0() + b.z1()) / 2);
        FrontierWorld.prepare(level, middle, b.width() / 2 + ROAD_LONGEST, b.depth() / 2 + ROAD_LONGEST);
        BlockPos bell = piece.bell == null ? null : origin.offset(piece.bell[0], piece.bell[1], piece.bell[2]);
        BlockPos named = bell == null ? origin : bell;
        Works works = piece.draw(VillageCloth.of(RealmAtlas.settlementId(level.getSeed(), named.getX(), named.getY(), named.getZ())));
        SurvivalSlicePlacer placer = new SurvivalSlicePlacer(level, works, origin);
        placer.survey();
        placer.dig();
        placer.build();
        placer.furnish();
        works.plan().vows().entries().forEach(placer::lead);
        placer.tidy();
        placer.freeTheBuried();
        int villagers = placer.settle();
        if (bell != null) {
            SettlementSavedData.of(level).found(level, bell);
        }
        return new Raised(works, origin, bell, villagers);
    }

    // ---- What the building asks of the land -----------------------------------------------------------

    private void survey() {
        for (Fixture f : plan.fixtures()) {
            for (FixtureTable.Piece p : FixtureTable.of(f)) {
                fixtures.put(at(f.x() + p.dx(), f.y() + p.dy(), f.z() + p.dz()), parse(p.state()));
            }
            take(f.x(), f.z());
            ground(f.x(), f.y() - 1, f.z());
        }
        for (int x = box.x0(); x < box.x1(); x++) {
            for (int z = box.z0(); z < box.z1(); z++) {
                for (int y = box.y0(); y < box.y1(); y++) {
                    int cell = grid.cell(x, y, z);
                    if (cell == Cell.NONE) {
                        continue;
                    }
                    take(x, z);
                    ground(x, y - 1, z);
                    if (Cell.isVoid(cell) || Cell.role(cell) == BlockRole.WATER) {
                        ground(x - 1, y, z);
                        ground(x + 1, y, z);
                        ground(x, y, z - 1);
                        ground(x, y, z + 1);
                    }
                }
            }
        }
        for (RouteGraph.Node n : plan.routes().nodes()) {
            way(n.x(), n.y(), n.z());
        }
        for (RouteGraph.Edge e : plan.routes().edges()) {
            RouteGraph.Node a = plan.routes().node(e.from());
            RouteGraph.Node b = plan.routes().node(e.to());
            int steps = Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z()));
            for (int i = 1; i < steps && a.y() == b.y(); i++) {
                way(a.x() + Math.round((float) (b.x() - a.x()) * i / steps), a.y(), a.z() + Math.round((float) (b.z() - a.z()) * i / steps));
            }
        }
    }

    private void way(int x, int y, int z) {
        for (int dx = -BESIDE; dx <= BESIDE; dx++) {
            for (int dz = -BESIDE; dz <= BESIDE; dz++) {
                take(x + dx, z + dz);
                ground(x + dx, y - 1, z + dz);
            }
        }
    }

    private boolean isNear(int x, int z) {
        return x >= box.x0() - 1 && x <= box.x1() && z >= box.z0() - 1 && z <= box.z1();
    }

    private void take(int x, int z) {
        if (isNear(x, z)) {
            ours[x - box.x0() + 1][z - box.z0() + 1] = true;
        }
    }

    private boolean isOurs(int x, int z) {
        return isNear(x, z) && ours[x - box.x0() + 1][z - box.z0() + 1];
    }

    /** Where the plan is silent below the height of the street, it counts on the land being there. */
    private void ground(int x, int y, int z) {
        if (y < plan.site().surface(x, z) && grid.cell(x, y, z) == Cell.NONE) {
            needsGround.add(at(x, y, z).asLong());
        }
    }

    // ---- Stone by stone -------------------------------------------------------------------------------

    private void dig() {
        for (int x = box.x0() - 1; x <= box.x1(); x++) {
            for (int z = box.z0() - 1; z <= box.z1(); z++) {
                if (!isOurs(x, z)) {
                    continue;
                }
                for (int y = plan.site().surface(x, z); y < box.y1(); y++) {
                    BlockPos p = at(x, y, z);
                    if (grid.cell(x, y, z) == Cell.NONE && !fixtures.containsKey(p)) {
                        remove(p);
                    }
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        // A lake beside the town stays where it is
                        if (!isOurs(x + d.getStepX(), z + d.getStepZ()) && !level.getFluidState(p.relative(d)).isEmpty()) {
                            set(p.relative(d), footing(p.relative(d), ArchStyle.FRONTIER));
                        }
                    }
                }
            }
        }
    }

    private void build() {
        for (int x = box.x0(); x < box.x1(); x++) {
            for (int z = box.z0(); z < box.z1(); z++) {
                int lowest = Integer.MAX_VALUE;
                for (int y = box.y1() - 1; y >= box.y0(); y--) {
                    int cell = grid.cell(x, y, z);
                    if (cell == Cell.NONE) {
                        continue;
                    }
                    BlockPos p = at(x, y, z);
                    if (cell != Cell.CLEAR) {
                        BlockState stone = ArchPalette.stateOf(cell);
                        if (level.getBlockState(p).getBlock() != stone.getBlock()) {
                            remove(p);
                        }
                        set(p, stone);
                        lowest = y;
                    } else if (!fixtures.containsKey(p)) {
                        remove(p);
                    }
                }
                if (lowest <= plan.site().surface(x, z)) {
                    fillColumnDown(at(x, lowest - 1, z), Cell.style(grid.cell(x, lowest, z)));
                }
            }
        }
        needsGround.forEach(key -> {
            BlockPos p = BlockPos.of(key);
            if (!holds(p)) {
                boolean open = p.getY() + 1 == origin.getY() && Cell.isVoid(grid.cell(p.getX() - origin.getX(), 0, p.getZ() - origin.getZ()));
                set(p, open ? ArchPalette.stateOf(BlockRole.TURF, BlockShape.FULL, ArchStyle.FRONTIER) : footing(p, ArchStyle.FRONTIER));
            }
            fillColumnDown(p.below(), ArchStyle.FRONTIER);
        });
    }

    /** From here on down to whatever carries a house. */
    private void fillColumnDown(BlockPos from, ArchStyle style) {
        BlockPos.MutableBlockPos p = from.mutable();
        for (int i = 0; i < DEEPEST && p.getY() > level.getMinBuildHeight() && !isPlanned(p) && !holds(p); i++, p.move(Direction.DOWN)) {
            set(p.immutable(), footing(p, style));
        }
    }

    private boolean isPlanned(BlockPos p) {
        return grid.cell(p.getX() - origin.getX(), p.getY() - origin.getY(), p.getZ() - origin.getZ()) != Cell.NONE;
    }

    /** Whether a wall can stand on this. A tree is no ground, and neither is a lake. */
    private boolean holds(BlockPos p) {
        BlockState state = level.getBlockState(p);
        return !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES) && state.getFluidState().isEmpty() && state.isFaceSturdy(level, p, Direction.UP)
                && state.isCollisionShapeFullBlock(level, p);
    }

    private static BlockState footing(BlockPos p, ArchStyle style) {
        boolean old = Math.floorMod(p.getX() * 73 ^ p.getY() * 179 ^ p.getZ() * 283, 5) == 0;
        return ArchPalette.stateOf(old ? BlockRole.MOSS : BlockRole.PLINTH, BlockShape.FULL, style);
    }

    private void furnish() {
        fixtures.forEach((p, state) -> {
            // What is there already keeps whoever sleeps in it, and what somebody has put into it
            if (!level.getBlockState(p).is(state.getBlock())) {
                set(p, state);
            }
        });
        fixtures.forEach((p, state) -> {
            if (state.getBlock() instanceof CrossCollisionBlock) {
                level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), QUIET);
            }
        });
    }

    // ---- The road out of it ---------------------------------------------------------------------------

    /** From the end of the street to the land as it is, up or down a block for every two. */
    private void lead(int[] entry) {
        int[] room = {entry[2] - box.z0(), box.x1() - 1 - entry[0], box.z1() - 1 - entry[2], entry[0] - box.x0()};
        int side = 0;
        for (int i = 1; i < 4; i++) {
            side = room[i] < room[side] ? i : side;
        }
        Direction out = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}[side];
        Direction across = out.getClockWise();
        BlockPos middle = at(entry[0], entry[1], entry[2]);
        for (int i = 1; i <= ROAD_LONGEST; i++) {
            middle = middle.relative(out);
            int land = landAt(middle);
            if (i > 2 && land == middle.getY()) {
                return;
            }
            if (i % 2 == 0) {
                middle = middle.above(Integer.signum(land - middle.getY()));
            }
            for (int w = -ROAD_HALF; w <= ROAD_HALF; w++) {
                BlockPos feet = middle.relative(across, w);
                if (isPlanned(feet) || isPlanned(feet.below())) {
                    continue;
                }
                boolean worn = Math.floorMod(feet.getX() * 31 ^ feet.getZ() * 57, 3) == 0;
                set(feet.below(), ArchPalette.stateOf(worn ? BlockRole.PLINTH : BlockRole.ROAD, BlockShape.FULL, ArchStyle.FRONTIER));
                fillColumnDown(feet.below(2), ArchStyle.FRONTIER);
                for (int up = 0; up < ROAD_ROOM && !isPlanned(feet.above(up)); up++) {
                    remove(feet.above(up));
                }
            }
        }
    }

    /** Where somebody would have their feet in this column: on the land, or on the water. */
    private int landAt(BlockPos near) {
        BlockPos.MutableBlockPos p = near.mutable();
        for (int y = near.getY() + ROAD_LONGEST / 2; y > near.getY() - ROAD_LONGEST; y--) {
            p.setY(y);
            if (holds(p) || !level.getFluidState(p).isEmpty()) {
                return y + 1;
            }
        }
        return near.getY();
    }

    // ---- What the work has left behind ----------------------------------------------------------------

    private void tidy() {
        LongOpenHashSet near = new LongOpenHashSet();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        Map<BlockPos, BlockPos> stump = new HashMap<>();
        felled.forEach(key -> {
            BlockPos p = BlockPos.of(key);
            next.add(p);
            stump.put(p, p);
        });
        // Half a tree does not stay up: what hung on a trunk that is gone comes down with it
        while (!next.isEmpty()) {
            BlockPos p = next.poll();
            BlockPos root = stump.get(p);
            near.add(p.asLong());
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) {
                if (!stump.containsKey(q) && Math.max(Math.abs(q.getX() - root.getX()), Math.abs(q.getZ() - root.getZ())) <= BRANCHES && !isPlanned(q)
                        && !fixtures.containsKey(q) && level.getBlockState(q).is(BlockTags.LOGS)) {
                    BlockPos log = q.immutable();
                    stump.put(log, root);
                    next.add(log);
                    remove(log);
                }
            }
        }
        wither(near);
        // Grass without a ground, vines without a trunk, the upper half of a flower
        ArrayDeque<Long> loose = new ArrayDeque<>(removed);
        while (!loose.isEmpty()) {
            BlockPos p = BlockPos.of(loose.poll());
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                BlockState state = level.getBlockState(q);
                if (!state.isAir() && state.getFluidState().isEmpty() && !isPlanned(q) && !fixtures.containsKey(q) && !state.canSurvive(level, q)) {
                    set(q, Blocks.AIR.defaultBlockState());
                    loose.add(q.asLong());
                }
            }
        }
    }

    /** Leaves that no branch reaches any more go at once, and not one by one over the next hour. */
    private void wither(LongOpenHashSet stumps) {
        LongOpenHashSet orphans = new LongOpenHashSet();
        stumps.forEach(key -> {
            BlockPos s = BlockPos.of(key);
            for (BlockPos q : BlockPos.betweenClosed(s.offset(-LEAVES, -LEAVES, -LEAVES), s.offset(LEAVES, LEAVES, LEAVES))) {
                if (!orphans.contains(q.asLong()) && isWild(q)) {
                    orphans.add(q.asLong());
                }
            }
        });
        ArrayDeque<BlockPos> alive = new ArrayDeque<>();
        Map<BlockPos, Integer> far = new HashMap<>();
        orphans.forEach(key -> {
            BlockPos leaf = BlockPos.of(key);
            for (Direction d : Direction.values()) {
                BlockPos q = leaf.relative(d);
                BlockState state = level.getBlockState(q);
                // A branch, or leaves farther out that hold on to a tree nobody has touched
                int distance = state.is(BlockTags.LOGS) ? 0 : isWild(q) && !orphans.contains(q.asLong()) ? state.getValue(LeavesBlock.DISTANCE) : LEAVES;
                if (distance < LEAVES && distance + 1 < far.getOrDefault(leaf, LEAVES + 1)) {
                    far.put(leaf, distance + 1);
                }
            }
        });
        alive.addAll(far.keySet());
        while (!alive.isEmpty()) {
            BlockPos p = alive.poll();
            int distance = far.get(p) + 1;
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if (distance <= LEAVES && orphans.contains(q.asLong()) && distance < far.getOrDefault(q, LEAVES + 1)) {
                    far.put(q, distance);
                    alive.add(q);
                }
            }
        }
        orphans.forEach(key -> {
            BlockPos leaf = BlockPos.of(key);
            Integer distance = far.get(leaf);
            if (distance == null) {
                remove(leaf);
            } else {
                level.setBlock(leaf, level.getBlockState(leaf).setValue(LeavesBlock.DISTANCE, distance), QUIET);
            }
        });
    }

    private boolean isWild(BlockPos p) {
        BlockState state = level.getBlockState(p);
        return state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT);
    }

    // ---- Who lives there ------------------------------------------------------------------------------

    private AABB room() {
        return new AABB(box.x0(), box.y0(), box.z0(), box.x1(), box.y1(), box.z1()).move(origin);
    }

    private void freeTheBuried() {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, room().inflate(ROAD_LONGEST, 0.0, ROAD_LONGEST), e -> !e.isSpectator() && !e.isPassenger())) {
            SafeGround.liftOut(level, e);
        }
    }

    /** One for every bed, and nobody twice if the town is built again where it stands. */
    private int settle() {
        for (Fixture f : plan.fixtures()) {
            BlockPos p = at(f.x(), f.y(), f.z());
            if (f.kind() == FixtureKind.WARHORSE && level.getEntitiesOfClass(Mob.class, new AABB(p).inflate(3.0), m -> m.getType() == ModEntities.WHITE_WARHORSE.get()).isEmpty()) {
                settle(ModEntities.WHITE_WARHORSE.get(), p, 180.0f + 90.0f * f.facing().ordinal());
            }
        }
        List<int[]> beds = works.beds();
        int there = beds.isEmpty() ? 0 : level.getEntitiesOfClass(Villager.class, room()).size();
        int moved = 0;
        for (int i = there; i < beds.size(); i++) {
            int[] bed = beds.get(i);
            moved += settle(EntityType.VILLAGER, besideBed(at(bed[0], bed[1], bed[2])), i * 37.0f) ? 1 : 0;
        }
        return moved;
    }

    private BlockPos besideBed(BlockPos bed) {
        for (BlockPos p : BlockPos.betweenClosed(bed.offset(-1, 0, -1), bed.offset(1, 0, 1))) {
            if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                    && level.noCollision(EntityType.VILLAGER.getDimensions().makeBoundingBox(p.getX() + 0.5, p.getY(), p.getZ() + 0.5))) {
                return p.immutable();
            }
        }
        return bed.above();
    }

    private boolean settle(EntityType<? extends Mob> kind, BlockPos p, float yaw) {
        Mob mob = kind.create(level);
        if (mob == null) {
            return false;
        }
        mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0.0f);
        mob.setPersistenceRequired();
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
        return level.addFreshEntity(mob);
    }

    // ---- Tools ----------------------------------------------------------------------------------------

    private BlockPos at(int x, int y, int z) {
        return origin.offset(x, y, z);
    }

    private void set(BlockPos p, BlockState state) {
        level.setBlock(p, state, QUIET);
    }

    private void remove(BlockPos p) {
        BlockState state = level.getBlockState(p);
        if (state.isAir()) {
            return;
        }
        if (state.is(BlockTags.LOGS)) {
            felled.add(p.asLong());
        }
        removed.add(p.asLong());
        set(p, Blocks.AIR.defaultBlockState());
    }

    private static BlockState parse(String name) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), name, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("A fixture names a block that does not exist: " + name, e);
        }
    }
}
