package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;

/**
 * Looks at the ground a horse is about to gallop over. The answer is kept for a few ticks: the horse is hardly
 * further by then, and the looks of one tick are shared by the whole server.
 */
final class LaneSurvey {
    /** Closer together than a horse is long, so that no wall fits in between. */
    private static final double STRIDE = 1.25;
    private static final double HALF_WIDE = 0.55;
    private static final double STEP_UP = 1.1;
    private static final double DROP = 1.5;
    /** In the middle of a leap the ground is this much further down than it is dangerous. */
    private static final double LEAP = 1.5;
    private static final double HORSE_HIGH = 1.75;
    private static final double RIDER_HIGH = 2.9;
    private static final long KEPT = 3L;
    /** Without budget an older answer is still better than none. */
    private static final long STALE = 10L;
    private static final float SAME_HEADING = 6.0f;

    private final WarhorseEntity horse;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private boolean open = true;
    private double ahead;
    private float heading;
    private long lookedAt = Long.MIN_VALUE / 2;

    LaneSurvey(WarhorseEntity horse) {
        this.horse = horse;
    }

    boolean isOpen(ServerLevel level, double wanted, long now) {
        long age = now - lookedAt;
        boolean answers = age <= STALE && Mth.degreesDifferenceAbs(heading, horse.getYRot()) <= SAME_HEADING
                && (open ? wanted <= ahead : wanted >= ahead);
        if (answers && age < KEPT) {
            return open;
        }
        int steps = Math.max(1, Mth.ceil(wanted / STRIDE));
        if (!ServerTickBudgets.tryConsumeFloorChecks(steps * 2)) {
            return !answers || open;
        }
        lookedAt = now;
        ahead = wanted;
        heading = horse.getYRot();
        open = look(level, wanted, steps);
        return open;
    }

    private boolean look(ServerLevel level, double wanted, int steps) {
        double yaw = Math.toRadians(horse.getYRot());
        double dx = -Math.sin(yaw);
        double dz = Math.cos(yaw);
        double y = horse.getY();
        for (int i = 1; i <= steps; i++) {
            double far = wanted * i / steps;
            double x = horse.getX() + dx * far;
            double z = horse.getZ() + dz * far;
            double drop = i > 1 || horse.onGround() ? DROP : DROP + LEAP;
            double left = floorAt(level, x + dz * HALF_WIDE, y, z - dx * HALF_WIDE, drop);
            double right = floorAt(level, x - dz * HALF_WIDE, y, z + dx * HALF_WIDE, drop);
            if (Double.isNaN(left) || Double.isNaN(right)) {
                return false;
            }
            y = Math.max(left, right);
            // What is lower than a step is climbed; everything above that has to be free, rider included
            AABB body = new AABB(x - HALF_WIDE, y + STEP_UP + 0.05, z - HALF_WIDE,
                    x + HALF_WIDE, y + (horse.isVehicle() ? RIDER_HIGH : HORSE_HIGH), z + HALF_WIDE);
            if (!level.noBlockCollision(horse, body)) {
                return false;
            }
        }
        return true;
    }

    /** The height of ground that carries a horse, or NaN: too high, too deep, burning, or under water. */
    private double floorAt(ServerLevel level, double x, double y, double z, double drop) {
        pos.set(x, y, z);
        if (!level.isLoaded(pos)) {
            return Double.NaN;
        }
        int bottom = Mth.floor(y - drop);
        for (int by = Mth.floor(y + STEP_UP); by >= bottom; by--) {
            pos.setY(by);
            double height = level.getBlockFloorHeight(pos);
            double floor = by + height;
            if (Double.isInfinite(height) || floor > y + STEP_UP) {
                continue;
            }
            return floor >= y - drop && isFooting(level, x, floor, z) ? floor : Double.NaN;
        }
        return Double.NaN;
    }

    private boolean isFooting(ServerLevel level, double x, double floor, double z) {
        pos.set(x, floor + 1e-3, z);
        if (level.getFluidState(pos).is(FluidTags.WATER) && level.getFluidState(pos.above()).is(FluidTags.WATER)) {
            return false;
        }
        PathType type = WalkNodeEvaluator.getPathTypeStatic(horse, pos);
        return switch (type) {
            case LAVA, DAMAGE_FIRE, DAMAGE_OTHER, DAMAGE_CAUTIOUS, POWDER_SNOW, DANGER_POWDER_SNOW -> false;
            default -> true;
        };
    }
}
