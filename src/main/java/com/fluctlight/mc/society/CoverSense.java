package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.mind.GroundScore;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * An eye for the ground: which of a few places nearby an enemy cannot see. Looks at one place per tick, and only
 * while a player is near enough to notice the difference.
 */
public final class CoverSense {
    private static final double NEAR_PLAYER = 24.0;
    private static final double DROP = 1.2;
    private static final double RISE = 1.0;
    /** Directions seen from straight away from the enemy, in radians, and how far. The first one is where it stands. */
    private static final double[] TURN = {0.0, 0.0, 0.7, -0.7, 1.4, -1.4};
    private static final double[] REACH = {0.0, 5.0, 4.0, 4.0, 3.5, 3.5};

    private final Mob mob;
    private final GroundScore.Taste taste;

    // The place it knows
    private boolean found;
    private double x;
    private double y;
    private double z;
    private long scoredAt = Long.MIN_VALUE / 2;
    private double scoredFoeX;
    private double scoredFoeZ;
    private long blockedUntil;

    // The search under way
    private int next = -1;
    private double originX;
    private double originY;
    private double originZ;
    private double awayX;
    private double awayZ;
    private boolean better;
    private float best;
    private double bestX;
    private double bestY;
    private double bestZ;

    CoverSense(Mob mob) {
        this(mob, GroundScore.Taste.HIDE);
    }

    /** @param taste {@code HIDE} or {@code CREEP_AWAY}: of the places out of sight, which it likes best */
    CoverSense(Mob mob, GroundScore.Taste taste) {
        this.mob = mob;
        this.taste = taste;
    }

    /**
     * Goes on looking for a place to hide from someone whose eyes are at the given point.
     *
     * @return whether it knows one now
     */
    boolean seek(ServerLevel level, double foeX, double foeEyeY, double foeZ, long now) {
        if (now < blockedUntil) {
            return false;
        }
        double mx = foeX - scoredFoeX;
        double mz = foeZ - scoredFoeZ;
        if (next < 0 && GroundScore.isStale(scoredAt, now, mx * mx + mz * mz)) {
            if (level.getNearestPlayer(mob, NEAR_PLAYER) == null) {
                found = false;
                return false;
            }
            begin(foeX, foeZ);
        }
        if (next >= 0) {
            look(level, foeX, foeEyeY, foeZ, now);
        }
        return found;
    }

    private void begin(double foeX, double foeZ) {
        next = 0;
        better = false;
        originX = mob.getX();
        originY = mob.getY();
        originZ = mob.getZ();
        double dx = originX - foeX;
        double dz = originZ - foeZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        awayX = len > 1e-3 ? dx / len : 1.0;
        awayZ = len > 1e-3 ? dz / len : 0.0;
        scoredFoeX = foeX;
        scoredFoeZ = foeZ;
    }

    private void look(ServerLevel level, double foeX, double foeEyeY, double foeZ, long now) {
        double cos = Math.cos(TURN[next]);
        double sin = Math.sin(TURN[next]);
        double px = originX + (awayX * cos - awayZ * sin) * REACH[next];
        double pz = originZ + (awayX * sin + awayZ * cos) * REACH[next];
        BlockPos column = BlockPos.containing(px, originY, pz);
        if (level.hasChunkAt(column)) {
            if (!ServerTickBudgets.tryConsumeFloorChecks(1)) {
                return; // the same place again next tick
            }
            double floor = REACH[next] == 0.0 ? originY : SafeGround.floorAt(level, mob, mob, px, originY, pz, DROP);
            if (!Double.isNaN(floor) && floor <= originY + RISE + 0.5) {
                if (!ServerTickBudgets.tryConsumeCoverClip()) {
                    return;
                }
                boolean covered = level.clip(new ClipContext(new Vec3(foeX, foeEyeY, foeZ),
                        new Vec3(px, floor + mob.getEyeHeight(), pz), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob))
                        .getType() != HitResult.Type.MISS;
                BlockPos at = BlockPos.containing(px, floor + 0.01, pz);
                float score = GroundScore.score(taste, covered, Ecology.isGap(level, at),
                        floor - originY, level.getMaxLocalRawBrightness(at), REACH[next]);
                if (covered && (!better || score > best)) {
                    better = true;
                    best = score;
                    bestX = px;
                    bestY = floor;
                    bestZ = pz;
                }
            }
        }
        if (++next >= TURN.length) {
            next = -1;
            scoredAt = now;
            found = better;
            x = bestX;
            y = bestY;
            z = bestZ;
        }
    }

    /** There is no way to that place from here. */
    void blocked(long until) {
        found = false;
        next = -1;
        blockedUntil = until;
    }

    void forget() {
        found = false;
        next = -1;
        scoredAt = Long.MIN_VALUE / 2;
    }

    public boolean isFound() {
        return found;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    boolean isThere() {
        return found && mob.distanceToSqr(x, y, z) <= 1.5 * 1.5;
    }
}
