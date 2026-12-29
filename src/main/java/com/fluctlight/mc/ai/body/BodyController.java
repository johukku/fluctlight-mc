package com.fluctlight.mc.ai.body;

import com.fluctlight.mc.ai.FluctlightOverrideGoal;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.MindDecision;
import com.fluctlight.mc.core.mind.MindGaze;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.ProgressTracker;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.mixin.WallClimberNavigationAccessor;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.schedule.Activity;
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
 *
 * Paths, memories and attack targets are remembered by reference. Whatever is not the very object issued here
 * was put there by vanilla or another mod and is never cleared.
 */
public final class BodyController {
    private static final double REPATH_DISTANCE_SQ = 1.5 * 1.5;
    private static final double PATH_END_SLACK = 1.5;
    /** The vanilla sink computes a new path once a walk target moved by more than 2 blocks. */
    private static final double BRAIN_REPATH_DISTANCE_SQ = 2.25 * 2.25;
    private static final long BRAIN_REPATH_TICKS = 20L;
    private static final long STRIKE_COOLDOWN = 20L;
    private static final long STRIKE_RECHECK = 4L;
    /** While invulnerableTime is higher, vanilla ignores any blow that is not stronger than the last one. */
    private static final int INVULNERABLE_ABOVE = 10;

    private final Mob mob;
    private final ProgressTracker progress = new ProgressTracker();
    private final CombatActuator combat;
    private Boolean brainDriven;

    private boolean hasGoal;
    private double goalX;
    private double goalY;
    private double goalZ;
    private boolean pathReaches;
    private Path ownPath;
    private BlockPos ownPathTarget;
    private BlockPos ownCrawlTarget;
    private WalkTarget ownWalkTarget;
    private PositionTracker ownLookTarget;
    private UUID ownAttackTarget;
    private long nextRepathAt;
    private long nextStrikeAt;
    /** The fuse of this creeper burns because of Fluctlight. */
    private boolean fuseLit;

