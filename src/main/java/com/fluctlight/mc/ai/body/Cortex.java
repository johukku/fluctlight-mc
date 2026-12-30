package com.fluctlight.mc.ai.body;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.FluctlightConfig.CortexMode;
import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.FluctlightOverrideGoal;
import com.fluctlight.mc.ai.MobEmergenceHooks;
import com.fluctlight.mc.ai.VillagerEmergenceHooks;
import com.fluctlight.mc.ai.WolfCompanionDirector;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.CompanionScene;
import com.fluctlight.mc.core.mind.GazeEase;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.MindDecision;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindMemory;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.MindPolicy;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.mind.ReactionDelay;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.core.mind.Startle;
import com.fluctlight.mc.core.mind.WarpRules;
import com.fluctlight.mc.core.social.SoulSurge;
import com.fluctlight.mc.mixin.FollowOwnerGoalAccessor;
import com.fluctlight.mc.mixin.NearestAttackableTargetGoalAccessor;
import com.fluctlight.mc.server.ServerTickBudgets;
import com.fluctlight.mc.society.Ecology;
import com.fluctlight.mc.society.SocialLife;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * One animal's mind in the world: percept, memory and decision, and the question who owns the body now.
 *
 * Goal-driven species are run by {@link FluctlightCortexGoal}, Brain-driven ones right after their own Brain
 * (see {@code MobBrainMixin}), so there is exactly one executor per species.
 */
public final class Cortex {
    private static final double GOVERN_RADIUS = 48.0;
    private static final long CHECK_INTERVAL = 20L;
    /** Without a sign of life for this long the vanilla goals are free again. */
    private static final long HEARTBEAT = 20L;
    private static final long TENDED_WITHIN = 5L;
    private static final long THINK_COMPANION = 10L;
    private static final long THINK_AMBIENT = 20L;
    private static final long THINK_AGAIN = 4L;
    private static final long WARP_CHECK = 20L;
    private static final double HOME_LIMIT_SQ = 64.0 * 64.0;

    private static final int FIRM = -1;

    private static final long CULPRIT_MEMORY = 200L;
    private static final long SUSPECT_INTERVAL = 10L;
    private static final double SUSPECT_RADIUS_SQ = 24.0 * 24.0;

    /** How long eyes rest on something heard, and until the same ears prick up again. */
    private static final long GLANCE = 14L;
    private static final long HEARKEN_PAUSE = 40L;
    private static final long FOOTSTEP_PAUSE = 100L;

