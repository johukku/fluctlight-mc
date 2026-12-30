package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.mind.FireLane;
import com.fluctlight.mc.core.mind.GazeEase;
import com.fluctlight.mc.core.mind.TacticalMind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.phys.Vec3;

/**
 * A breeze plays with whoever it meets. Its Brain decides everything it does; this only adds what one sees of it: the
 * eyes are where it will jump before it jumps, and back on the other the moment after. At a middling distance it drifts
 * around them. And it does not blow at a friend: it waits a moment, and if they do not move, it does.
 */
public final class BreezeConduct extends MonsterConduct {
    private static final double NEAREST = 6.0;
    private static final double FARTHEST = 12.0;
    private static final double SIGHT = 16.0;
    private static final int FRIENDS = 4;
    private static final long AHEAD = 7L;
    /** How long it watches someone move to tell where they are going. */
    private static final long STRIDE = 4L;
    private static final long DRIFT = 11L;
    private static final long DRIFT_PAUSE = 24L;
    private static final double DRIFT_STEP = 0.055;
    private static final double DRIFT_LENGTH = 1.5;
    private static final long HOLDS_FOR = 12L;
    private static final long THEN_NOT_FOR = 60L;
    private static final long HOLD_STEP = 3L;
    private static final long PLAYS = 60L;
    private static final long PLAY_PAUSE = 70L;

    private final Breeze breeze;
    private final LivingEntity[] friends = new LivingEntity[FRIENDS];
    private int friendCount;
    private LivingEntity curiosity;
    private LivingEntity noticed;
    private double noticedAt;
    private long playsUntil;
    private long playsAgainAt;

    private Object aim;
    private Vec3 aimAt;
    private long aimUntil;
    private double watchedX;
    private double watchedZ;
    private long watchedAt = Long.MIN_VALUE / 2;
    private double wayX;
    private double wayZ;
    private int side = handedness();
    private double driftX;
    private double driftZ;
    private long driftUntil;
    private long nextDriftAt;
    private long heldSince = -1L;
    private long freeUntil;

    BreezeConduct(Breeze breeze) {
        super(breeze);
        this.breeze = breeze;
    }

    @Override
    protected boolean isMate(Mob other) {
        return other.getType() == mob.getType();
    }

    @Override
    protected double earshot() {
        return SIGHT;
    }

    @Override
    protected boolean engages(ServerLevel level, LivingEntity enemy, long now) {
        return false; // the Brain does
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now) {
    }

    @Override
    protected void beginNotice() {
        friendCount = 0;
        java.util.Arrays.fill(friends, null);
        noticed = null;
        noticedAt = FARTHEST * FARTHEST;
    }

    @Override
    protected void notice(LivingEntity other) {
        boolean friend = other instanceof Mob m && isMate(m) || lambda(SocietyDirector.heart(mob), other) > TacticalMind.SPARED_LAMBDA;
        if (friend && friendCount < FRIENDS) {
            friends[friendCount++] = other;
        }
        double d = other.distanceToSqr(mob);
        if (d < noticedAt && !other.isSpectator()) {
            noticed = other;
            noticedAt = d;
        }
    }

    // ---- Every tick, after the Brain ------------------------------------------------------------------

    @Override
    public void afterGoals(ServerLevel level, long now) {
        if (mob.isPassenger() || mob.isNoAi()) {
            return;
        }
        Brain<Breeze> brain = breeze.getBrain();
        LivingEntity enemy = brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (enemy != null && enemy.isAlive()) {
            curiosity = null;
            minds(brain, enemy, now);
            watch(brain, enemy, now);
            circle(level, brain, enemy, now);
            return;
        }
        heldSince = -1L;
        play(level, brain, now);
    }

    private boolean isFree() {
        // While it draws breath, shoots or flies, its eyes belong to the Brain
        return mob.getPose() == Pose.STANDING || mob.getPose() == Pose.SLIDING;
    }

    /** First to where it is about to go, then back to the other, and always a little ahead of them. */
    private void watch(Brain<Breeze> brain, LivingEntity enemy, long now) {
        if (!isFree()) {
            return;
        }
        Object next = brain.getMemory(MemoryModuleType.BREEZE_JUMP_TARGET).orElse(null);
        Vec3 where = next != null ? brain.getMemory(MemoryModuleType.BREEZE_JUMP_TARGET).orElseThrow().getCenter() : null;
        if (next == null) {
            var walk = brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            next = walk;
            where = walk != null ? walk.getTarget().currentPosition() : null;
        }
        if (next != null && next != aim) {
            aimAt = where;
            aimUntil = now + AHEAD;
        }
        aim = next;
        if (now < aimUntil) {
            body.gaze(aimAt.x, aimAt.y + 1.0, aimAt.z, GazeEase.Urgency.CRISIS);
            return;
        }
        if (now - watchedAt >= STRIDE) {
            boolean followed = now - watchedAt <= 2L * STRIDE;
            wayX = followed ? (enemy.getX() - watchedX) / (now - watchedAt) : 0.0;
            wayZ = followed ? (enemy.getZ() - watchedZ) / (now - watchedAt) : 0.0;
            watchedX = enemy.getX();
            watchedZ = enemy.getZ();
            watchedAt = now;
        }
        body.gaze(enemy.getX() + wayX * GazeEase.LEAD, enemy.getEyeY(), enemy.getZ() + wayZ * GazeEase.LEAD, GazeEase.Urgency.CRISIS);
    }