    private boolean posed;
    private boolean reared;
    private long nextGrowlAt;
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
        this.combat = new CombatActuator(mob, this);
    }

    public static BodyController of(Mob mob) {
        return Cortex.of(mob).body();
    }

    /** How this body fights. */
    public CombatActuator combat() {
        return combat;
    }

    /** Whose feet are on the ground: a rider walks with those of its mount. */
    Mob legs() {
        return mob.getControlledVehicle() instanceof Mob mount ? mount : mob;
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
            ownLookTarget = new BlockPosTracker(new Vec3(x, y, z));
            mob.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, ownLookTarget);
        } else {
            mob.getLookControl().setLookAt(x, y, z, yawSpeed, pitchSpeed);
        }
    }

    /** Looks to where someone in sight should be, or else to where they were last perceived. */
    public void lookAt(Sighting who, float yawSpeed, float pitchSpeed, long now) {
        if (who.known()) {
            lookAt(who.expectedX(now), who.y + eyeHeight(who), who.expectedZ(now), yawSpeed, pitchSpeed);
        }
    }

    private double eyeHeight(Sighting who) {
        Entity e = mob.level() instanceof ServerLevel level ? resolve(level, who) : null;
        return e != null ? e.getEyeHeight() : mob.getEyeHeight();
    }

    // ---- Legs -----------------------------------------------------------------------------------------

    public MindActionResult walkTo(Entity target, double speed, double arrive, PathLane lane, long now) {
        return walkTo(target.getX(), target.getY(), target.getZ(), speed, arrive, lane, now);
    }

    public MindActionResult walkTo(Sighting who, double speed, double arrive, PathLane lane, long now) {
        return walkTo(who.expectedX(now), who.y, who.expectedZ(now), speed, arrive, lane, now);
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
        boolean walking = ownsPath() && !nav.isDone();
        if (!walking && !nav.isDone()) {
            hasGoal = false; // someone else walks this body since: nothing to conclude about our own way
        }
        boolean moved = !hasGoal || distanceSq(goalX, goalY, goalZ, x, y, z) > REPATH_DISTANCE_SQ;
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
        Mob legs = legs();
        if (now < nextRepathAt || !(legs.onGround() || legs.isInLiquid())) {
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
        ownPath = nav.getPath();
        ownPathTarget = nav.getTargetPos();
        ownCrawlTarget = nav instanceof WallClimberNavigation
                ? ((WallClimberNavigationAccessor) nav).fluctlight$pathToPosition() : null;
        pathReaches = found && ownPath != null && ownPath.canReach();
        progress.issued(mob.getX(), mob.getY(), mob.getZ(), distance, now);
        if (!found) {
            halt();
            return MindActionResult.BLOCKED;
        }
        return MindActionResult.RUNNING;
    }

    private MindActionResult walkByBrain(double x, double y, double z, double speed, double arrive, PathLane lane, long now) {
        if (mob instanceof Camel camel && camel.refuseToMove()) {
            if (lane != PathLane.AMBIENT && camel.isCamelSitting()) {
                camel.standUp();
            }
            return MindActionResult.RUNNING; // getting up takes its time; for a whim it stays down
        }
        Brain<?> brain = mob.getBrain();
        WalkTarget current = brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
        boolean ours = current != null && current == ownWalkTarget;
        if (current != null && !ours && (lane == PathLane.AMBIENT || isBedtime(brain))) {
            return MindActionResult.RUNNING; // the Brain is on its way somewhere: a whim can wait
        }
        boolean moved = !hasGoal || distanceSq(goalX, goalY, goalZ, x, y, z) > BRAIN_REPATH_DISTANCE_SQ;
        double distance = Math.sqrt(mob.distanceToSqr(x, y, z));
        if (!moved) {
            Long unreachableSince = brain.hasMemoryValue(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE)
                    ? brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(null) : null;
            if (unreachableSince != null && now - unreachableSince > 60L) {
                halt();
                return MindActionResult.BLOCKED;
            }
            if (ours) {
                return MindActionResult.RUNNING;
            }
            if (current == null) {
                // The Brain finished or gave up this walk. Issuing it again would only cost the same path twice
                if (distance <= arrive + PATH_END_SLACK) {
                    return MindActionResult.SUCCEEDED;
                }
                if (!progress.gained(distance)) {
                    halt();
                    return MindActionResult.BLOCKED;
                }
            }
        }
        if (now < nextRepathAt) {
            return MindActionResult.RUNNING;
        }
        // The Brain will compute a path for this target: it counts against our budget all the same
        if (!ServerTickBudgets.tryConsumePathfind(mob, lane)) {
            return MindActionResult.BUDGET_WAIT;
        }
        nextRepathAt = now + BRAIN_REPATH_TICKS;
        hasGoal = true;
        goalX = x;
        goalY = y;
        goalZ = z;
        progress.issued(mob.getX(), mob.getY(), mob.getZ(), distance, now);
        ownWalkTarget = new WalkTarget(new Vec3(x, y, z), (float) speed, Math.max(1, Mth.floor(arrive)));
        brain.setMemory(MemoryModuleType.WALK_TARGET, ownWalkTarget);
        return MindActionResult.RUNNING;
    }

    private static boolean isBedtime(Brain<?> brain) {
        return brain.isActive(Activity.REST);
    }

    /** Ends the walk begun here, if it is still going on. A way someone else took is left alone. */
    public void halt() {
        if (isBrainDriven()) {
            Brain<?> brain = mob.getBrain();
            if (ownWalkTarget != null && brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null) == ownWalkTarget) {
                brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            }
            ownWalkTarget = null;
        } else if (ownsPath()) {
            mob.getNavigation().stop();
        }
        if (ownCrawlTarget != null && mob.getNavigation() instanceof WallClimberNavigation climber
                && ((WallClimberNavigationAccessor) climber).fluctlight$pathToPosition() == ownCrawlTarget) {
            ((WallClimberNavigationAccessor) climber).fluctlight$setPathToPosition(null);
        }
        ownCrawlTarget = null;
        hasGoal = false;
        ownPath = null;
        ownPathTarget = null;
    }

    /** A single small step or start, on the ground only. */
    public void nudge(double dx, double dy, double dz) {
        if (mob.onGround() && !mob.isPassenger() && !mob.isLeashed()
                && !(mob instanceof TamableAnimal pet && (pet.isOrderedToSit() || pet.isInSittingPose()))) {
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

    /** A bear on its hind legs, growling: the last warning. Only ever ends a pose it began. */
    private void rearUp(boolean up, long now) {
        if (!(mob instanceof PolarBear bear) || (!up && !reared)) {
            return;
        }
        bear.setStanding(up);
        reared = up;
        if (up && now >= nextGrowlAt) {
            nextGrowlAt = now + 40L;
            bear.playSound(SoundEvents.POLAR_BEAR_WARNING, 1.0f, bear.getVoicePitch());
        }
    }

    /** Lets vanilla use the body for a moment, a spell for example. The target stays: without one it would break off. */
    public void lend() {
        halt();
        combat.rest();
    }

    /**
     * Hands the body back: ends and clears only what this controller began.
     */
    public void release() {
        halt();
        combat.standDown();
        if (fuseLit) {
            swell(false);
        }
        if (ownLookTarget != null) {
            Brain<?> brain = mob.getBrain();
            if (brain.getMemory(MemoryModuleType.LOOK_TARGET).orElse(null) == ownLookTarget) {
                brain.eraseMemory(MemoryModuleType.LOOK_TARGET);
            }
            ownLookTarget = null;
        }
        disengage();
        wade(false);
        lieDown(false);
        rearUp(false, 0L);
    }

    /**
     * By reference: another path to the very same block is another path. When the ground changes, the navigation
     * recomputes our path into a new object, but keeps our target object.
     */
    private boolean ownsPath() {
        Path path = mob.getNavigation().getPath();
        if (path == null || ownPath == null) {
            return false;
        }
        if (path != ownPath) {
            if (ownPathTarget == null || mob.getNavigation().getTargetPos() != ownPathTarget) {
                return false;
            }
            ownPath = path;
        }
        return true;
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

    /** Makes someone the vanilla attack target. The only place where Fluctlight sets one. */
    public void engage(LivingEntity victim) {
        if (attackTarget() == victim) {
            return; // already so, perhaps by vanilla's own choice: then it is not ours to take back
        }
        if (usesAttackMemory()) {
            mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, victim);
        } else {
            mob.setTarget(victim);
        }
        ownAttackTarget = attackTarget() == victim ? victim.getUUID() : null;
    }

    /** Takes back a target set by {@link #engage}, unless it attacked this animal: then it is self-defence. */
    public void disengage() {
        if (ownAttackTarget == null) {
            return;
        }
        LivingEntity current = attackTarget();
        if (current != null && current.getUUID().equals(ownAttackTarget) && current != mob.getLastHurtByMob()) {
            clearAttackTarget();
        }
        ownAttackTarget = null;
    }

    /** Stops attacking this one, whoever chose it as a target. Any other target stays. */
    public void spare(LivingEntity who) {
        if (who != null && attackTarget() == who) {
            clearAttackTarget();
            ownAttackTarget = null;
        }
    }

    private LivingEntity attackTarget() {
        return usesAttackMemory()
                ? mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) : mob.getTarget();
    }

    private void clearAttackTarget() {
        if (usesAttackMemory()) {
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        } else {
            mob.setTarget(null);
        }
    }

    /** Whether the species' own Brain attacks. */
    public boolean usesAttackMemory() {
        return isBrainDriven() && mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED);
    }

    /**
     * Attacks if the target is within real melee reach and in sight. Safe to call every tick.
     *
     * @return true only if the target really lost health: a blocked, absorbed-by-armor or pretended blow (a
     *         creeper's) helps and harms nobody
     */
    public boolean strike(LivingEntity target, long now) {
        // Right after someone else's blow this one would do nothing: two attackers in step would waste every second
        if (target.invulnerableTime > INVULNERABLE_ABOVE || !takesSwing(target, now)) {
            return false;
        }
        float before = target.getHealth() + target.getAbsorptionAmount();
        FluctlightOverrideGoal.safeAttack(mob, target);
        return target.getHealth() + target.getAbsorptionAmount() < before - 1e-3f;
    }

    /** Pushes someone away without hurting them, by the same rules of reach, sight and pause as a blow. */
    public boolean shove(LivingEntity target, Vec3 direction, double strength, double lift, long now) {
        if (!takesSwing(target, now)) {
            return false;
        }
        target.push(direction.x * strength, lift, direction.z * strength);
        target.hurtMarked = true;
        return true;
    }

    /**
     * Walks up to someone until they are within reach. The way of a wide body ends up to 1.5 blocks short of its goal,
     * which is out of reach of a foe that holds still: the rest is a straight step.
     */
    MindActionResult closeIn(LivingEntity foe, Vec3 at, double speed, PathLane lane, long now) {
        MindActionResult way = walkTo(at.x, at.y, at.z, speed, 1.0, lane, now);
        if (way == MindActionResult.SUCCEEDED && !mob.isWithinMeleeAttackRange(foe)) {
            legs().getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
        }
        return way;
    }

    private boolean takesSwing(LivingEntity target, long now) {
        if (now < nextStrikeAt || !mob.isWithinMeleeAttackRange(target)) {
            return false;
        }
        if (ServerTickBudgets.hasLineOfSightBudgeted(mob, target, true) != Sight.VISIBLE) {
            nextStrikeAt = now + STRIKE_RECHECK;
            return false;
        }
        nextStrikeAt = now + STRIKE_COOLDOWN;
        return true;
    }

    // ---- A creeper's fuse -----------------------------------------------------------------------------

    /** Lights or puts out a creeper's fuse. What Fluctlight lit stays marked until it has burned back down. */
    public void swell(boolean on) {
        if (mob instanceof Creeper creeper) {
            creeper.setSwellDir(on ? 1 : -1);
            fuseLit |= on;
            settleFuse();
        }
    }

    /** Whether an explosion right now would be the doing of Fluctlight rather than of vanilla or a player. */
    public boolean litFuse() {
        return fuseLit && mob instanceof Creeper creeper && !creeper.isIgnited();
    }

    void settleFuse() {
        if (fuseLit && mob instanceof Creeper creeper && creeper.getSwellDir() <= 0 && creeper.getSwelling(1.0f) <= 0.0f) {
            fuseLit = false;
        }
    }

    // ---- Carrying out a decision ----------------------------------------------------------------------

    /**
     * @param settled the walk of this very decision already ended: only posture and gaze remain
     */
    MindActionResult perform(ServerLevel level, MindDecision d, MindPercept in, BodyTraits traits, boolean settled, long now) {
        lieDown(d.lieDown && !d.hasDestination && !d.roam);
        rearUp(d.warns, now);
        look(d, in, now);
        if (settled) {
            return MindActionResult.RUNNING;
        }
        if (d.roam) {
            return roam(d, traits, now);
        }
        if (!d.hasDestination) {
            halt();
            return MindActionResult.RUNNING;
        }
        double speed = d.pace * (isBrainDriven() ? brainWalkSpeed() : purposefulSpeed(d, traits));
        if (d.intent == MindIntent.RETREAT && d.reason != MindReason.GRUDGE && !(mob instanceof TamableAnimal)) {
            speed = Math.max(speed, traits.panicSpeed); // a rabbit that strolls away from a wolf is dead
        }
        if (d.engage && level.getEntity(new UUID(d.engageMost, d.engageLeast)) instanceof LivingEntity foe && foe.isAlive()) {
            if (d.gentle) {
                return driveBack(foe, d, speed, now);
            }
            MindActionResult way = combat.attack(foe, new Vec3(d.x, d.y, d.z), speed, d.lane,
                    d.intent == MindIntent.HUNT ? CombatActuator.Purpose.NONE : CombatActuator.Purpose.GUARD, now);
            return mob.isWithinMeleeAttackRange(foe) ? MindActionResult.RUNNING : way;
        }
        return walkTo(d.x, d.y, d.z, speed, d.arrive, d.lane, now);
    }

    /** Some species stroll slowly by nature, but nobody hunts or stands up for a calf at a stroll. */
    private static double purposefulSpeed(MindDecision d, BodyTraits traits) {
        boolean inEarnest = d.intent == MindIntent.HUNT || d.reason == MindReason.STANDING_GROUND;
        return inEarnest ? Math.max(1.0, traits.walkSpeed()) : traits.walkSpeed();
    }

    /** Goes for someone to make them leave, not to hurt them. */
    private MindActionResult driveBack(LivingEntity foe, MindDecision d, double speed, long now) {
        Vec3 away = awayFrom(foe.getX(), foe.getZ()).reverse();
        shove(foe, away, 0.75, 0.25, now);
        MindActionResult way = closeIn(foe, new Vec3(d.x, d.y, d.z), speed, d.lane, now);
        return mob.isWithinMeleeAttackRange(foe) || way == MindActionResult.SUCCEEDED ? MindActionResult.RUNNING : way;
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

    private void look(MindDecision d, MindPercept in, long now) {
        switch (d.gaze) {
            case PARTNER -> lookToward(in.partner, now);
            case FOCUS -> lookToward(in.focus(), now);
            case THREAT -> lookToward(in.threat, now);
            case PERSON -> lookToward(in.person, now);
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
            case POINT -> lookAt(d.lookX, d.lookY, d.lookZ, 25.0f, 25.0f);
            case FREE -> glance(now);
        }
    }

    private void lookToward(Sighting s, long now) {
        if (s.known()) {
            lookAt(s, 25.0f, 25.0f, now);
        } else {
            glance(now);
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
