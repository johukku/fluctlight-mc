package com.fluctlight.mc.ai.body;

import com.fluctlight.mc.ai.FluctlightOverrideGoal;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.MindDecision;
import com.fluctlight.mc.core.mind.MindGaze;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.ProgressTracker;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * The only place where Fluctlight writes to a mob's navigation, head, pose and attacks. Brain-driven species
 * get the same commands as WALK_TARGET / LOOK_TARGET memories, so their Brain stays the one executor.
 *
 * A path is computed only when the destination really changed or the last path ended short of it, and only
 * with a token of the shared 2/tick budget. Meanwhile the running path simply goes on.
 */
public final class BodyController {
    private static final double REPATH_DISTANCE_SQ = 1.5 * 1.5;
    private static final double PATH_END_SLACK = 1.5;
    private static final long STRIKE_COOLDOWN = 20L;
    private static final long STRIKE_RECHECK = 4L;

    private final Mob mob;
    private final ProgressTracker progress = new ProgressTracker();
    private Boolean brainDriven;

    private boolean hasGoal;
    private double goalX;
    private double goalY;
    private double goalZ;
    private boolean pathReaches;
    private BlockPos issuedTarget;
    private long nextRepathAt;
    private long nextStrikeAt;

    private boolean posed;
    private boolean wading;
    private float dryWaterMalus;

    private int roamSerial = -1;
    private Vec3 roamPoint;

    private long nextGlanceAt;
    private long glanceUntil;
    private double glanceX;
    private double glanceZ;

    BodyController(Mob mob) {
        this.mob = mob;
    }

    public static BodyController of(Mob mob) {
        return Cortex.of(mob).body();
    }

    public boolean isBrainDriven() {
        if (brainDriven == null) {
            brainDriven = BodyTraits.isBrainDriven(mob);
        }
        return brainDriven;
    }

    // ---- Head -----------------------------------------------------------------------------------------

    public void lookAt(Entity target, float yawSpeed, float pitchSpeed) {
        lookAt(target.getX(), target.getEyeY(), target.getZ(), yawSpeed, pitchSpeed);
    }