    /** A few light steps around them while the Brain makes up its mind. */
    private void circle(ServerLevel level, Brain<Breeze> brain, LivingEntity about, long now) {
        boolean idle = mob.getPose() == Pose.STANDING && mob.onGround() && !mob.isInWater()
                && !brain.hasMemoryValue(MemoryModuleType.WALK_TARGET) && !brain.hasMemoryValue(MemoryModuleType.BREEZE_JUMP_TARGET);
        double d = distanceTo(about);
        if (!idle || d < NEAREST || d > FARTHEST) {
            driftUntil = 0L;
            return;
        }
        if (now < driftUntil) {
            mob.setDeltaMovement(mob.getDeltaMovement().add(driftX * DRIFT_STEP, 0.0, driftZ * DRIFT_STEP));
            return;
        }
        if (now < nextDriftAt) {
            return;
        }
        nextDriftAt = now + DRIFT_PAUSE + mob.getRandom().nextInt(16);
        double bearing = bearingFrom(about);
        driftX = -Math.sin(bearing) * side;
        driftZ = Math.cos(bearing) * side;
        if (Double.isNaN(SafeGround.stepTo(level, mob, mob.getX() + driftX * DRIFT_LENGTH, mob.getZ() + driftZ * DRIFT_LENGTH))) {
            side = -side;
            return;
        }
        driftUntil = now + DRIFT;
    }

    /** After nobody: someone at a middling distance is worth a look, and a turn around them. */
    private void play(ServerLevel level, Brain<Breeze> brain, long now) {
        if (now >= playsAgainAt && noticed != null && noticed.isAlive()) {
            curiosity = noticed;
            playsUntil = now + PLAYS;
            playsAgainAt = playsUntil + PLAY_PAUSE + mob.getRandom().nextInt((int) PLAY_PAUSE);
            side = -side;
        }
        if (curiosity == null || now >= playsUntil || !curiosity.isAlive() || distanceTo(curiosity) > SIGHT) {
            curiosity = null;
            return;
        }
        if (isFree()) {
            body.gaze(curiosity.getX(), curiosity.getEyeY(), curiosity.getZ(), GazeEase.Urgency.CALL);
            circle(level, brain, curiosity, now);
        }
    }

    /** A friend in the way: holds its breath for a moment, by the very memory with which the Brain itself waits. */
    private void minds(Brain<Breeze> brain, LivingEntity enemy, long now) {
        boolean about = brain.hasMemoryValue(MemoryModuleType.BREEZE_SHOOT) && mob.getPose() == Pose.STANDING
                && !brain.hasMemoryValue(MemoryModuleType.BREEZE_SHOOT_CHARGING);
        if (!about || now < freeUntil || !hasFriendInLane(enemy)) {
            heldSince = -1L;
            return;
        }
        if (heldSince < 0L) {
            heldSince = now;
        }
        if (now - heldSince < HOLDS_FOR) {
            brain.setMemoryWithExpiry(MemoryModuleType.BREEZE_SHOOT_COOLDOWN, Unit.INSTANCE, HOLD_STEP);
        } else {
            brain.eraseMemory(MemoryModuleType.BREEZE_SHOOT); // then it would rather jump somewhere else
            freeUntil = now + THEN_NOT_FOR;
            heldSince = -1L;
        }
    }

    private boolean hasFriendInLane(LivingEntity enemy) {
        for (int i = 0; i < friendCount; i++) {
            LivingEntity friend = friends[i];
            if (friend != enemy && friend.isAlive() && FireLane.isBlockedBy(mob.getX(), mob.getY(0.5), mob.getZ(),
                    enemy.getX(), enemy.getY(0.3), enemy.getZ(), friend.getX(), friend.getY(), friend.getY() + friend.getBbHeight(), friend.getZ())) {
                return true;
            }
        }
        return false;
    }

    /** Whether it holds its breath for a friend, for tests and tools. */
    public boolean isHolding() {
        return heldSince >= 0L;
    }
}
