package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.ai.FluctlightOverrideGoal;
import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * A horse that does not leave the one it carried. It stands where the rider fell, turns toward whoever comes near,
 * rears, and strikes with its forelegs. It goes a few steps toward them, never after them.
 *
 * Nothing takes the legs away from it meanwhile: the general override would let a frightened heart run.
 */
final class RiderlessVigil extends Goal {
    /** How far from the place it lets itself be drawn. */
    private static final double LEAVE = 6.0;
    private static final double NOTICE = 10.0;
    private static final double AT_THE_PLACE = 1.6;
    private static final double CLOSE_IN = 2.2;
    private static final long LOOK_INTERVAL = 10L;
    private static final long WINDUP = 8L;
    private static final long STRIKE_COOLDOWN = 30L;
    private static final long THREAT_COOLDOWN = 70L;
    private static final long SIGHT_RETRY = 4L;

    private final WarhorseEntity horse;
    private LivingEntity foe;
    private long nextLookAt;
    private long nextStrikeAt;
    private long nextThreatAt;
    /** When the hooves come down; -1 if they are on the ground. */
    private long landsAt = -1L;

    RiderlessVigil(WarhorseEntity horse) {
        this.horse = horse;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return horse.isGuarding() && !horse.isVehicle();
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        foe = null;
        landsAt = -1L;
        nextLookAt = 0L;
    }

    @Override
    public void stop() {
        foe = null;
        landsAt = -1L;
        BodyController.of(horse).release();
    }

    @Override
    public void tick() {
        long now = horse.level().getGameTime();
        Vec3 place = horse.guardPlace();
        if (now >= nextLookAt) {
            nextLookAt = now + LOOK_INTERVAL;
            foe = nearestFoe(place);
        }
        if (foe != null && (!foe.isAlive() || foe.isRemoved())) {
            foe = null;
        }
        BodyController body = BodyController.of(horse);
        if (foe != null) {
            body.lookAt(foe, 30.0f, 30.0f);
            horse.faceTowards(foe.getX(), foe.getZ());
        } else {
            body.lookAt(place.x, place.y, place.z, 10.0f, 20.0f); // the head hangs over the one on the ground
        }
        if (landsAt >= 0L) {
            if (now >= landsAt) {
                landsAt = -1L;
                if (foe != null) {
                    FluctlightOverrideGoal.safeAttack(horse, foe);
                }
            }
            return;
        }
        if (horse.isRearing(now)) {
            return;
        }
        if (foe != null && horse.isWithinMeleeAttackRange(foe)) {
            body.halt();
            if (now >= nextStrikeAt) {
                strike(now);
            }
            return;
        }
        boolean strayed = horse.distanceToSqr(place) > LEAVE * LEAVE;
        if (foe != null && !strayed && foe.distanceToSqr(place) <= LEAVE * LEAVE) {
            if (now >= nextThreatAt) {
                nextThreatAt = now + THREAT_COOLDOWN;
                body.halt();
                horse.rearUp(now);
            } else {
                body.walkTo(foe, 1.1, CLOSE_IN, PathLane.URGENT, now);
            }
            return;
        }
        body.walkTo(place.x, place.y, place.z, strayed ? 1.1 : 0.7, AT_THE_PLACE, PathLane.URGENT, now);
    }

    private void strike(long now) {
        if (ServerTickBudgets.hasLineOfSightBudgeted(horse, foe, true) != Sight.VISIBLE) {
            nextStrikeAt = now + SIGHT_RETRY;
            return;
        }
        nextStrikeAt = now + STRIKE_COOLDOWN;
        nextThreatAt = now + THREAT_COOLDOWN;
        landsAt = now + WINDUP;
        horse.rearUp(now);
    }

    private LivingEntity nearestFoe(Vec3 place) {
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity other : horse.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(place, NOTICE * 2.0, 8.0, NOTICE * 2.0))) {
            double d = horse.distanceToSqr(other);
            if (d < best && other != horse && other.isAlive() && horse.keepsOff(other)) {
                nearest = other;
                best = d;
            }
        }
        return nearest;
    }
}
