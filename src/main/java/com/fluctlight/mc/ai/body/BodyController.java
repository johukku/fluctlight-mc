package com.fluctlight.mc.ai.body;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.FluctlightOverrideGoal;
import com.fluctlight.mc.core.mind.GazeEase;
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
import com.fluctlight.mc.core.mind.StrikeRhythm;
import com.fluctlight.mc.core.social.AidPolicy;
import com.fluctlight.mc.mixin.WallClimberNavigationAccessor;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * The only place where Fluctlight writes to a mob's navigation, head, pose and attacks. Brain-driven species
 * get the same commands as WALK_TARGET / LOOK_TARGET memories, so their Brain stays the one executor.
 *
 * A path is computed only when the destination really changed or the last path ended short of it, and only
 * with a token of the shared per-tick budget. Meanwhile the running path simply goes on.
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
    private static final long SHOVE_COOLDOWN = 20L;
    private static final long STRIKE_RECHECK = 4L;
    /** Whoever is not told to strike for longer than this has changed its mind. */
    private static final long STRIKE_PATIENCE = 2L;

    private static final double SIDLE_ARRIVE = 0.4;
    private static final long SIDLE_RECHECK = 4L;
    private static final int LOOK_AHEAD = 3;

    private static final float STRAINED = 40.0f;
    private static final long STRAINED_FOR = 6L;
    private static final long TURN_PAUSE = 20L;
    private static final double TURN_STEP = 0.02;

    private static final int CUT_AT_MOST = 3;
    private static final double CUT_SAMPLE = 0.5;
    /** Nodes this near to the straight line are no corner. */
    private static final double CUT_WORTH = 0.3;
    private static final long CUT_CHECK = 8L;
    private static final long CUT_PAUSE = 40L;

    /** The first leaps of a flight are the fastest; after that nobody runs exactly like the next one. */
    private static final long FLIGHT_BURST = 10L;
    private static final long FLIGHT_OVER = 20L;

    private static final ResourceLocation DAZED = ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "dazed");
    private static final AttributeModifier DAZED_STEP =
            new AttributeModifier(DAZED, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final long DISTRACTED = 6L;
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
    private long nextShoveAt;
    private final StrikeRhythm rhythm = new StrikeRhythm();
    private UUID strikesAt;
    private long strikeCalledAt = Long.MIN_VALUE / 2;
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

    private long lookedAt = Long.MIN_VALUE / 2;
    private int scans;
    private long scanUntil;
    private long strainedSince = -1L;
    private long nextTurnAt;

    /** Something heard or seen from the corner of the eye. */
    private double noticeX;
    private double noticeY;
    private double noticeZ;
    private long noticeFrom;
    private long noticeUntil;
    private float noticeCap;

    private WalkTarget holdTarget;
    private long heldAt = Long.MIN_VALUE / 2;

    private boolean sidling;
    private long sidledAt = Long.MIN_VALUE / 2;
    private double sidleX;
    private double sidleY;
    private double sidleZ;
    private long sidleCheckAt;

    private Path cutPath;
    private int cutSeen = -1;
    private int cutFrom = -1;
    private int cutTo;
    private double cutX;
    private double cutZ;
    private long cutCheckAt;
    private long nextCutAt;

    private long fledAt = Long.MIN_VALUE / 2;
    private long flightSince;

    private boolean dazed;
    private long dazedUntil = Long.MIN_VALUE / 2;
    private long dazeableAt = Long.MIN_VALUE / 2;
    private double dazeX;
    private double dazeY;
    private double dazeZ;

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

    /**
     * @param yawSpeed how much the occasion hurries the head. It starts fast and comes to rest softly, see
     *                 {@link GazeEase}
     */
    public void lookAt(double x, double y, double z, float yawSpeed, float pitchSpeed) {
        if (isBrainDriven()) {
            ownLookTarget = new BlockPosTracker(new Vec3(x, y, z));
            mob.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, ownLookTarget);
        }
        lookedAt = mob.level().getGameTime();
        // The Brain's own sink turns by 10 degrees per tick. It has run already: the last word is this one
        turnHead(x, y, z, urgencyOf(yawSpeed).cap, pitchSpeed);
    }

    private static GazeEase.Urgency urgencyOf(float yawSpeed) {
        return yawSpeed >= 30.0f ? GazeEase.Urgency.CRISIS : yawSpeed >= 18.0f ? GazeEase.Urgency.CALL : GazeEase.Urgency.CALM;
    }

    /** The head alone, without telling the Brain. */
    private void turnHead(double x, double y, double z, float cap, float pitch) {
        double dx = x - mob.getX();
        double dz = z - mob.getZ();
        double yaw = Math.toDegrees(Mth.atan2(dz, dx)) - 90.0;
        float speed = GazeEase.turnSpeed(Mth.wrapDegrees(yaw - mob.yHeadRot), cap);
        mob.getLookControl().setLookAt(x, y, z, speed, pitch);
    }

    /** Looks there without a word to the Brain, which has its own opinion of where the eyes belong. */
    public void gaze(double x, double y, double z, GazeEase.Urgency urgency) {
        lookedAt = mob.level().getGameTime();
        turnHead(x, y, z, urgency.cap, 40.0f);
    }

    /** The head goes there for a moment, whatever the mind is busy with: a sound, a movement. Never the feet. */
    void notice(double x, double y, double z, long from, long until, GazeEase.Urgency urgency) {
        noticeX = x;
        noticeY = y;
        noticeZ = z;
        noticeFrom = from;
        noticeUntil = until;
        noticeCap = urgency.cap;
    }

    /** Looks to where someone in sight should be, or else to where they were last perceived. */
    public void lookAt(Sighting who, float yawSpeed, float pitchSpeed, long now) {
        if (who.known()) {
            lookAt(who.leadX(now, GazeEase.LEAD), who.y + eyeHeight(who), who.leadZ(now, GazeEase.LEAD), yawSpeed, pitchSpeed);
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

    /**
     * Stays exactly here, whoever else wants the legs. Call it every tick: a Brain that panics writes a new walk target
     * each time. Someone on the way to bed is not held up.
     */
    public void hold(long now) {
        standStill(now);
    }

    private boolean standStill(long now) {
        if (!isBrainDriven()) {
            halt();
            mob.getNavigation().stop();
            heldAt = now;
            return true;
        }
        Brain<?> brain = mob.getBrain();
        WalkTarget current = brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
        if (current != null && current != ownWalkTarget && isBedtime(brain)) {
            return false;
        }
        mob.getNavigation().stop();
        if (holdTarget == null || holdTarget.getTarget().currentPosition().distanceToSqr(mob.position()) > 0.25) {
            holdTarget = new WalkTarget(mob.position(), 0.5f, 1);
        }
        if (current != holdTarget) {
            brain.setMemory(MemoryModuleType.WALK_TARGET, holdTarget);
        }
        ownWalkTarget = holdTarget;
        hasGoal = false;
        nextRepathAt = Math.min(nextRepathAt, now + 1L); // whoever stops to look runs on without a pause
        heldAt = now;
        return true;
    }

    /**
     * Steps sideways or backwards while facing someone, along a straight line. Call it every tick.
     *
     * @return SUCCEEDED once there, BLOCKED if the ground there is not safe or the legs belong to someone else
     */
    public MindActionResult sidle(double x, double z, Entity facing, double speed, long now) {
        double dx = x - mob.getX();
        double dz = z - mob.getZ();
        double left = Math.sqrt(dx * dx + dz * dz);
        if (left <= SIDLE_ARRIVE) {
            return MindActionResult.SUCCEEDED;
        }
        if (!(mob.level() instanceof ServerLevel level)) {
            return MindActionResult.BLOCKED;
        }
        Mob legs = legs();
        if (now >= sidleCheckAt || distanceSq(sidleX, 0.0, sidleZ, x, 0.0, z) > 0.01) {
            sidleX = x;
            sidleZ = z;
            sidleY = SafeGround.stepTo(level, legs, x, z);
            sidleCheckAt = now + SIDLE_RECHECK;
        }
        if (Double.isNaN(sidleY)) {
            sidleCheckAt = 0L;
            return MindActionResult.BLOCKED;
        }
        if (isBrainDriven()) {
            if (!standStill(now)) {
                return MindActionResult.BLOCKED;
            }
        } else {
            halt();
        }
        // Vanilla turns a strafe off plain ground into a walk straight ahead, right into the enemy
        if (legs != mob || mob.isPassenger() || sidleY - mob.getY() > mob.maxUpStep()
                || mob.getNavigation().getNodeEvaluator().getPathType(mob, mob.blockPosition()) != PathType.WALKABLE) {
            legs.getMoveControl().setWantedPosition(x, sidleY, z, speed);
            return MindActionResult.RUNNING;
        }
        mob.lookAt(facing, 30.0f, 30.0f);
        double pace = Mth.clamp(speed, 0.3, 1.0) * Math.min(1.0, 0.4 + left * 0.6) / left;
        float sin = Mth.sin(mob.getYRot() * Mth.DEG_TO_RAD);
        float cos = Mth.cos(mob.getYRot() * Mth.DEG_TO_RAD);
        mob.getMoveControl().strafe((float) ((dz * cos - dx * sin) * pace), (float) ((dx * cos + dz * sin) * pace));
        sidling = true;
        sidledAt = now;
        return MindActionResult.RUNNING;
    }

    /** A single small step or start, on the ground only. */
    public void nudge(double dx, double dy, double dz) {
        if (mob.onGround() && !mob.isPassenger() && !mob.isLeashed() && !isSitting()) {
            mob.setDeltaMovement(mob.getDeltaMovement().add(dx, dy, dz));
            mob.hurtMarked = true;
        }
    }

    private boolean isSitting() {
        return mob instanceof TamableAnimal pet && (pet.isOrderedToSit() || pet.isInSittingPose());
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

    /** Makes someone the vanilla attack target, for as long as this controller has the body. */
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

    /**
     * Makes someone its target of its own accord, as if it had found them itself: vanilla may take over that fight at
     * any time. Besides {@link #engage} the only place where Fluctlight sets a target.
     */
    public boolean join(LivingEntity victim) {
        mob.setTarget(victim);
        return mob.getTarget() == victim;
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
     * Attacks if the target is within real melee reach and in sight: draws back first, and strikes six ticks later if
     * the target is still there. Must be called every tick; whoever is no longer told to strike breaks off.
     *
     * @return true only if the target really lost health: a blocked, absorbed-by-armor or pretended blow (a
     *         creeper's) helps and harms nobody
     */
    public boolean strike(LivingEntity target, long now) {
        if (!target.getUUID().equals(strikesAt) || now - strikeCalledAt > STRIKE_PATIENCE || combat.isDistracted(now)) {
            rhythm.cancel(now);
            strikesAt = target.getUUID();
        }
        strikeCalledAt = now;
        if (combat.isDistracted(now)) {
            return false;
        }
        switch (rhythm.phase(now)) {
            case READY -> drawBack(target, now);
            case WINDUP -> lookAt(target, 45.0f, 45.0f);
            case STRIKE -> {
                lookAt(target, 45.0f, 45.0f);
                return land(target, now);
            }
            case FOLLOW, REST -> {
            }
        }
        return false;
    }

    private void drawBack(LivingEntity target, long now) {
        // Right after someone else's blow this one would do nothing: two attackers in step would waste every second
        if (target.invulnerableTime - StrikeRhythm.WINDUP - STRIKE_PATIENCE > INVULNERABLE_ABOVE
                || !mob.isWithinMeleeAttackRange(target)) {
            return;
        }
        if (ServerTickBudgets.hasLineOfSightBudgeted(mob, target, true) != Sight.VISIBLE) {
            rhythm.postpone(now + STRIKE_RECHECK);
        } else if (rhythm.begin(now)) {
            lookAt(target, 45.0f, 45.0f);
        }
    }

    /** The moment of the blow. For two more ticks it may wait for a raycast, for reach, or for the target to be vulnerable. */
    private boolean land(LivingEntity target, long now) {
        boolean lastChance = rhythm.phase(now + 1L) != StrikeRhythm.Phase.STRIKE;
        if (target.invulnerableTime > INVULNERABLE_ABOVE) {
            if (lastChance) {
                rhythm.cancel(now);
            }
            return false;
        }
        Sight sight = mob.isWithinMeleeAttackRange(target)
                ? ServerTickBudgets.hasLineOfSightBudgeted(mob, target, true) : Sight.HIDDEN;
        if (sight != Sight.VISIBLE) {
            if (lastChance && sight == Sight.UNKNOWN) {
                rhythm.cancel(now);
            } else if (lastChance) {
                swingArm(); // into thin air
                rhythm.struck(now);
            }
            return false;
        }
        rhythm.struck(now);
        swingArm();
        float before = target.getHealth() + target.getAbsorptionAmount();
        FluctlightOverrideGoal.safeAttack(mob, target);
        return target.getHealth() + target.getAbsorptionAmount() < before - 1e-3f;
    }

    /** These show their attack in another way, from within the attack itself. */
    private void swingArm() {
        if (!(mob instanceof IronGolem || mob instanceof Ravager || mob instanceof Hoglin || mob instanceof Zoglin
                || mob instanceof Warden)) {
            mob.swing(InteractionHand.MAIN_HAND);
        }
    }

    /** Where in its blow this body is. */
    public StrikeRhythm.Phase strikePhase(long now) {
        return rhythm.phase(now);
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
        if (rhythm.phase(now) == StrikeRhythm.Phase.FOLLOW && mob.isWithinMeleeAttackRange(foe)
                && foe.getKnownMovement().horizontalDistanceSqr() < 0.01) {
            speed *= 0.6; // recovers from the blow; but nobody lets a fleeing prey go for that
        }
        // A fleeing animal can cross the last block during wind-up. Follow the visible animal over
        // short, clear ground instead of waiting at its last path node for the next path deadline.
        if (foe instanceof Mob && !isBrainDriven() && !mob.isPassenger() && mob.onGround()
                && mob.distanceToSqr(foe) < 2.5 * 2.5 && foe.getKnownMovement().horizontalDistanceSqr() > 0.0025
                && (ownsPath() || mob.getNavigation().isDone()) && mob.level() instanceof ServerLevel level
                && ServerTickBudgets.tryConsumeFloorChecks(2)
                && ServerTickBudgets.hasLineOfSightBudgeted(mob, foe, false) == Sight.VISIBLE) {
            double y = SafeGround.stepTo(level, mob, foe.getX(), foe.getZ());
            if (!Double.isNaN(y) && Math.abs(y - mob.getY()) < 0.5) {
                halt();
                mob.getMoveControl().setWantedPosition(foe.getX(), y, foe.getZ(), speed);
                return MindActionResult.RUNNING;
            }
        }
        MindActionResult way = walkTo(at.x, at.y, at.z, speed, 1.0, lane, now);
        if (way == MindActionResult.SUCCEEDED && !mob.isWithinMeleeAttackRange(foe)) {
            legs().getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
        }
        return way;
    }

    private boolean takesSwing(LivingEntity target, long now) {
        if (now < nextShoveAt || !mob.isWithinMeleeAttackRange(target)) {
            return false;
        }
        if (ServerTickBudgets.hasLineOfSightBudgeted(mob, target, true) != Sight.VISIBLE) {
            nextShoveAt = now + STRIKE_RECHECK;
            return false;
        }
        nextShoveAt = now + SHOVE_COOLDOWN;
        return true;
    }

    // ---- Distraction ----------------------------------------------------------------------------------

    /**
     * Something harmless hits or passes this body: it looks there, falters for a moment and thinks of nothing else.
     * It goes on walking, and whom it is after does not change. After that it is left alone for a while.
     *
     * @return false if that is still the case, and nothing happens
     */
    public boolean daze(double lookX, double lookY, double lookZ, long now) {
        if (now < dazeableAt || !mob.isAlive()) {
            return false;
        }
        dazeableAt = now + AidPolicy.TARGET_IMMUNITY;
        dazedUntil = now + AidPolicy.DAZE;
        dazed = true;
        dazeX = lookX;
        dazeY = lookY;
        dazeZ = lookZ;
        combat.distract(now + DISTRACTED);
        rhythm.cancel(now);
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.addOrUpdateTransientModifier(DAZED_STEP);
        }
        return true;
    }

    /** Has lost its footing: a blow that was coming does not come, and until then there is no other. */
    public void stagger(long until) {
        combat.distract(until);
        rhythm.cancel(mob.level().getGameTime());
    }

    public boolean isDazed(long now) {
        return dazed && now < dazedUntil;
    }

    /** Also asked for a body whose AI does not run. */
    void comeToSenses(long now) {
        if (!dazed || now < dazedUntil) {
            return;
        }
        dazed = false;
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(DAZED);
        }
    }

    // ---- The end of a tick ----------------------------------------------------------------------------

    /**
     * What is left to do once goals and Brain had their say, right before the body really moves. Runs for every mob,
     * whoever leads it.
     *
     * @param led   this mind decides for the body
     * @param alert it knows of a threat
     */
    void finish(ServerLevel level, boolean led, boolean alert, long now) {
        if (sidling && sidledAt != now) {
            sidling = false;
            mob.setXxa(0.0f); // vanilla would let it drift on
        }
        if (led) {
            if (lookedAt != now && isBrainDriven()) {
                easeBrainGaze(alert);
            }
            roundCorner(level, now);
        }
        if (now >= noticeFrom && now < noticeUntil && !mob.isSleeping()) {
            turnHead(noticeX, noticeY, noticeZ, noticeCap, 30.0f);
        }
        comeToSenses(now);
        if (dazed) {
            turnHead(dazeX, dazeY, dazeZ, GazeEase.Urgency.CRISIS.cap, 40.0f);
        }
        if (lookedAt == now) {
            turnAfterHead(now);
        } else {
            strainedSince = -1L;
        }
    }

    /** The Brain's own glances, but with a neck that starts fast and comes to rest softly. */
    private void easeBrainGaze(boolean alert) {
        Brain<?> brain = mob.getBrain();
        if (!mob.isSleeping() && brain.hasMemoryValue(MemoryModuleType.LOOK_TARGET)) {
            Vec3 at = brain.getMemory(MemoryModuleType.LOOK_TARGET).orElseThrow().currentPosition();
            turnHead(at.x, at.y, at.z, (alert ? GazeEase.Urgency.CALL : GazeEase.Urgency.CALM).cap, mob.getMaxHeadXRot());
        }
    }

    /** Whoever keeps looking over its shoulder turns around: vanilla turns a body only when it moves. */
    private void turnAfterHead(long now) {
        if (Math.abs(Mth.wrapDegrees(mob.yHeadRot - mob.yBodyRot)) <= STRAINED || heldAt == now || sidling
                || !mob.onGround() || mob.isPassenger() || mob.isVehicle() || mob.isLeashed() || isSitting()
                || !mob.getNavigation().isDone()) {
            strainedSince = -1L;
            return;
        }
        if (strainedSince < 0L) {
            strainedSince = now;
        }
        if (now - strainedSince < STRAINED_FOR || now < nextTurnAt) {
            return;
        }
        nextTurnAt = now + TURN_PAUSE;
        mob.setYRot(Mth.approachDegrees(mob.getYRot(), mob.yHeadRot, 30.0f));
        double yaw = Math.toRadians(mob.yHeadRot);
        mob.setDeltaMovement(mob.getDeltaMovement().add(-Math.sin(yaw) * TURN_STEP, 0.0, Math.cos(yaw) * TURN_STEP));
    }

    // ---- Corners --------------------------------------------------------------------------------------

    /**
     * Vanilla walks from the middle of one block to the middle of the next. Where the ground between here and a node
     * further on is just as good, the body goes straight there. Only on ways that were begun here.
     */
    private void roundCorner(ServerLevel level, long now) {
        if (!(mob.getNavigation() instanceof GroundPathNavigation nav) || nav instanceof WallClimberNavigation
                || nav.isDone() || mob.isPassenger() || !walksOwnWay()) {
            cutPath = null;
            cutFrom = -1;
            return;
        }
        Path path = nav.getPath();
        int next = path.getNextNodeIndex();
        if (path != cutPath) {
            cutPath = path;
            cutSeen = -1;
            cutFrom = -1;
        }
        if (cutFrom >= 0 && next == cutTo) {
            watchCut(path, now);
            return;
        }
        cutFrom = -1;
        if (next == cutSeen || now < nextCutAt || !mob.onGround()) {
            return;
        }
        cutSeen = next;
        for (int to = Math.min(next + CUT_AT_MOST, path.getNodeCount() - 1); to > next; to--) {
            if (!isPlain(path, next, to)) {
                continue;
            }
            Vec3 end = path.getEntityPosAtNode(mob, to);
            if (!isCornerBefore(path, next, to, end)) {
                return; // straight ahead already
            }
            double dx = end.x - mob.getX();
            double dz = end.z - mob.getZ();
            int samples = Mth.ceil(Math.sqrt(dx * dx + dz * dz) / CUT_SAMPLE);
            if (!ServerTickBudgets.tryConsumeFloorChecks(samples)) {
                return;
            }
            if (isLevelGround(level, dx, dz, samples)) {
                path.setNextNodeIndex(to);
                cutFrom = next;
                cutTo = to;
                cutSeen = to;
                cutX = mob.getX();
                cutZ = mob.getZ();
                cutCheckAt = now + CUT_CHECK;
                return;
            }
        }
    }

    private boolean walksOwnWay() {
        if (!isBrainDriven()) {
            return ownsPath();
        }
        return ownWalkTarget != null && hasGoal
                && mob.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null) == ownWalkTarget;
    }

    /** Whoever gets stuck on a shortcut goes back to the way that was computed. */
    private void watchCut(Path path, long now) {
        if (now < cutCheckAt) {
            return;
        }
        double dx = mob.getX() - cutX;
        double dz = mob.getZ() - cutZ;
        if (dx * dx + dz * dz < 0.09) {
            path.setNextNodeIndex(cutFrom);
            cutSeen = cutFrom;
            cutFrom = -1;
            nextCutAt = now + CUT_PAUSE;
            return;
        }
        cutX = mob.getX();
        cutZ = mob.getZ();
        cutCheckAt = now + CUT_CHECK;
    }

    /** No door, gate, water, danger or step on this part of the way. */
    private boolean isPlain(Path path, int from, int to) {
        for (int i = from; i <= to; i++) {
            Node node = path.getNode(i);
            if (node.type != PathType.WALKABLE || node.y != mob.getBlockY()) {
                return false;
            }
        }
        return true;
    }

    private boolean isCornerBefore(Path path, int from, int to, Vec3 end) {
        double dx = end.x - mob.getX();
        double dz = end.z - mob.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0) {
            return false;
        }
        for (int i = from; i < to; i++) {
            Vec3 at = path.getEntityPosAtNode(mob, i);
            if (Math.abs((at.x - mob.getX()) * dz - (at.z - mob.getZ()) * dx) / length > CUT_WORTH) {
                return true;
            }
        }
        return false;
    }

    private boolean isLevelGround(ServerLevel level, double dx, double dz, int samples) {
        for (int i = 1; i <= samples; i++) {
            double part = (double) i / samples;
            double floor = SafeGround.floorAt(level, mob, mob, mob.getX() + dx * part, mob.getY(), mob.getZ() + dz * part, 0.1);
            if (Double.isNaN(floor) || Math.abs(floor - mob.getY()) > 0.1) {
                return false;
            }
        }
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
        if (d.holds) {
            hold(now);
            return MindActionResult.RUNNING;
        }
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
            // A rabbit that strolls away from a wolf is dead
            speed = traits.panicSpeed > speed ? traits.panicSpeed * flightPace(now) : speed;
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

    /** At its very best for the first half second, then a hair below: a herd in flight is no formation. */
    private double flightPace(long now) {
        if (now - fledAt > FLIGHT_OVER) {
            flightSince = now;
        }
        fledAt = now;
        return now - flightSince < FLIGHT_BURST ? 1.0
                : 0.96 + 0.04 * ((mob.getUUID().getLeastSignificantBits() >>> 8 & 0xFFL) / 255.0);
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
                    if (looksAroundCorner()) {
                        return;
                    }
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

    /** Someone on the way looks to where the way goes next, not through the wall to where it ends. */
    private boolean looksAroundCorner() {
        PathNavigation nav = mob.getNavigation();
        Path path = nav.getPath();
        if (path == null || nav.isDone()) {
            return false;
        }
        Vec3 at = path.getEntityPosAtNode(mob, Math.min(path.getNextNodeIndex() + LOOK_AHEAD, path.getNodeCount() - 1));
        double dx = at.x - mob.getX();
        double dz = at.z - mob.getZ();
        if (dx * dx + dz * dz < 1.0) {
            return false;
        }
        lookAt(at.x, at.y + mob.getEyeHeight(), at.z, 20.0f, 20.0f);
        return true;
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
        long seed = mob.getUUID().getLeastSignificantBits();
        if (now >= scanUntil) {
            scans++;
            scanUntil = now + GazeEase.scanPause(seed, scans);
        }
        double angle = GazeEase.scanAngle(seed, scans);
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
