package com.fluctlight.mc.ai.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;

/**
 * Whether a body can stand somewhere without falling, burning or getting stuck. For the few steps that are taken
 * without a computed path. Deliberately strict: whatever is not plain walkable ground does not count.
 */
public final class SafeGround {
    private static final double STEP = 1.2;
    /** A floor this little below still counts as being on that height. */
    private static final double LEVEL = 0.9;
    /** A step, a body and a block to spare: closer than this below a roof there is only the top of some cupboard. */
    private static final int UNDER_ROOF = 5;
    /** Nobody is buried deeper than this, or the way out is over the top. */
    private static final int BURIED = 24;
    /** So far down one looks if there is nothing above. */
    private static final int SUNK = 3;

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

    /**
     * The floor nearest to a height, above or below. Not the top of whatever stands there: under a bridge or a roof
     * that would be the wrong one.
     *
     * @param up   how far above y a floor may be
     * @param down and how far below
     * @return NaN if there is none to stand on
     */
    public static double floorNear(ServerLevel level, Mob body, Entity except, double x, double y, double z, int up, int down) {
        for (int off = 0; off <= Math.max(up, down); off++) {
            double floor = off <= up ? floorAt(level, body, except, x, y + off, z, LEVEL) : Double.NaN;
            if (Double.isNaN(floor) && off > 0 && off <= down) {
                floor = floorAt(level, body, except, x, y - off, z, LEVEL);
            }
            if (!Double.isNaN(floor)) {
                return floor;
            }
        }
        return Double.NaN;
    }

    /** How many floors up somebody may look from here: as far as the sky, or to just below the roof. */
    public static int headroom(ServerLevel level, Entity who, int most) {
        BlockPos.MutableBlockPos pos = who.blockPosition().mutable();
        int feet = pos.getY();
        for (int up = Math.max(1, (int) Math.ceil(who.getBbHeight())); up <= most + UNDER_ROOF; up++) {
            pos.setY(feet + up);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return Math.max(0, up - UNDER_ROOF);
            }
        }
        return most;
    }

    /**
     * Frees a body that is stuck in stone: to the next floor above it with room for it, and only if there is none around,
     * to the top of everything.
     *
     * @return whether it was stuck
     */
    public static boolean liftOut(ServerLevel level, Entity who) {
        if (level.noCollision(who)) {
            return false;
        }
        double floor = roomNear(level, who);
        who.teleportTo(who.getX(), Double.isNaN(floor) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, who.getBlockX(), who.getBlockZ()) : floor, who.getZ());
        return true;
    }

    /** Upward first: a cave below the feet may be nearer, and nobody wants to be helped into that. */
    private static double roomNear(ServerLevel level, Entity who) {
        for (int off = 0; off <= BURIED + SUNK; off++) {
            double floor = roomAt(level, who, who.blockPosition().above(off <= BURIED ? off : BURIED - off));
            if (!Double.isNaN(floor)) {
                return floor;
            }
        }
        return Double.NaN;
    }

    private static double roomAt(ServerLevel level, Entity who, BlockPos pos) {
        double floor = pos.getY() + level.getBlockFloorHeight(pos);
        if (Double.isInfinite(floor)) {
            return Double.NaN;
        }
        AABB room = who.getDimensions(who.getPose()).makeBoundingBox(who.getX(), floor + 1e-3, who.getZ()).deflate(1e-3);
        return level.noBlockCollision(who, room) && !level.containsAnyLiquid(room) ? floor : Double.NaN;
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