    private static final long SPARK_INTERVAL = 16L;
    private static final ResourceLocation SURGE = ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "soul_surge");
    private static final AttributeModifier SURGE_SPEED =
            new AttributeModifier(SURGE, SoulSurge.SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier SURGE_STEADFAST =
            new AttributeModifier(SURGE, SoulSurge.STEADFAST, AttributeModifier.Operation.ADD_VALUE);

    private final Mob mob;
    private final MindPercept percept = new MindPercept();
    private final MindMemory memory;
    private final MindDecision decision = new MindDecision();
    private final BodyTraits traits = new BodyTraits();
    private final CortexSenses senses;
    private final BodyController body;
    private final RidingDirector riding;
    private final SocialLife society;
    /** Where the wolf believes the attacker of its partner to be, during a rescue. */
    private final Sighting foe = new Sighting();

    private FluctlightCortexGoal goal;
    private Boolean supported;
    private boolean eligible;
    private boolean governing;
    private long tendedAt = Long.MIN_VALUE / 2;
    private long checkAt;
    private long passAt = Long.MIN_VALUE / 2;
    private boolean misplaced;
    private boolean vanillaHoldsBody;
    private boolean holding;
    private boolean releaseNoticed;

    private long thinkAt;
    /** A threat came into view: the mind catches up at this time, or 0. */
    private long wakeAt;
    private long hearkenAt;
    private long thoughtAt = Long.MIN_VALUE / 2;
    private int settledSerial = -1;
    private int bodyPriority = Integer.MAX_VALUE;
    private long warpCheckAt;

    private double nudgeX;
    private double nudgeY;
    private double nudgeZ;
    private boolean nudgePending;
    private long nudgeUntil;

    /** Who was seen hurting whom. */
    private UUID culpritId;
    private UUID culpritWard;
    private long culpritAt;
    private long suspectAt;

    private final SoulSurge surge = new SoulSurge();
    private boolean surging;
    private long nextSparkAt;
    private boolean heroic;

    public Cortex(Mob mob) {
        this.mob = mob;
        this.memory = new MindMemory(mob.getUUID().hashCode());
        this.senses = new CortexSenses(mob);
        this.body = new BodyController(mob);
        this.riding = new RidingDirector(mob);
        this.society = new SocialLife(mob);
    }

    public static Cortex of(Mob mob) {
        return ((CortexHost) mob).fluctlight$cortex();
    }

    public BodyController body() {
        return body;
    }

    public Sighting foe() {
        return foe;
    }

    /** Settles what this animal does together with the one it rides. */
    public RidingDirector riding() {
        return riding;
    }

    /** Its life with its herd, pack or squad. */
    public SocialLife society() {
        return society;
    }

    /** What it is doing and why, for tests and tools. */
    public MindDecision decision() {
        return decision;
    }

    /** Timestamp of the last confirmed sighting, independent of the slower decision loop. */
    public long threatSeenAt() {
        return percept.threat.seenAt;
    }

    Mob mob() {
        return mob;
    }

    FluctlightState state() {
        return mob.getData(FluctlightAttachments.FLUCTLIGHT);
    }

    /** Fire, lava, drowning...: the body belongs to the vanilla reflexes. */
    public boolean inBodilyDanger() {
        return CortexSenses.isBurning(mob) || mob.isInLava() || CortexSenses.isSuffocating(mob)
                || CortexSenses.isHurtBySurroundings(mob);
    }

    /**
     * Whether danger, an order, a leash, a ride, breeding, trade, work or sleep forbids any bodily command now.
     * Asked right before every command, in every mode.
     */
    public boolean mustYieldBody(IntentCommand drive) {
        senses.senseHold(percept, drive);
        return percept.mustYield();
    }

    /** What this animal knows about where its partner is. Looks again if it is time to. */
    public Sighting partnerSighting(ServerLevel level, long now) {
        senses.sensePartner(level, state(), percept, now);
        return percept.partner;
    }

    /** The strongest friend this animal knows of, for its own flight. */
    public MindPercept refuge(ServerLevel level, long now) {
        senses.senseProtector(level, state(), percept, now);
        percept.x = mob.getX();
        percept.y = mob.getY();
        percept.z = mob.getZ();
        return percept;
    }

    // ---- Who did it -----------------------------------------------------------------------------------

    /** This animal saw with its own eyes how someone hurt a friend. */
    public void onWitness(LivingEntity ward, LivingEntity attacker, long now) {
        if (attacker == mob || attacker == ward || ward == mob) {
            return;
        }
        accuse(ward, attacker, now);
        onWardHurt(ward, attacker, now);
        if (!mob.isAlliedTo(attacker)) {
            kindle(SoulSurge.Cause.DEAR_ONE_IN_DANGER, ward, now);
        }
    }

    private void accuse(LivingEntity ward, LivingEntity attacker, long now) {
        culpritId = attacker.getUUID();
        culpritWard = ward.getUUID();
        culpritAt = now;
    }

    /**
     * Whom to stop in order to protect someone: the one seen hurting them, or their last attacker if this animal
     * sees them going for the ward right now. Null if it only knows that the ward was hurt.
     */
    public LivingEntity culprit(ServerLevel level, LivingEntity ward, long now) {
        if (culpritId != null && now - culpritAt <= CULPRIT_MEMORY && ward.getUUID().equals(culpritWard)
                && level.getEntity(culpritId) instanceof LivingEntity known && known.isAlive()) {
            return mob.isAlliedTo(known) ? null : known;
        }
        if (now < suspectAt) {
            return null;
        }
        suspectAt = now + SUSPECT_INTERVAL;
        if (!(ward.getLastHurtByMob() instanceof Mob suspect) || !suspect.isAlive() || suspect == mob || mob.isAlliedTo(suspect)
                || !(suspect.getTarget() == ward || BodyController.of(suspect).combat().isFighting(ward, now))
                || mob.distanceToSqr(suspect) > SUSPECT_RADIUS_SQ) {
            return null;
        }
        Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(mob, suspect, true);
        if (sight != Sight.VISIBLE) {
            suspectAt = sight == Sight.UNKNOWN ? now + 1L : suspectAt;
            return null;
        }
        accuse(ward, suspect, now);
        return suspect;
    }

    /** The one this animal's own heart tells it to fight, or null. Vanilla targets do not count. */
    LivingEntity foeAtHeart(ServerLevel level, long now) {
        FluctlightState s = state();
        if (!s.initialized || s.isCommandExpired(now) || (s.targetUuidMost == 0L && s.targetUuidLeast == 0L)
                || !(level.getEntity(new UUID(s.targetUuidMost, s.targetUuidLeast)) instanceof LivingEntity target)
                || !target.isAlive()) {
            return null;
        }
        return switch (s.command()) {
            case STALK_AND_BETRAY -> target;
            case PROTECT_ALLY -> culprit(level, target, now);
            default -> null;
        };
    }

    // ---- A bond that was let go -----------------------------------------------------------------------

    public boolean mayFollowOwner() {
        return WarpRules.mayFollowOwner(state().bondReleased);
    }

    /** Independent of cortex mode, species support and whether the cortex has run at all. */
    public static boolean isForbidden(Goal candidate) {
        return candidate instanceof FollowOwnerGoal
                && !of(((FollowOwnerGoalAccessor) candidate).fluctlight$tamable()).mayFollowOwner();
    }

    /** The moment the bond breaks, a walk after the former owner ends in mid-step. */
    private boolean breaksOffFollowing() {
        boolean released = !mayFollowOwner();
        boolean news = released && !releaseNoticed;
        releaseNoticed = released;
        if (news) {
            body.halt();
        }
        return news;
    }

    // ---- Who owns this animal -------------------------------------------------------------------------

    /** Whether this mind decides for the animal (vanilla reflexes and duties may still own the body). */
    public boolean governs() {
        return governing && mob.level().getGameTime() - tendedAt <= TENDED_WITHIN;
    }

    private boolean isSupported() {
        if (supported == null) {
            supported = BodyTraits.supports(mob);
        }
        return supported;
    }

    private boolean replacesVanilla() {
        return FluctlightConfig.cortexMode() == CortexMode.REPLACE && isSupported();
    }

    /**
     * Called once per server tick, outside of any goal iteration.
     *
     * @return true if this animal only thinks along: {@link #observe} is due once all others are done
     */
    public boolean housekeeping(ServerLevel level, long now) {
        tendedAt = now;
        body.settleFuse();
        body.comeToSenses(now);
        settleSurge(level, now);
        CortexMode mode = FluctlightConfig.cortexMode();
        if (mode == CortexMode.PATCH || !isSupported() || mob.isNoAi()) {
            resign();
            return false;
        }
        if (now >= checkAt) {
            checkAt = now + CHECK_INTERVAL;
            eligible = inspect(level);
        }
        if (!eligible || mode == CortexMode.SHADOW) {
            resign();
            return eligible;
        }
        FluctlightState s = state();
        if (!governing) {
            governing = true;
            passAt = now;
            thinkAt = 0L;
        }
        settleHome(s);
        if (!body.isBrainDriven()) {
            if (misplaced) {
                // Must be asked last, after every vanilla or mod goal had its chance in the same pass
                misplaced = false;
                if (goal == null) {
                    goal = new FluctlightCortexGoal(mob, this);
                }
                mob.goalSelector.removeGoal(goal);
                mob.goalSelector.addGoal(0, goal);
            }
            if (!goal.isRunning()) {
                letGo();
            }
        }
        return false;
    }

    private void resign() {
        governing = false;
        society.interruptToss();
        letGo();
    }

    /** Ends what this mind made the body do. Does nothing if the body was not in its hands. */
    void letGo() {
        if (holding) {
            holding = false;
            body.release();
        }
    }

    private boolean inspect(ServerLevel level) {
        FluctlightState s = state();
        if (!s.initialized || mob.isNoAi()) {
            return false;
        }
        boolean tame = mob instanceof TamableAnimal pet && pet.isTame();
        if (tame && replacesVanilla()) {
            WolfCompanionDirector.bindOwner((TamableAnimal) mob, s);
        }
        if (!tame && level.getNearestPlayer(mob, GOVERN_RADIUS) == null) {
            return false;
        }
        if (body.isBrainDriven()) {
            return true;
        }
        if (Ecology.isWildHunter(mob)) {
            for (WrappedGoal wrapped : mob.targetSelector.getAvailableGoals()) {
                ((CortexMutable) wrapped).fluctlight$attachCortex(this);
            }
        }
        scanGoals();
        // A mod goal that hides what it does could fight us for the legs: that individual stays on the v0.3 path
        return traits.movesByGoals && !traits.ownershipUnclear;
    }

    /** An animal that let its bond go makes the place where it did so its territory. */
    private void settleHome(FluctlightState s) {
        if (!s.bondReleased) {
            s.hasHome = false;
        } else if (!s.hasHome || mob.distanceToSqr(s.homeX, s.homeY, s.homeZ) > HOME_LIMIT_SQ) {
            s.hasHome = true;
            s.homeX = mob.getX();
            s.homeY = mob.getY();
            s.homeZ = mob.getZ();
        }
    }

    // ---- Sharing the body with vanilla goals ----------------------------------------------------------

    /** Looks through the goals without allocating or changing them. */
    private void scanGoals() {
        traits.reset();
        vanillaHoldsBody = false;
        Goal last = null;
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            Goal inner = wrapped.getGoal();
            last = inner;
            if (inner == goal || inner instanceof FluctlightOverrideGoal) {
                continue;
            }
            ((CortexMutable) wrapped).fluctlight$attachCortex(this);
            traits.learn(inner, wrapped.getPriority());
            if (!wrapped.isRunning() || BodyTraits.isReplaced(inner)) {
                continue;
            }
            // The selector does not stop an undeclared walker for us: wait until interrupts() has ended it
            if (BodyTraits.isUndeclaredWalker(inner)
                    || (BodyTraits.usesBody(inner) && wrapped.getPriority() <= bodyPriority)) {
                vanillaHoldsBody = true;
            }
        }
        misplaced = goal == null || last != goal;
    }

    /**
     * Whether this vanilla goal must not start now. Goals stay registered; they are only not asked.
     */
    public boolean mutes(Goal candidate, int priority) {
        if (isVanillaHunt(candidate)) {
            return true;
        }
        if (candidate == goal || candidate instanceof FluctlightOverrideGoal || !hasSay()) {
            return false;
        }
        if (candidate instanceof SitWhenOrderedToGoal && !mayFollowOwner()
                && mob instanceof TamableAnimal pet && !pet.isOrderedToSit()) {
            return true; // vanilla sits down whenever the owner is offline
        }
        if (decision.yields()) {
            return false;
        }
        return BodyTraits.isReplaced(candidate) || isOutranked(candidate, priority);
    }

    /** Whether a running goal must end now because the selector itself does not know that it uses the legs. */
    public boolean interrupts(Goal running, int priority) {
        return isVanillaHunt(running) || isRefusedHunt(running) || hasSay() && !decision.yields() && BodyTraits.isUndeclaredWalker(running) && isOutranked(running, priority);
    }

    /** A hunter that decides for itself whom it hunts does not pick prey the vanilla way as well. */
    private boolean isVanillaHunt(Goal candidate) {
        return huntsAnimals(candidate) && governs();
    }

    /** Its prey was refused, but the goal itself does not know and would keep the others from looking for a target. */
    private boolean isRefusedHunt(Goal running) {
        return huntsAnimals(running) && mob.getTarget() == null;
    }

    private boolean huntsAnimals(Goal candidate) {
        if (!(candidate instanceof NearestAttackableTargetGoal<?>) || !Ecology.isWildHunter(mob)) {
            return false;
        }
        // Eggs, hatchlings and fish are no business of a pack
        Class<?> prey = ((NearestAttackableTargetGoalAccessor) candidate).fluctlight$targetType();
        return Animal.class.isAssignableFrom(prey) && prey != Turtle.class;
    }

    private boolean hasSay() {
        return governs() && !body.isBrainDriven() && mob.level().getGameTime() - passAt <= HEARTBEAT;
    }

    private boolean isOutranked(Goal other, int priority) {
        return priority > bodyPriority && (BodyTraits.usesBody(other) || BodyTraits.isUndeclaredWalker(other));
    }

    /** The vanilla priority the current intent stands for: remaining goals above it still win. */
    private int priorityOf(MindDecision d) {
        if (d.firm) {
            return FIRM;
        }
        return switch (d.reason) {
            case SHEPHERDING -> 1;
            // Food in an outstretched hand is worth more than a bleat from somewhere
            case HEARD_ALARM -> Math.max(3, traits.temptPriority);
            case KEEPING_WATCH -> Math.max(4, traits.temptPriority);
            default -> priorityOf(d.intent);
        };
    }

    private int priorityOf(MindIntent intent) {
        return switch (intent) {
            case STALK -> 0;
            case RETREAT -> 1;
            case HUNT -> 3;
            case FOLLOW, SEARCH_LAST_SEEN, WAIT_BLOCKED, GUARD -> traits.followPriority;
            default -> Integer.MAX_VALUE;
        };
    }

    /** Whether vanilla goals may not even be offered the body until this is over. */
    boolean holdsFirmly() {
        return decision.firm;
    }

    /**
     * One pass of the goal selector: perceive, think if it is time, and tell whether the body is ours.
     */
    boolean claimsBody(ServerLevel level, long now) {
        passAt = now;
        think(level, now);
        if (decision.yields()) {
            return false;
        }
        scanGoals();
        return !vanillaHoldsBody;
    }

    // ---- Thinking -------------------------------------------------------------------------------------

    private void think(ServerLevel level, long now) {
        FluctlightState s = state();
        boolean reflex = senses.sense(level, s, traits, percept, now) | breaksOffFollowing();
        boolean call = society.perceive(level, s, percept, decision.intent, now);
        reflex |= decision.holds && call; // a new danger interrupts a peek at once
        if (senses.takeSurprise() && wakeAt == 0L && thinkAt != 0L && ServerTickBudgets.tryConsumeReflex()) {
            // Seen is not yet understood: first the head turns, then the legs know what to do
            wakeAt = now + ReactionDelay.ticks(mob.getUUID().getLeastSignificantBits(), now, alertness(s, now));
            body.notice(percept.threat.leadX(now, GazeEase.LEAD), percept.threat.y + mob.getEyeHeight(),
                    percept.threat.leadZ(now, GazeEase.LEAD), Math.max(now + 1L, wakeAt - 2L), wakeAt + 2L, GazeEase.Urgency.CRISIS);
        }
        if (!reflex && thinkAt != 0L && (wakeAt != 0L ? now < wakeAt : !call && now < thinkAt)) {
            return;
        }
        decide(s, now);
        boolean stands = isHeroicStand();
        if (stands && !heroic) {
            kindle(SoulSurge.Cause.HEROIC_STAND, decision.reason == MindReason.STANDING_GROUND ? society.ward() : resolveTarget(level), now);
        }
        heroic = stands;
    }

    /** How quickly it wakes up to what it sees: the curious, the timid and the alarmed first. */
    private float alertness(FluctlightState s, long now) {
        return 0.4f * s.curiosityTrait + 0.3f * (1.0f - s.boldness) + (society.isAlarmed(now) ? 0.3f : 0.0f);
    }

    private boolean isHeroicStand() {
        return switch (decision.reason) {
            case SHIELDING, STANDING_GROUND -> decision.engage;
            case PARTNER_CRISIS -> decision.intent == MindIntent.RESCUE;
            default -> false;
        };
    }

    private void decide(FluctlightState s, long now) {
        MindPolicy.decide(percept, s, memory, now, decision);
        boolean close = percept.tame || percept.threat.known() || percept.scene != CompanionScene.NONE
                || percept.social.act.isUrgent();
        thoughtAt = now;
        wakeAt = 0L;
        thinkAt = now + (close ? THINK_COMPANION : THINK_AMBIENT);
        bodyPriority = priorityOf(decision);
    }

    /** Shadow mode: thinks and logs, but writes nothing into the world and takes no budget from anyone. */
    public void observe(ServerLevel level, long now) {
        FluctlightState s = state();
        if (!(senses.observe(level, s, traits, percept, now) | senses.takeSurprise()) && now < thinkAt) {
            return;
        }
        MindIntent beforeIntent = decision.intent;
        MindReason beforeReason = decision.reason;
        decide(s, now);
        if (decision.intent != beforeIntent || decision.reason != beforeReason) {
            FluctlightMod.LOGGER.debug("[cortex shadow] {} #{}: {} because {} (target {})",
                    mob.getType().toShortString(), mob.getId(), decision.intent, decision.reason,
                    decision.targetMost == 0L && decision.targetLeast == 0L
                            ? "-" : new UUID(decision.targetMost, decision.targetLeast));
        }
    }

    // ---- Acting ---------------------------------------------------------------------------------------

    /** Carries the current decision out for one tick. The body must be ours. */
    void act(ServerLevel level, long now) {
        FluctlightState s = state();
        holding = true;
        // GoalSelector can tick a running goal between selector passes. Honor the exact wake deadline.
        if (wakeAt != 0L && now >= wakeAt && passAt != now) {
            think(level, now);
            if (decision.yields()) {
                letGo();
                return;
            }
        }
        if (mustYieldBody(percept.drive) || breaksOffFollowing()) {
            // Something happened since the last thought. The body is free at once, the mind catches up next pass
            nudgePending = false;
            letGo();
            thinkAt = 0L;
            return;
        }
        if (nudgePending) {
            nudgePending = false;
            if (now <= nudgeUntil) {
                body.nudge(nudgeX, nudgeY, nudgeZ);
            }
        }
        if (decision.reason == MindReason.BADLY_HURT) {
            body.spare(resolveTarget(level));
        }
        MindActionResult result;
        if (percept.scene != CompanionScene.NONE && decision.firm && decision.intent != MindIntent.WAIT_BLOCKED
                && mob instanceof Wolf wolf) {
            result = WolfCompanionDirector.performScene(level, wolf, s, now);
        } else if (decision.intent == MindIntent.STALK) {
            LivingEntity prey = resolveTarget(level);
            Vec3 at = prey == null ? null : whereabouts(now);
            result = at == null ? MindActionResult.TARGET_LOST : MobEmergenceHooks.stalk(mob, s, prey, at, now);
        } else {
            result = body.perform(level, decision, percept, traits, settledSerial == decision.serial, now);
        }
        body.combat().settle(now);
        if (result == MindActionResult.SUCCEEDED || result == MindActionResult.BLOCKED
                || result == MindActionResult.TARGET_LOST) {
            percept.reportResult(result);
            society.onResult(decision, result, now);
            settledSerial = decision.serial;
            thinkAt = Math.min(thinkAt, Math.max(now + 1L, thoughtAt + THINK_AGAIN));
        }
        insureAgainstLoss(now);
    }

    /** The one the current decision is about, fixed when it was made. */
    private LivingEntity resolveTarget(ServerLevel level) {
        if (decision.targetMost == 0L && decision.targetLeast == 0L) {
            return null;
        }
        return level.getEntity(new UUID(decision.targetMost, decision.targetLeast)) instanceof LivingEntity living
                && living.isAlive() ? living : null;
    }

    /** Where the target of the decision is as far as this animal can tell, or null if it lost sight of it. */
    private Vec3 whereabouts(long now) {
        Sighting focus = percept.focus();
        return focus.is(decision.targetMost, decision.targetLeast) && focus.visible()
                ? new Vec3(focus.expectedX(now), focus.y, focus.expectedZ(now)) : null;
    }

    /** Brain-driven species act after vanilla, before the move and look controls. */
    public void actThroughBrain(ServerLevel level, long now) {
        passAt = now;
        think(level, now);
        society.actOnToss(level, decision.holds, now);
        switch (decision.intent) {
            // Everyday life is the Brain's own business
            case YIELD, REST, WANDER, INDEPENDENT_LIFE, FOLLOW, SEARCH_LAST_SEEN -> letGo();
            default -> {
                IntentCommand role = decision.intent == MindIntent.STALK ? IntentCommand.STALK_AND_BETRAY
                        : (decision.intent == MindIntent.GUARD && percept.drive == IntentCommand.PROTECT_ALLY
                                ? IntentCommand.PROTECT_ALLY : null);
                if (role != null && mob instanceof Villager villager) {
                    LivingEntity target = resolveTarget(level);
                    Vec3 at = whereabouts(now);
                    if (target != null && at != null) {
                        holding = true;
                        VillagerEmergenceHooks.tickVillager(level, villager, state(), role, target, at);
                    } else {
                        act(level, now);
                    }
                } else {
                    act(level, now);
                }
            }
        }
    }

    // ---- The end of a tick ----------------------------------------------------------------------------

    /** Called for every mob right before its body moves, whoever leads it. */
    public void finish(ServerLevel level, long now) {
        settleSurge(level, now);
        body.finish(level, holding || (body.isBrainDriven() && governs()), percept.threat.known(), now);
    }

    // ---- Beyond itself --------------------------------------------------------------------------------

    /** The moments in which it outdoes itself for someone. */
    public SoulSurge surge() {
        return surge;
    }

    /**
     * Something happened to someone that may make this one go beyond itself, if the bond is deep enough.
     *
     * @param about whom it is about, or null
     * @return true if it does now
     */
    public boolean kindle(SoulSurge.Cause cause, LivingEntity about, long now) {
        FluctlightState s = state();
        if (now < surge.readyAt() || !s.initialized || !mob.isAlive() || mob.isNoAi()
                || !(mob.level() instanceof ServerLevel level) || !FluctlightConfig.allowSoulSurge()) {
            return false;
        }
        float lambda = 0.0f;
        float deficit = 0.0f;
        boolean hurt = false;
        if (about != null) {
            long most = about.getUUID().getMostSignificantBits();
            long least = about.getUUID().getLeastSignificantBits();
            lambda = s.getLambda(most, least);
            deficit = s.getOtherDeficit(most, least);
            if (about instanceof Mob other) {
                deficit = Math.max(deficit, of(other).state().x);
            }
            hurt = about.hurtTime > 0 || about.getHealth() < about.getMaxHealth();
        }
        if (cause == SoulSurge.Cause.AVENGING) {
            lambda = Math.max(lambda, Math.max(s.allegiance.groupLambda, s.allegiance.lostLambda));
        }
        if (!surge.ignite(cause, lambda, s.stigmaLevel, deficit, hurt, now)) {
            return false;
        }
        surging = true;
        nextSparkAt = now + SPARK_INTERVAL;
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.addOrUpdateTransientModifier(SURGE_SPEED);
        }
        AttributeInstance steadfast = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (steadfast != null) {
            steadfast.addOrUpdateTransientModifier(SURGE_STEADFAST);
        }
        spark(level, 6, 4);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, mob.getSoundSource(), 0.6f, 0.8f);
        return true;
    }

    /** What the moment gave is taken back when it is over. */
    private void settleSurge(ServerLevel level, long now) {
        if (!surging) {
            return;
        }
        if (surge.isBurning(now) && FluctlightConfig.allowSoulSurge()) {
            if (now >= nextSparkAt) {
                nextSparkAt = now + SPARK_INTERVAL;
                spark(level, 1, 1);
            }
            return;
        }
        surging = false;
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SURGE);
        }
        AttributeInstance steadfast = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (steadfast != null) {
            steadfast.removeModifier(SURGE);
        }
    }

    private void spark(ServerLevel level, int light, int flame) {
        double wide = mob.getBbWidth() * 0.4;
        double high = mob.getBbHeight() * 0.3;
        level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY(0.6), mob.getZ(), light, wide, high, wide, 0.02);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY(0.4), mob.getZ(), flame, wide, high, wide, 0.01);
    }

    // ---- Teleport insurance ---------------------------------------------------------------------------

    /** Whether the owner-teleport rules of this mind apply, even while nobody is near enough to govern. */
    public boolean guardsWarp() {
        return !mayFollowOwner() || (replacesVanilla() && state().initialized);
    }

    public boolean mayWarpToOwner(TamableAnimal pet) {
        LivingEntity owner = pet.getOwner();
        if (owner == null) {
            return false;
        }
        FluctlightState s = state();
        double distanceSq = pet.distanceToSqr(owner);
        boolean deliberate = governs() && WarpRules.isDeliberate(decision.intent);
        if (!mayFollowOwner() || deliberate) {
            return false;
        }
        Sight seen = WarpRules.needsSight(distanceSq)
                ? ServerTickBudgets.hasLineOfSightBudgeted(owner, pet, false) : Sight.UNKNOWN;
        return WarpRules.mayWarp(distanceSq, seen, s.partnerLambda(), s.bondReleased, deliberate);
    }

    /** Vanilla would teleport from within FollowOwnerGoal, which this mind replaces. */
    private void insureAgainstLoss(long now) {
        if (now < warpCheckAt || !traits.canFollow || !(mob instanceof TamableAnimal pet) || !pet.isTame()) {
            return;
        }
        warpCheckAt = now + WARP_CHECK;
        if (!pet.unableToMoveToOwner() && mayWarpToOwner(pet)) {
            pet.tryToTeleportToOwner();
        }
    }

    // ---- Events ---------------------------------------------------------------------------------------

    /** Candidates found by the shared observation query of the math core. */
    public void notice(List<LivingEntity> candidates, long now) {
        senses.noticeProtector(candidates, state(), now);
        if (eligible) {
            FluctlightState s = state();
            senses.notice(candidates, MindPolicy.dangerRadius(s), society.predatorSight(s), now);
        }
    }

    public void onHurt(LivingEntity attacker, long now) {
        if (eligible && attacker != mob) {
            senses.onHarm(percept, mob, attacker, now);
            thinkAt = 0L;
        }
    }

    /** Someone this animal cares about was hurt before its eyes. */
    private void onWardHurt(LivingEntity ward, LivingEntity attacker, long now) {
        if (eligible && attacker != mob && attacker != ward && !mob.isAlliedTo(attacker)) {
            senses.onHarm(percept, ward, attacker, now);
            thinkAt = 0L;
        }
    }

    /**
     * A weapon was drawn in plain sight. The reaction is already weighed; the step belongs to the body.
     */
    public void onStartle(Startle startle, ServerPlayer wielder, long until, double stepX, double stepY, double stepZ, long now) {
        UUID id = wielder.getUUID();
        percept.person.look(Sight.VISIBLE, id.getMostSignificantBits(), id.getLeastSignificantBits(),
                wielder.getX(), wielder.getY(), wielder.getZ(), 0.0, 0.0, now);
        percept.startle = startle;
        percept.startleUntil = until;
        nudgeX = stepX;
        nudgeY = stepY;
        nudgeZ = stepZ;
        nudgePending = stepX != 0.0 || stepZ != 0.0;
        nudgeUntil = Math.min(until, now + 4L); // a start that comes late is no start
        thinkAt = 0L;
    }

    /** Whether this one, with nothing better to do, would turn its head for a sound or a movement right now. */
    boolean mayHearken(long now) {
        return now >= hearkenAt && mob.isAlive() && !mob.isNoAi() && !mob.isSleeping() && !mob.isVehicle()
                && isSupported() && FluctlightConfig.cortexMode() == CortexMode.REPLACE
                && !(governs() && decision.firm) && !percept.threat.visible() && mob.getTarget() == null
                && !body.combat().isEngaged(now) && !(mob instanceof AbstractVillager v && v.isTrading());
    }

    /** Looks there after a moment. Only the head: a sound is no reason to go anywhere. */
    public void hearken(double x, double y, double z, boolean footstep, boolean alarming, long now) {
        hearkenAt = now + (footstep ? FOOTSTEP_PAUSE : HEARKEN_PAUSE);
        long from = now + ReactionDelay.ticks(mob.getUUID().getLeastSignificantBits(), now, alertness(state(), now));
        body.notice(x, y, z, from, from + GLANCE, alarming ? GazeEase.Urgency.CRISIS : GazeEase.Urgency.CALL);
    }

    /** One jump, if the body is free to make it within the next moments. */
    public void leap(double x, double y, double z, long now) {
        nudgeX = x;
        nudgeY = y;
        nudgeZ = z;
        nudgePending = true;
        nudgeUntil = now + 10L;
    }

    /** It just saw who is to be watched out for. */
    public void beware(LivingEntity who, long now) {
        if (eligible && who != mob) {
            senses.beware(who, now);
        }
    }

    /** Whether this body can be led by a mind of this mod at all, for tests and tools. */
    public static boolean canLead(Mob mob) {
        return BodyTraits.supports(mob);
    }

    /** Remembers the attacker of a partner for a rescue, from what a scream can tell. */
    public void hearFoe(LivingEntity victim, LivingEntity attacker, long now) {
        foe.forget();
        CortexSenses.hearAttacker(foe, victim, attacker, now);
    }
}