    public void lookAt(double x, double y, double z, float yawSpeed, float pitchSpeed) {
        if (isBrainDriven()) {
            mob.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(new Vec3(x, y, z)));
        } else {
            mob.getLookControl().setLookAt(x, y, z, yawSpeed, pitchSpeed);
        }
    }

    // ---- Legs -----------------------------------------------------------------------------------------

    public MindActionResult walkTo(Entity target, double speed, double arrive, PathLane lane, long now) {
        return walkTo(target.getX(), target.getY(), target.getZ(), speed, arrive, lane, now);
    }

    /**
     * Keeps walking toward a point; call it every tick while the intent lasts.
     *
     * @return BLOCKED only if there is no way or no progress; waiting for the budget is BUDGET_WAIT
     */
    public MindActionResult walkTo(double x, double y, double z, double speed, double arrive, PathLane lane, long now) {
        double distance = Math.sqrt(mob.distanceToSqr(x, y, z));
        if (distance <= arrive) {
            halt();
            return MindActionResult.SUCCEEDED;
        }
        if (isBrainDriven()) {
            return walkByBrain(x, y, z, speed, arrive, lane, now);
        }
        PathNavigation nav = mob.getNavigation();
        boolean moved = !hasGoal || distanceSq(goalX, goalY, goalZ, x, y, z) > REPATH_DISTANCE_SQ;
        boolean walking = ownsPath() && !nav.isDone();
        if (walking) {
            nav.setSpeedModifier(speed);
            if (!moved) {
                if (progress.stalled(mob.getX(), mob.getY(), mob.getZ(), now)) {
                    halt();
                    return MindActionResult.BLOCKED;
                }
                return MindActionResult.RUNNING;
            }
        } else if (!moved) {
            if (pathReaches && distance <= arrive + PATH_END_SLACK) {
                return MindActionResult.SUCCEEDED;
            }
            if (!progress.gained(distance)) {
                halt();
                return MindActionResult.BLOCKED;
            }
        }
        // In mid-air no path can be computed: that is not an obstacle
        if (now < nextRepathAt || !(mob.onGround() || mob.isInLiquid())) {
            return MindActionResult.RUNNING;
        }
        if (!ServerTickBudgets.tryConsumePathfind(mob, lane)) {
            return MindActionResult.BUDGET_WAIT;
        }
        nextRepathAt = now + lane.repathTicks();
        wade(lane != PathLane.AMBIENT);
        boolean found = nav.moveTo(x, y, z, speed);
        hasGoal = true;
        goalX = x;
        goalY = y;
        goalZ = z;
        issuedTarget = nav.getTargetPos();
        Path path = nav.getPath();
        pathReaches = found && path != null && path.canReach();
        progress.issued(mob.getX(), mob.getY(), mob.getZ(), distance, now);
        if (!found) {
            halt();
            return MindActionResult.BLOCKED;
        }
        return MindActionResult.RUNNING;
    }

    private MindActionResult walkByBrain(double x, double y, double z, double speed, double arrive, PathLane lane, long now) {
        Brain<?> brain = mob.getBrain();
        boolean moved = !hasGoal || distanceSq(goalX, goalY, goalZ, x, y, z) > REPATH_DISTANCE_SQ;
        if (!moved) {
            Long unreachableSince = brain.hasMemoryValue(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE)
                    ? brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(null) : null;
            if (unreachableSince != null && now - unreachableSince > 60L) {
                hasGoal = false;
                return MindActionResult.BLOCKED;
            }
            if (brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
                return MindActionResult.RUNNING;
            }
        }
        if (now < nextRepathAt) {
            return MindActionResult.RUNNING;
        }
        // The Brain will compute a path for this target: it counts against our budget all the same
        if (!ServerTickBudgets.tryConsumePathfind(mob, lane)) {
            return MindActionResult.BUDGET_WAIT;
        }
        nextRepathAt = now + 20L;
        hasGoal = true;
        goalX = x;
        goalY = y;
        goalZ = z;
        brain.setMemory(MemoryModuleType.WALK_TARGET,
                new WalkTarget(new Vec3(x, y, z), (float) speed, Math.max(1, Mth.floor(arrive))));
        return MindActionResult.RUNNING;
    }

    /** Stands still. Only for a body that is currently ours. */
    public void halt() {
        if (isBrainDriven()) {
            if (hasGoal) {
                mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            }
        } else {
            mob.getNavigation().stop();
        }
        hasGoal = false;
        issuedTarget = null;
    }

    /** A single small step or start, on the ground only. */
    public void nudge(double dx, double dy, double dz) {
        if (mob.onGround() && !mob.isPassenger() && !mob.isLeashed()
                && !(mob instanceof TamableAnimal pet && pet.isInSittingPose())) {
            mob.setDeltaMovement(mob.getDeltaMovement().add(dx, dy, dz));
            mob.hurtMarked = true;
        }
    }

    /** Lying down as a gesture. Only ever ends a pose it began, and never touches a pet that sits by order. */
    public void lieDown(boolean down) {
        if (!(mob instanceof TamableAnimal pet) || pet.isOrderedToSit()) {
            posed = false;
            return;
        }
        if (down) {
            if (!pet.isInSittingPose()) {
                pet.setInSittingPose(true);
            }
            posed = true;
        } else if (posed) {
            pet.setInSittingPose(false);
            posed = false;
        }
    }

    /**
     * Hands the body back: ends only what this controller started, never a path vanilla has just begun.
     */
    public void release() {
        if (hasGoal) {
            if (isBrainDriven()) {
                hasGoal = false;
            } else if (ownsPath()) {
                halt();
            } else {
                hasGoal = false;
                issuedTarget = null;
            }
        }
        wade(false);
        lieDown(false);
    }

    private boolean ownsPath() {
        return hasGoal && issuedTarget != null && issuedTarget.equals(mob.getNavigation().getTargetPos());
    }

    /** Like vanilla FollowOwnerGoal: a pet on its way to someone does not shy away from water. */
    private void wade(boolean on) {
        if (on == wading) {
            return;
        }
        if (on) {
            dryWaterMalus = mob.getPathfindingMalus(PathType.WATER);
            mob.setPathfindingMalus(PathType.WATER, 0.0f);
        } else {
            mob.setPathfindingMalus(PathType.WATER, dryWaterMalus);
        }
        wading = on;
    }

    // ---- Teeth ----------------------------------------------------------------------------------------

    /**
     * Attacks if the target is within real melee reach and in sight. Safe to call every tick.
     *
     * @return true if the target was hurt
     */
    public boolean strike(LivingEntity target, long now) {
        if (now < nextStrikeAt || !mob.isWithinMeleeAttackRange(target)) {
            return false;
        }
        if (ServerTickBudgets.hasLineOfSightBudgeted(mob, target, true) != Sight.VISIBLE) {
            nextStrikeAt = now + STRIKE_RECHECK;
            return false;
        }
        nextStrikeAt = now + STRIKE_COOLDOWN;
        return FluctlightOverrideGoal.safeAttack(mob, target);
    }

    // ---- Carrying out a decision ----------------------------------------------------------------------

    /**
     * @param settled the walk of this very decision already ended: only posture and gaze remain
     */
    MindActionResult perform(ServerLevel level, MindDecision d, MindPercept in, BodyTraits traits, boolean settled, long now) {
        lieDown(d.lieDown && !d.hasDestination && !d.roam);
        look(level, d, in, now);
        if (settled) {
            return MindActionResult.RUNNING;
        }
        if (d.roam) {
            return roam(d, traits, now);
        }
        if (!d.hasDestination) {
            if (hasGoal || !isBrainDriven()) {
                halt();
            }
            return MindActionResult.RUNNING;
        }
        double speed = d.pace * (isBrainDriven() ? brainWalkSpeed() : traits.walkSpeed());
        MindActionResult result = walkTo(d.x, d.y, d.z, speed, d.arrive, d.lane, now);
        if (d.engage && resolve(level, in.threat) instanceof LivingEntity foe && foe.isAlive()) {
            if (strike(foe, now)) {
                Cortex.of(mob).state().helpedCount++;
            }
            return mob.isWithinMeleeAttackRange(foe) ? MindActionResult.RUNNING : result;
        }
        return result;
    }

    /** Villagers walk at 0.5 by themselves, other Brain species at about 1. */
    private double brainWalkSpeed() {
        return mob instanceof AbstractVillager ? 0.6 : 1.0;
    }

    private MindActionResult roam(MindDecision d, BodyTraits traits, long now) {
        if (d.serial != roamSerial) {
            roamSerial = d.serial;
            roamPoint = pickRoamPoint(new Vec3(d.x, d.y, d.z), d.roamRadius);
        }
        if (roamPoint == null) {
            return MindActionResult.SUCCEEDED;
        }
        return walkTo(roamPoint.x, roamPoint.y, roamPoint.z, traits.strollSpeed, d.arrive, PathLane.AMBIENT, now);
    }

    private Vec3 pickRoamPoint(Vec3 center, double radius) {
        if (!(mob instanceof PathfinderMob walker)) {
            return null;
        }
        if (mob.isInWaterOrBubble()) {
            Vec3 shore = LandRandomPos.getPos(walker, 15, 7);
            return shore != null ? shore : DefaultRandomPos.getPos(walker, 10, 7);
        }
        if (mob.position().distanceToSqr(center) > radius * radius) {
            return LandRandomPos.getPosTowards(walker, 10, 7, center);
        }
        for (int i = 0; i < 3; i++) {
            Vec3 p = LandRandomPos.getPos(walker, Math.max(3, Mth.floor(Math.min(10.0, radius))), 7);
            if (p != null && p.distanceToSqr(center) <= radius * radius) {
                return p;
            }
        }
        return null;
    }

    private void look(ServerLevel level, MindDecision d, MindPercept in, long now) {
        switch (d.gaze) {
            case PARTNER -> lookToward(level, in.partner, now);
            case FOCUS -> lookToward(level, in.focus(), now);
            case THREAT -> lookToward(level, in.threat, now);
            case PERSON -> lookToward(level, in.person, now);
            case AVERT -> {
                Vec3 away = awayFrom(in.partner.x, in.partner.z);
                lookAt(mob.getX() - away.z * 4.0, mob.getEyeY() - 0.2, mob.getZ() + away.x * 4.0, 20.0f, 20.0f);
            }
            case LOWERED -> {
                Vec3 away = awayFrom(in.person.x, in.person.z);
                lookAt(mob.getX() + away.x * 2.5, mob.getY() - 0.4, mob.getZ() + away.z * 2.5, 35.0f, 35.0f);
            }
            case SCAN -> scan(in, d, now);
            case DESTINATION -> {
                if (d.roam ? roamPoint != null && hasGoal : d.hasDestination) {
                    double tx = d.roam ? roamPoint.x : d.x;
                    double ty = d.roam ? roamPoint.y : d.y;
                    double tz = d.roam ? roamPoint.z : d.z;
                    lookAt(tx, ty + mob.getEyeHeight(), tz, 20.0f, 20.0f);
                }
            }
            case FREE -> glance(now);
        }
    }

    /** Follows someone in sight; toward someone out of sight, looks at the last known place. */
    private void lookToward(ServerLevel level, Sighting s, long now) {
        if (!s.known()) {
            glance(now);
            return;
        }
        Entity e = s.visible() ? resolve(level, s) : null;
        if (e != null) {
            lookAt(e, 25.0f, 25.0f);
        } else {
            lookAt(s.x, s.y + mob.getEyeHeight(), s.z, 20.0f, 20.0f);
        }
    }

    private void scan(MindPercept in, MindDecision d, long now) {
        Vec3 away = awayFrom(in.partner.known() ? in.partner.x : d.x, in.partner.known() ? in.partner.z : d.z);
        double angle = Math.toRadians(((now / 12L) & 1L) == 0L ? 65.0 : -65.0);
        double fx = -away.x * Math.cos(angle) + away.z * Math.sin(angle);
        double fz = -away.x * Math.sin(angle) - away.z * Math.cos(angle);
        lookAt(mob.getX() + fx * 5.0, mob.getEyeY(), mob.getZ() + fz * 5.0, 25.0f, 20.0f);
    }

    private void glance(long now) {
        if (isBrainDriven()) {
            return; // the Brain has idle glances of its own
        }
        if (now >= nextGlanceAt) {
            double a = Math.PI * 2.0 * mob.getRandom().nextDouble();
            glanceX = Math.cos(a);
            glanceZ = Math.sin(a);
            glanceUntil = now + 20L + mob.getRandom().nextInt(20);
            nextGlanceAt = glanceUntil + 40L + mob.getRandom().nextInt(80);
        }
        if (now < glanceUntil) {
            lookAt(mob.getX() + glanceX, mob.getEyeY(), mob.getZ() + glanceZ, 10.0f, mob.getMaxHeadXRot());
        }
    }

    Vec3 awayFrom(double x, double z) {
        Vec3 d = new Vec3(mob.getX() - x, 0.0, mob.getZ() - z);
        return d.lengthSqr() > 1e-4 ? d.normalize() : new Vec3(1.0, 0.0, 0.0);
    }

    static Entity resolve(ServerLevel level, Sighting s) {
        return s.most == 0L && s.least == 0L ? null : level.getEntity(new UUID(s.most, s.least));
    }

    private static double distanceSq(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = ax - bx;
        double dy = ay - by;
        double dz = az - bz;
        return dx * dx + dy * dy + dz * dz;
    }
}
