package com.fluctlight.mc.ai.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;

/**
 * Whether a body can stand somewhere without falling, burning or getting stuck. For the few steps that are taken
 * without a computed path. Deliberately strict: whatever is not plain walkable ground does not count.
 */
public final class SafeGround {
    private static final double STEP = 1.2;

    private SafeGround() {
    }

    /**
     * @param drop how far the floor may be below y
     * @return the height of the floor at (x, z), or NaN if there is none to stand on safely
     */
    public static double floorAt(ServerLevel level, Mob body, Entity except, double x, double y, double z, double drop) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int top = (int) Math.floor(y + STEP);
        int bottom = (int) Math.floor(y - drop);
        for (int by = top; by >= bottom; by--) {
            pos.set(Math.floor(x), by, Math.floor(z));
            double height = level.getBlockFloorHeight(pos);
            if (Double.isInfinite(height)) {
                continue;
            }
            double floor = by + height;
            if (floor > y + STEP) {
                continue;
            }
            boolean safe = floor >= y - drop
                    && WalkNodeEvaluator.getPathTypeStatic(body, pos.immutable()) == PathType.WALKABLE
                    && fits(level, body, except, x, floor, z);
            return safe ? floor : Double.NaN;
        }
        return Double.NaN;
    }

    /** Like {@link #floorAt}, and the ground halfway there is just as safe. */
    public static double stepTo(ServerLevel level, Mob body, double x, double z) {
        double half = floorAt(level, body, body, (body.getX() + x) * 0.5, body.getY(), (body.getZ() + z) * 0.5, STEP);
        return Double.isNaN(half) ? half : floorAt(level, body, body, x, half, z, STEP);
    }

    private static boolean fits(ServerLevel level, Mob body, Entity except, double x, double floor, double z) {
        AABB box = body.getDimensions(body.getPose()).makeBoundingBox(x, floor + 1e-3, z);
        return level.noBlockCollision(except, box.deflate(1e-3));
    }
}
