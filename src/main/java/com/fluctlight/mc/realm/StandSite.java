package com.fluctlight.mc.realm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Looks for a place where a mast can stand without anything having to give way. */
final class StandSite {
    private static final int NEAREST = 3;
    private static final int FARTHEST = 12;
    private static final int UP_AND_DOWN = 5;
    private static final int ROOM = 7;
    /** Under a roof the mast goes through it, which nobody likes, but better than none. */
    private static final int LITTLE_ROOM = 3;

    private StandSite() {
    }

    /** The first good place around the middle of the village, going outward; or null. */
    static BlockPos find(ServerLevel level, BlockPos center) {
        BlockPos open = find(level, center, ROOM);
        return open != null ? open : find(level, center, LITTLE_ROOM);
    }

    private static BlockPos find(ServerLevel level, BlockPos center, int room) {
        for (int ring = NEAREST; ring <= FARTHEST; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring || !level.isLoaded(center.offset(dx, 0, dz))) {
                        continue;
                    }
                    for (int i = 0; i <= 2 * UP_AND_DOWN; i++) {
                        BlockPos at = center.offset(dx, (i & 1) == 0 ? i / 2 : -(i + 1) / 2, dz);
                        if (isGood(level, at, room)) {
                            return at;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isGood(ServerLevel level, BlockPos at, int room) {
        BlockState ground = level.getBlockState(at.below());
        if (!ground.isFaceSturdy(level, at.below(), Direction.UP) || ground.hasBlockEntity()) {
            return false;
        }
        BlockPos.MutableBlockPos up = at.mutable();
        for (int i = 0; i < room; i++, up.move(Direction.UP)) {
            BlockState state = level.getBlockState(up);
            if (!state.getCollisionShape(level, up).isEmpty() || !state.getFluidState().isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
